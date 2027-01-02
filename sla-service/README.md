# SLA Service

Port 8083. This service owns MySQL policies, ticket deadlines and alert history. All timestamps are UTC. Ticket Service owns tickets and emits lifecycle events. Routing and SLA have independent Kafka groups, so the same creation event reaches both.

## Local setup

Use JDK 25, Maven, MySQL 8 and a local Kafka broker. Run in MySQL as a local administrator, choosing a local password:

```sql
CREATE DATABASE sla_flow CHARACTER SET utf8mb4;
CREATE USER 'sla_app'@'localhost' IDENTIFIED BY '<local-password>';
GRANT ALL PRIVILEGES ON sla_flow.* TO 'sla_app'@'localhost';
```

In PowerShell from the repository root:

```powershell
Set-Location sla-service
Copy-Item .env.example .env
# Fill SLA_DB_PASSWORD and use the same JWT_SECRET as the ticket backend.
mvn spring-boot:run
```

Flyway applies V1 and Hibernate validates the schema. Kafka defaults to localhost:9092. The standalone local broker instructions are in ../routing-service/README.md. Vite routes /api/sla to this service and /api/auth to the ticket backend. For custom local ports, set SLA_PROXY_TARGET and TICKET_PROXY_TARGET before starting Vite. Log in via the ticket backend and send its bearer token to GET /api/sla/session. ADMIN and AGENT receive their trusted user ID and role. The security configuration denies unconfigured routes; add explicit authorization alongside future APIs.

## Event handoff

Vinayak's ticket publisher sends UTF-8 JSON keyed by decimal ticket ID. SLA uses group sla-service-v1. Both topics use one partition and one replica for local development. Retain the event ID on retries.

ticket.created uses the existing routing event shape:

```json
{"eventId":"66868699-a7dd-400c-b987-f4e65d9a7c80","ticketId":42,"categoryId":5,"priority":"HIGH","createdAt":"2026-12-27T04:30:00Z"}
```

ticket.resolved carries the actual resolution timestamp:

```json
{"eventId":"9800395b-87ef-4b74-8fdf-54c24663d4e2","ticketId":42,"resolvedAt":"2026-12-27T04:50:00Z"}
```

The first creation stores warn_at and due_at from the policy and creation timestamp. Replays and subsequent policy edits leave those timestamps intact. A resolution received first is retained until the creation event arrives. At or before due_at is on time. A later resolution retains breach history. The scanner checks up to 100 warnings and 100 breaches per pass. A unique constraint permits one alert per kind per ticket, including unassigned tickets. Pending escalations are BREACH records for tickets with no resolved_at; resolved-late history uses resolved_at > due_at.

Sahil can build policy administration on sla_policies. Naman can extend the scanner and notification delivery. Surendra's ticket detail and Ankit's escalation queue should read the deadline and alert data with their respective ownership checks.

## Local integration evidence

Packaged the service and started it against MySQL with a temporary native Kafka broker. Posted two sample creation events under a local demo policy (target 2 minutes, warning 1 minute before due), replayed the second creation, and published resolution events. Ticket 1798347494 resolved on time with zero alerts. Ticket 1798347495 entered its warning window, generated exactly one warning and one breach, and retained the breach after late resolution. These were sample Kafka events; the ticket backend outbox publisher and user-facing alert screens are separate integration tasks.

Admin and agent demo users signed in through the local ticket backend via Vite. Each called GET /api/sla/session through the proxy and received HTTP 200 with the matching user ID and role.

## Ticket SLA details API

`GET /api/sla/tickets/{ticketId}`

Returns the single-ticket SLA deadline, applied policy metadata, persisted alert history, and derived lifecycle state (all timestamps in UTC ISO-8601 format).

- **Authorization:** Requires a valid bearer JWT. Permitted only for the ticket owner, the currently assigned agent, or an `ADMIN`. Access is verified against the Ticket Service (`GET /api/tickets/{ticketId}`, configured via `TICKET_BACKEND_BASE_URL`, default `http://localhost:8080`) and cross-checked with the authenticated JWT `userId` and `role` claims.
- **Response fields:** `ticketId`, `priority`, `targetMinutes`, `warningLeadMinutes`, `createdAt`, `warnAt`, `dueAt`, `resolvedAt`, `status` (`PENDING_CREATION`, `ON_TRACK`, `DUE_SOON`, `BREACHED`, `RESOLVED_ON_TIME`, `RESOLVED_LATE`), `outcome` (`ON_TIME`, `LATE`, or `null`), and `alerts` (`[{ kind, triggeredAt }]`).
- **State rules:** `resolvedAt <= dueAt` is `RESOLVED_ON_TIME` (`ON_TIME`); `resolvedAt > dueAt` is `RESOLVED_LATE` (`LATE`). For unresolved tickets with a `dueAt`, `now > dueAt` or a persisted `BREACH` alert yields `BREACHED`; `now >= warnAt` or a persisted `WARNING` alert yields `DUE_SOON`; otherwise `ON_TRACK`.
- **Error responses:** `400` for invalid or non-positive `ticketId`, `401` for missing/invalid JWT, `403` for unauthorized user/agent, `404` for nonexistent ticket or missing SLA record, and `503` if the Ticket Service is unreachable.

## Agent SLA queue API

`GET /api/sla/agents/me/tickets`

Returns a bulk list of SLA summaries for all tickets assigned to the authenticated agent.

