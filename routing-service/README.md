# Routing Service

Start from the repository root. The service uses JDK 25, Maven, MySQL 8 and Kafka. Default HTTP port: 8082. It owns routing configuration and attempts. The ticket backend owns ticket creation, assignment and status.

## Local setup

1. Create the local schema and service account with a MySQL administrator. Substitute a local password.

   ```sql
   CREATE DATABASE routing_flow CHARACTER SET utf8mb4;
   CREATE USER 'routing_app'@'localhost' IDENTIFIED BY '<local-password>';
   GRANT ALL PRIVILEGES ON routing_flow.* TO 'routing_app'@'localhost';
   ```

2. Start a Kafka broker with a reachable bootstrap listener (default localhost:9092). For a local Apache Kafka 4.x binary distribution, use its native KRaft startup commands. On Windows from the Kafka distribution directory:

   ```powershell
   $clusterId = .\bin\windows\kafka-storage.bat random-uuid
   # Format a fresh broker data directory once.
   .\bin\windows\kafka-storage.bat format --standalone -t $clusterId -c config/server.properties
   .\bin\windows\kafka-server-start.bat config/server.properties
   ```

3. Open another PowerShell window in the project root:

   ```powershell
   Set-Location routing-service
   Copy-Item .env.example .env
   # Set ROUTING_DB_PASSWORD and ROUTING_SERVICE_TOKEN in .env before starting.
   mvn spring-boot:run
   ```

   Flyway applies the routing migrations and Hibernate validates the schema. Spring Kafka declares the two local topics with one partition and one replica. The listener is off by default. Set `ROUTING_SELECTION_ENABLED=true` in `.env` to enable the included selection service.

4. Put the same randomly generated, at least 32-character `ROUTING_SERVICE_TOKEN` in both `routing-service/.env` and `backend/TicketResolutionEngine/.env`. Start the ticket backend from `backend/TicketResolutionEngine` before routing. Keep both `.env` files private. The routing worker sends the token in `X-Routing-Service-Token` to `POST /api/internal/routing/agents/workload` with `{"agentIds":[7,8]}` (up to 100 IDs per request; larger sets are split into batches). The backend returns active ticket counts for enabled agents. That token grants access only to this internal lookup; admin APIs still require an admin JWT. A missing or wrong token returns 401. The client uses a 2-second connection timeout and a 5-second read timeout.

   For a local demo, start MySQL and Kafka, then start ticket backend, routing and SLA services. Configure an active category skill mapping, an agent with the matching skill, an active shift and free capacity. The ticket backend currently also checks `users.max_capacity` when applying a routing decision. Set that value to the same positive capacity for the demo agent; existing local dummy agents may have `max_capacity=0`. For example, in the local ticket database, `UPDATE users SET max_capacity=3 WHERE id=7 AND role='AGENT';` matches a routing capacity of 3 for agent 7. The team still needs one authoritative capacity contract before deployment.

   Create a ticket in that category. Verify its status becomes `ASSIGNED`, `routing_attempts` contains a `SELECTED` decision, and `processed_routing_events` contains `AUTO_ASSIGNED_<agentId>`. Read the deadline and `dueAt` with `GET /api/sla/tickets/{ticketId}` and an authorized JWT. This complete path was verified locally with a dummy VPN ticket on 30 Dec.

## Team handoff

- Sahil's `AgentSelection.select(TicketCreated)` implementation is integrated here with his original commits preserved. It returns the input eventId and ticketId, the routing outcome, optional selected agent ID and decision time. Configuration exposes one required skill per category. Agent shifts use UTC instants with an inclusive start and exclusive end. Capacity zero means no available slots.
- Admin configuration endpoints for skills, category mappings, agent skills, shifts and capacities now exist under `/api/routing`. The routing setup UI is present, but its save actions still need to be connected to these endpoints. For agent configuration, exchange `skillIds`, shifts (`startsAt`, `endsAt`) and `maxActive`.
- The ticket backend supplies active workload for requested, enabled agent IDs. Count ASSIGNED and IN_PROGRESS, including agents with zero tickets. Vinayak publishes creation events from the ticket outbox and applies decisions in the ticket backend, checking eligibility, remaining capacity and manual assignment before writing. Sahil's selection implementation should call `AgentWorkloadService.getAgentWorkloads()`; it no longer needs an admin login or forwarded user token.
- Every external ID is numeric. Routing tables reference local skills by foreign key, and tickets, categories and agents by external IDs.

## Kafka contract

Use UTF-8 JSON values and the ticket ID as a decimal string key on both topics. Use a UUID eventId per routing request. Retries retain the same ID. A deliberate reroute creates a new ID. Timestamps are UTC. Priority uses the existing ticket priority name.

ticket.created (ticket backend to routing):

```json
{"eventId":"40b50bd5-d139-489f-ad30-83c95ee1af44","ticketId":42,"categoryId":5,"priority":"HIGH","createdAt":"2026-12-26T04:30:00Z"}
```

routing.decided (routing to ticket backend):

```json
{"eventId":"40b50bd5-d139-489f-ad30-83c95ee1af44","ticketId":42,"outcome":"SELECTED","selectedAgentId":17,"decidedAt":"2026-12-26T04:30:01Z","selectedCapacity":3}
```

For CATEGORY_UNMAPPED, NO_SKILL_MATCH, OFF_SHIFT or AT_CAPACITY, set selectedAgentId and selectedCapacity to null. A new SELECTED decision must carry a positive selectedCapacity taken from the chosen agent's routing configuration. The attempt saves this value before publishing. Replayed input reuses the stored capacity and decision. Older events and attempts without selectedCapacity remain readable; the ticket backend still uses its legacy `users.max_capacity` for those until its capacity consumer is updated. Deduplicate by eventId when applying a decision.

The ticket backend DTO now accepts selectedCapacity, but its assignment check still reads `users.max_capacity`. Naman's backend change must use the selectedCapacity snapshot under the agent row lock and recheck current active workload. An admin lowering capacity after a decision is produced can leave an in-flight snapshot stale; this contract does not yet solve that race.

## Foundation verification

Verified local startup, Hibernate validation and Flyway migration against MySQL. On 31 Dec, a dummy VPN ticket produced `SELECTED` with `selectedCapacity=3` in Kafka and `routing_attempts`; the backend assigned agent 7 and the SLA API returned a deadline. A second ticket at full routing capacity produced `AT_CAPACITY`, stayed open and also received an SLA deadline. The backend's legacy `users.max_capacity` was aligned for this check. Replay and older JSON are covered by routing tests. Repeat the end-to-end check without backend capacity alignment after Naman's consumer change is merged.
