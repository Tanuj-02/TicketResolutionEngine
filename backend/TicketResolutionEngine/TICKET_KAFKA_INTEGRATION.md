# Ticket Service – Kafka Routing Integration

## 1. Purpose

This document describes how Ticket Service publishes newly created tickets to Routing Service and applies the routing decision returned by Kafka.

Ticket Service owns ticket creation, assignment persistence, ticket status and ticket responses. Routing Service owns skill matching, shift evaluation and routing selection.

## 2. Local services

| Component | Default local address |
|---|---|
| Ticket Service | `http://localhost:8080` |
| Routing Service | `http://localhost:8082` |
| Kafka broker | `localhost:9092` |

Use the local startup instructions supplied by the Routing Service README for Kafka and Routing Service configuration. Do not commit real database passwords, JWT secrets or other credentials.

## 3. Kafka topics and message key

| Topic | Direction | Message key |
|---|---|---|
| `ticket.created` | Ticket Service → Routing Service | Ticket ID as decimal string |
| `routing.decided` | Routing Service → Ticket Service | Ticket ID as decimal string |

Both services must use the same event JSON contract. The `eventId` is a UUID and must be retained when the same event is retried. A deliberate new routing attempt must use a new event ID.

## 4. `ticket.created` event

Example:

```json
{
  "eventId": "40b50bd5-d139-489f-ad30-83c95ee1af44",
  "ticketId": 42,
  "categoryId": 5,
  "priority": "HIGH",
  "createdAt": "2026-12-26T04:30:00Z"
}
```

Ticket Service must save the ticket and its outbox event in the same database transaction. The Kafka publisher reads pending outbox rows and sends the event asynchronously.

## 5. `routing.decided` event

Selected agent:

```json
{
  "eventId": "40b50bd5-d139-489f-ad30-83c95ee1af44",
  "ticketId": 42,
  "outcome": "SELECTED",
  "selectedAgentId": 17,
  "decidedAt": "2026-12-26T04:30:01Z"
}
```

No agent selected:

```json
{
  "eventId": "40b50bd5-d139-489f-ad30-83c95ee1af44",
  "ticketId": 42,
  "outcome": "AT_CAPACITY",
  "selectedAgentId": null,
  "decidedAt": "2026-12-26T04:30:01Z"
}
```

Supported outcomes from the Routing Service contract:

- `SELECTED`
- `CATEGORY_UNMAPPED`
- `NO_SKILL_MATCH`
- `OFF_SHIFT`
- `AT_CAPACITY`

For non-selected outcomes, `selectedAgentId` must be `null`. The reason is represented by `outcome`; do not invent an additional `unassignedReason` field unless the shared event contract is changed by the team.

## 6. Ticket creation and outbox lifecycle

Expected flow:

1. Ticket Service validates the authenticated employee and request.
2. Ticket is created with status `OPEN`.
3. `ticket.created` JSON is saved to the Ticket Service outbox in the same transaction.
4. A background publisher claims due outbox events.
5. Publisher sends each event to Kafka using ticket ID as the key.
6. On broker acknowledgement, the outbox record is marked published.
7. On temporary failure, the record is scheduled for retry.
8. After the configured maximum attempts, the record is marked failed and must remain observable for operational recovery.

Outbox delivery is normally at-least-once. A crash after Kafka accepts a message but before the outbox row is marked published can cause a repeat publish. Consumers must therefore be idempotent.

## 7. Applying routing decisions

When Ticket Service receives `routing.decided`:

1. Validate the event fields and event ID.
2. Check whether the event ID has already been processed.
3. Lock the ticket row.
4. Check for an existing manual assignment.
5. Ensure the ticket is still `OPEN` and unassigned.
6. For `SELECTED`, load and verify the selected agent.
7. Recheck agent enabled state and available capacity using the team-agreed source of truth.
8. Assign the agent and set status to `ASSIGNED`, or keep the ticket `OPEN`.
9. Persist the processing outcome and deduplication record in the same database transaction.

A manual assignment that has already committed must not be overwritten by automatic routing.

Duplicate protection must be enforced by a database uniqueness constraint on the processed event ID, not only by an application-level existence check.

## 8. Capacity authority

The Ticket Service snapshot contains `User.maxCapacity`, while Routing Service owns routing capacity configuration (`AgentCapacity.maxActive`).

Before production integration, the team must confirm which source is authoritative for the final assignment recheck. Do not assume values in the two databases are automatically synchronized.

If capacity is authoritative in Routing Service, Ticket Service must call the agreed internal capacity/workload verification contract rather than silently relying on a stale local value.

## 9. Unassigned-ticket behavior

For these outcomes:

- `CATEGORY_UNMAPPED`
- `NO_SKILL_MATCH`
- `OFF_SHIFT`
- `AT_CAPACITY`

the ticket remains `OPEN`, `assignedAgent` remains null, and the failure reason is persisted for admin visibility.

Additional Ticket Service validation failures such as a missing or disabled selected agent should also leave the ticket unassigned and record a clear internal reason.

## 10. Verification checklist

Record the actual outcome after running the services locally. Do not mark a check complete until it has been observed.