- **Authorization:** Requires a valid bearer JWT with `ROLE_AGENT` and a numeric `userId` claim. Agent identity is derived solely from the JWT; client-supplied agent IDs are never accepted. `USER` and `ADMIN` requests receive `403 Forbidden`; unauthenticated or invalid JWT requests receive `401 Unauthorized`.
- **Upstream lookup & batching:** Calls Ticket Service `GET /api/agents/tickets` with the caller's bearer token, cross-checks `assignedAgentId` against the JWT `userId`, and batch-loads `ticket_deadlines` and `sla_alerts` in two repository queries (no N+1).
- **Response fields:** Array of objects with `ticketId`, `ticketCode`, `title`, `ticketStatus`, `priority`, `warnAt`, `dueAt`, `resolvedAt`, `status` (`SLA_UNAVAILABLE`, `PENDING_CREATION`, `ON_TRACK`, `DUE_SOON`, `BREACHED`, `RESOLVED_ON_TIME`, `RESOLVED_LATE`), `outcome` (`ON_TIME`, `LATE`, or `null`), and `alerts` (`[{ kind, triggeredAt }]`).
- **Edge cases:** Empty queues return `[]` without querying SLA tables. Assigned tickets missing a `ticket_deadlines` row return `status: "SLA_UNAVAILABLE"` with null SLA timestamps rather than failing the queue.
- **Error responses:** `401` for missing/invalid JWT or missing `userId` claim, `403` for non-`AGENT` roles, and `503` if the Ticket Service is unreachable.
- **Frontend queue behavior (`TicketList.jsx`):** Provides `All`, `Due soon`, and `Breached` filters derived from authoritative SLA state (excluding resolved/closed tickets and missing-SLA rows from active warning/breach filters), full-queue summary counts (`Assigned tickets`, `Due soon`, `Active breached`, plus awaiting-SLA count), browser-local `dueAt` display with UTC tooltip (never substituting `warnAt`), and distinct loading, empty-queue, filtered-empty, unavailable-SLA, and retryable error states.

## Agent warning/breach alerts API

`GET /api/sla/agents/me/alerts`

Returns paginated SLA warning and breach alerts strictly scoped to tickets assigned to the authenticated agent.

- **Authorization:** Requires a valid bearer JWT with `ROLE_AGENT` and a numeric `userId` claim. Agent identity comes solely from the JWT; client-supplied `agentId` parameters are ignored. `USER` and `ADMIN` requests receive `403 Forbidden`; unauthenticated or invalid JWT requests receive `401 Unauthorized`.
- **Query parameters:**
  - `page` (default `0`, must be `>= 0`)
  - `size` (default `10`, must be `1..100`)
  - `type` (optional: `WARNING` or `BREACH`; omit for both)
  - `priority` (optional: `LOW`, `MEDIUM`, `HIGH`, `CRITICAL`)
  - `ticketStatus` (optional: `OPEN`, `ASSIGNED`, `IN_PROGRESS`, `RESOLVED`, `CLOSED`)
  - `search` (optional substring match on ticket ID, `ticketCode`, or `title`; max 100 chars)
  - `includeResolved` (default `false`; when `false`, only active unresolved alerts are returned)
  - `sortBy` (default `dueAt`; allowed: `dueAt`, `ticketId`, `priority`)
  - `sortDir` (default `asc`; allowed: `asc`, `desc`; always includes `ticketId ASC` tie-breaker)
- **Resolved-ticket behavior:** Resolved/closed tickets (`deadline.resolvedAt != null` or Ticket Service status `RESOLVED`/`CLOSED`) never appear as active alerts (`includeResolved=false`). When `includeResolved=true`, resolved/closed tickets with a genuine historical `BREACH` (`resolvedAt > dueAt` or persisted `BREACH` alert) or `WARNING` alert are returned with `active: false`, preserving `outcome` (`ON_TIME` / `LATE`), `resolvedAt`, and persisted `alerts`. Tickets missing an SLA record or `dueAt` are excluded safely without fabricating deadlines.
- **Example request:**
  ```http
  GET /api/sla/agents/me/alerts?type=BREACH&page=0&size=10&sortBy=dueAt&sortDir=asc
  Authorization: Bearer <agent-jwt>
  ```
- **Example response (`200 OK`):**
  ```json
  {
    "content": [
      {
        "ticketId": 5001,
        "ticketCode": "TKT-5001",
        "title": "Gateway outage",
        "ticketStatus": "IN_PROGRESS",
        "priority": "CRITICAL",
        "alertType": "BREACH",
        "active": true,
        "slaStatus": "BREACHED",
        "outcome": null,
        "warnAt": "2027-01-02T11:20:00Z",
        "dueAt": "2027-01-02T11:30:00Z",
        "resolvedAt": null,
        "triggeredAt": "2027-01-02T11:30:00Z",
        "alerts": [
          { "kind": "BREACH", "triggeredAt": "2027-01-02T11:30:00Z" }
        ]
      }
    ],
    "page": 0,
    "size": 10,
    "totalElements": 1,
    "totalPages": 1,
    "summary": { "warningCount": 0, "breachCount": 1, "totalActive": 1 }
  }
  ```
- **Error responses:** `400` for invalid pagination, filter, search, or sort values; `401` for missing/invalid JWT or missing `userId` claim; `403` for non-`AGENT` roles; `503` if the Ticket Service is unreachable.
- **Run focused tests:**
  ```powershell
  mvn -f sla-service/pom.xml test -Dtest=AgentSlaAlertContractTest,AgentSlaAlertServiceTest,AgentSlaAlertSecurityTest,AgentSlaAlertPaginationTest,AgentSlaAlertIntegrationTest
  ```