- [ ] Creating a ticket creates an outbox row in the same database transaction.
- [ ] Rolling back ticket creation also rolls back the outbox row.
- [ ] Pending outbox event is published to `ticket.created`.
- [ ] Kafka broker failure leaves the event retryable.
- [ ] Published event uses ticket ID as message key.
- [ ] Routing Service consumes `ticket.created`.
- [ ] Routing Service publishes the matching `routing.decided` event.
- [ ] Ticket Service consumes `routing.decided`.
- [ ] A valid selected agent is assigned and status becomes `ASSIGNED`.
- [ ] A manual assignment is preserved.
- [ ] A non-OPEN ticket is not automatically assigned.
- [ ] Disabled or missing agent is not assigned.
- [ ] Capacity is rechecked using the agreed authoritative source.
- [ ] A non-selected outcome keeps the ticket `OPEN`.
- [ ] Unassigned reason is persisted and visible to the admin-facing ticket response.
- [ ] Re-delivering the same routing decision does not perform a second assignment.
- [ ] A database failure during decision processing is propagated to the Kafka retry/DLT mechanism.
- [ ] Existing manual assignment and agent ticket workflows still pass.

## 11. Test commands

From `backend/TicketResolutionEngine`:

```powershell
mvn -Dtest=RoutingDecisionServiceTest,RoutingDecisionConsumerTest test
```

Run all Ticket Service tests:

```powershell
mvn test
```

These unit tests use mocked repositories and services. They do not replace a real local Kafka + MySQL end-to-end test. Transaction rollback, row locking, uniqueness under concurrency, producer retry and consumer redelivery must be verified against the actual local infrastructure.

## 12. Known integration items to confirm with the team

- Confirm the final Kafka retry and dead-letter topic policy.
- Confirm the authoritative agent capacity source with Routing Service and workload owners.
- Ensure manual Admin assignment uses the same ticket-row locking strategy.
- Add an approved Flyway/Liquibase migration for new Ticket Service tables/columns before production deployment if the project moves away from Hibernate schema auto-update.
- Confirm the admin UI/API exposes persisted unassigned routing reasons.

## 13. `ticket.resolved` event contract (SLA integration)

- **Topic:** `ticket.resolved` (`app.kafka.topics.ticket-resolved`)
- **Direction:** Ticket Service → SLA Service (`sla-service-v1`)
- **Message key:** Ticket ID as decimal string (e.g., `"42"`)
- **Payload (`TicketResolved`):**

```json
{
  "eventId": "d3f6e718-50a0-49f5-9a75-3bc2dabc1234",
  "ticketId": 42,
  "resolvedAt": "2026-12-28T06:20:00Z"
}
```

### Transactional & Duplicate Protection Rules
1. `AgentService.provideResolution()` and `AgentService.updateStatus(..., RESOLVED)` both delegate to `AgentService.resolveTicketInternal()`, using `TicketRepository.findByIdAndAssignedAgentIdForUpdate()` (`PESSIMISTIC_WRITE`) to serialize concurrent updates.
2. `Ticket.resolvedAt` (`Instant`) and `ticket_outbox` (`PENDING`) are saved in the same `@Transactional` boundary via `TicketOutboxService.saveTicketResolvedEvent()`.
3. Repeated resolve attempts on `RESOLVED` or `CLOSED` tickets are rejected (`BadRequestException`), and `RESOLVED -> CLOSED` does not emit a second `ticket.resolved` event.
4. `OutboxPublisher` publishes to `ticket.resolved` with `ticketId` as key and marks `PUBLISHED` only after Kafka broker acknowledgement.
5. `sla-service` (`DeadlineConsumer.resolved()` → `SlaLifecycleService.processTicketResolved()`) consumes `ticket.resolved`, deduplicates via `sla_processed_events`, and evaluates `!resolvedAt.isAfter(dueAt)` (`RESOLVED_ON_TIME` vs `RESOLVED_LATE`).

## 14. Admin Failed Routing Retry API

- **Endpoint:** `POST /api/admin/tickets/{ticketId}/routing-retry` (`ADMIN` role only via `/api/admin/**` and `@PreAuthorize("hasRole('ADMIN')")`)
- **Eligibility:** Ticket must exist (`404` otherwise), have `status == OPEN`, `assignedAgent == null`, and `routingRetryPending == false` (`409 Conflict` otherwise).
- **Outbox Behavior:** Calls `TicketOutboxService.saveTicketCreatedRetryEvent(ticket)` in the same `@Transactional` boundary (`findByIdForUpdate` pessimistic write lock), generating a brand-new `UUID` `eventId` on topic `ticket.created` with `ticketId` as key and setting `routingRetryPending = true` + `activeRoutingEventId`.
- **Failure Reason Preservation:** `assignmentFailureReason` is preserved on retry and exposed in both `RoutingRetryResponse` and `TicketResponse`. It is updated on a new failure and cleared only when `SELECTED` succeeds or manual `assignTicket` succeeds.
- **Retry Completion:** `RoutingDecisionService` clears `routingRetryPending` and `activeRoutingEventId` once the `routing.decided` outcome arrives, permitting a fresh intentional retry if routing fails again.
