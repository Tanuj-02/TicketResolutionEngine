# IT Ticket Resolution Engine — Complete Project Ownership Guide (Hinglish)

> **Owner:** Vinayak (Runtime Rangers Team)  
> **Latest Assignment Date:** 30 December 2026 (Failed Routing Recovery)  
> **Branch:** `feature/vinayak-ticket-kafka-integration`  
> **Purpose:** Complete end-to-end project understanding — har microservice, database table, Kafka event, security rule, failure scenario, aur interview explanation ek jagah.

---

## SECTION 1 — Project Introduction

### IT Ticket Resolution Engine kya hai?
**IT Ticket Resolution Engine** ek enterprise **IT Helpdesk, Incident Management, Automated Routing, aur SLA Tracking** platform hai.

### Real-World Problem jo yeh solve karta hai
Badi IT companies mein rozana do tarah ki problems aati hain:
1. **Individual Employee Issues (Tickets):** Jaise laptop Wi-Fi connect na hona, VPN fail hona, ya software access chahiye.
2. **Service-Wide Outages (Incidents):** Jaise Payment API down ho jaana ya Authentication service slow ho jaana, jo poore organization ko affect karta hai.

Manual email/spreadsheet tracking se tickets galat team ke paas chale jaate hain, SLA deadlines miss hoti hain, aur admins ko workload visibility nahi milti. Yeh system poori lifecycle ko **event-driven microservices** ke through automate karta hai.

### Roles
- **`USER` (Employee):** Tickets create karta hai, apne `OPEN` unassigned tickets edit/delete karta hai, status aur SLA progress dekhta hai.
- **`AGENT` (Support Engineer):** Assigned tickets ko `IN_PROGRESS` karta hai, resolution submit karta hai (`RESOLVED`), aur `CLOSED` karta hai; assigned incidents par kaam karta hai.
- **`ADMIN` (IT Administrator):** All tickets & escalations dekhta hai, manual assignment karta hai, SLA policies & agent capacity/shifts/skills configure karta hai, incidents manage aur close karta hai.

---

## SECTION 2 — Complete Technology Stack

| Technology | Kyun use ki gayi hai? |
| :--- | :--- |
| **Java 25** | Modern records, switch expressions, strong typing, aur LTS performance. |
| **Spring Boot 4.2.0** | Microservices ke liye fast auto-configuration, embedded Tomcat, validation, scheduling. |
| **Spring Web (`spring-boot-starter-webmvc`)** | REST APIs (`@RestController`, `@RequestMapping`, `@Valid`) expose karne ke liye. |
| **Spring Data JPA + Hibernate** | Entities ko MySQL tables se map karne aur `@Lock(PESSIMISTIC_WRITE)` / `Pageable` queries ke liye. |
| **MySQL 8** | Har microservice ka apna persistent relational database schema. |
| **Flyway** | `incident-service`, `routing-service`, aur `sla-service` mein versioned SQL migrations (`V1`–`V4`) run karne ke liye. |
| **Spring Security + OAuth2 Resource Server JWT** | Stateless HS256 JWT authentication aur role-based authorization (`@PreAuthorize`, `SecurityFilterChain`). |
| **Apache Kafka** | Services ke beech asynchronous, decoupled event streaming (`ticket.created`, `routing.decided`, `ticket.resolved`). |
| **Maven** | Build, dependency management, aur JUnit/Mockito/H2 automated testing. |
| **React 19 + Vite + Redux Toolkit + RTK Query** | Fast SPA frontend (`5173`), `/api/*` proxy, auth + ticket/agent/admin/routing/SLA UI. |

---

## SECTION 3 — Complete Microservices Architecture

| Service | Directory | Port | Database (`application.properties`) | Core Responsibility |
| :--- | :--- | :--- | :--- | :--- |
| **Ticket Service** | `backend/TicketResolutionEngine` | `8080` | MySQL (`ddl-auto=update`) | Auth/JWT, Categories, Ticket CRUD, Agent Resolution, Outbox (`ticket_outbox`), Routing decision consumer (`ticket-service-routing-decisions-v1`). |
| **Incident Service** | `incident-service` | `8081` | MySQL `incident_flow` (`ddl-auto=validate`, Flyway `V1`) | Application Service catalog, Incident creation, summary API, filters, assignment, investigation notes, closure, activity timeline. |
| **Routing Service** | `routing-service` | `8082` | MySQL `routing_flow` (`ddl-auto=validate`, Flyway `V1`–`V2`) | Skills, category-skill mapping, agent shifts (UTC), agent capacity, `ticket.created` consumer (`routing-service-v1`) -> `routing.decided` producer. |
| **SLA Service** | `sla-service` | `8083` | MySQL `sla_flow` (`ddl-auto=validate`, Flyway `V1`–`V4`) | `sla_policies`, `ticket.created` & `ticket.resolved` consumer (`sla-service-v1`), `DeadlineScanner`, escalations API, agent/ticket SLA details. |

---

## SECTION 4 — Ticket Management Workflow

1. **Flow:** `React` → `/api/tickets` → `TicketController` → `TicketService` → `TicketRepository` / `TicketOutboxService` → `MySQL` → `TicketResponse`.
2. **DTOs:** `CreateTicketRequest` (`title`, `description`, `categoryId`, `priority`), `UpdateTicketRequest`, `TicketResponse`, `AgentTicketResponse`.
3. **Statuses (`TicketStatus`):** `OPEN` → `ASSIGNED` → `IN_PROGRESS` → `RESOLVED` → `CLOSED`.
4. **Priorities (`Priority`):** `LOW`, `MEDIUM`, `HIGH`, `CRITICAL`.
5. **CRUD Rules (`TicketService`):**
   - Create: Sirf `USER` role; initial status `OPEN`; `ticketCode = "IT-" + UUID`; same transaction mein `ticket.created` Outbox row save hoti hai.
   - Update / Delete: Sirf owner (`USER`, delete par `ADMIN` bhi) aur sirf jab `status == OPEN` aur `assignedAgent == null`.
6. **Agent Resolution & Closure (`AgentService`):**
   - `ASSIGNED -> IN_PROGRESS` (`PATCH /api/agents/tickets/{ticketId}/status`)
   - `IN_PROGRESS -> RESOLVED` (`PUT /api/agents/tickets/{ticketId}/resolution` ya `PATCH .../status` with `RESOLVED` jab non-blank resolution ho) → dono `resolveTicketInternal()` call karte hain.
   - `RESOLVED -> CLOSED` (`PATCH /api/agents/tickets/{ticketId}/status`) → `ticket.resolved` dubara emit **nahi** hota.

---

## SECTION 5 — Incident Management Workflow (`incident-service`)

- **Ticket vs Incident:** Ticket ek employee ki request hoti hai; **Incident** ek **Application Service** outage ko track karta hai.
- **Entities:** `ApplicationService`, `Incident`, `IncidentActivity` (enums: `IncidentSeverity`, `IncidentStatus`, `ActivityType`).
- **Controllers & Services:** `IncidentController`, `ApplicationServiceController`, `IncidentService`, `IncidentAssignmentService`, `IncidentClosureService`, `ActivityRecorder`.
- **Vinayak's Verified Contribution:**
  - Active `ApplicationService` validation on creation, unique incident code generation, initial `OPEN` status, creator identity from JWT (`IncidentPrincipal` / `CurrentUser`), creation activity recording.
  - Incident list & detail APIs with status/severity/service/assignee filters, pagination, and admin/agent visibility.
  - `GET /api/incidents/summary` (`IncidentSummaryResponse`: id, code, title, service, severity, status, assignee, createdAt) newest-first ordering + filters + pagination (`IncidentSummaryControllerTest`, `IncidentSummaryServiceTest`).
- **Teammate Extensions:** Assignment/reassignment, severity updates, acknowledgment, investigation notes, resolution, admin closure, and optimistic locking.

---

## SECTION 6 — Routing Service Workflow (`routing-service` + Ticket Service)

1. Ticket Service `ticket.created` publish karta hai (`ticketId`, `categoryId`, `priority`, `createdAt`).
2. `RoutingListener` (`routing-service-v1`) event sunta hai aur `AgentSelection` / `AgentSelectionService` run karta hai:
   - Category ke required skills (`CategorySkill`) nikalta hai.
   - Enabled agents check karta hai jo required skills rakhte hain (`AgentSkill`).
   - UTC shift window check karta hai (`AgentShift`, including overnight shifts).
   - `TicketWorkloadClient` se Naman ki authoritative active workload/capacity contract check karta hai aur free slots ke hisaab se best agent rank karta hai.
3. Result `routing.decided` topic par bhejta hai (`SELECTED` + `selectedAgentId`, ya `NO_SKILL_MATCH` / `CATEGORY_UNMAPPED` / `OFF_SHIFT` / `AT_CAPACITY`).
4. Ticket Service ka `RoutingDecisionConsumer` → `RoutingDecisionService` ticket row par `findByIdForUpdate` lock lagakar `ASSIGNED` set karta hai — aur agar Admin ne pehle hi manual assignment kar diya ho, toh `MANUAL_ASSIGNMENT_PRESERVED` record karke manual assignment ko overwrite nahi karta!

### Failed Routing Recovery (30 December Task)
- **Kyun fail hota hai routing?** Kabhi category mapped nahi hoti (`CATEGORY_UNMAPPED`), skill match nahi hota (`NO_SKILL_MATCH`), koi agent shift par nahi hota (`NO_AGENT_ON_SHIFT` / `OFF_SHIFT`), ya saare agents full capacity par hote hain (`ALL_AGENTS_AT_CAPACITY`). Ticket `OPEN` aur unassigned reh jaata hai aur `assignmentFailureReason` save ho jaata hai.
- **Admin Retry API (`POST /api/admin/tickets/{ticketId}/routing-retry`):**
  1. Sirf `ADMIN` role call kar sakta hai (`@PreAuthorize("hasRole('ADMIN')")` + `/api/admin/**`).
  2. `AdminService.retryRouting(ticketId)` `findByIdForUpdate` (`PESSIMISTIC_WRITE`) lock lagata hai taaki concurrent admins duplicate retry na bhej sakein.
  3. Verify karta hai `status == OPEN`, `assignedAgent == null`, aur `routingRetryPending == false` (`409 Conflict` otherwise).
  4. `TicketOutboxService.saveTicketCreatedRetryEvent(ticket)` ek **naya `UUID` `eventId`** banakar `ticket.created` topic ke liye `ticket_outbox` mein save karta hai (same ACID transaction mein).
  5. `Ticket.routingRetryPending = true` aur `activeRoutingEventId` save hota hai, aur `assignmentFailureReason` tab tak preserve rehta hai jab tak agla `routing.decided` na aaye.
  6. Jab `RoutingDecisionService` agla `routing.decided` process karta hai, toh `routingRetryPending` reset ho jaata hai (taaki agar phir fail ho toh admin dubara intentional retry kar sake), aur `SELECTED` hone par `assignmentFailureReason` clear ho jaata hai.

---

## SECTION 7 — Kafka & Event-Driven Architecture

- **Consumer Groups:** `routing-service-v1` (Routing Service), `sla-service-v1` (SLA Service), `ticket-service-routing-decisions-v1` (Ticket Service). Alag consumer groups ki wajah se `ticket.created` ko Routing aur SLA dono independently receive karte hain.
- **Message Key:** `String.valueOf(ticketId)` — ek hi ticket ke events same partition mein jaate hain.
- **Actual Event Contracts:**
  - `ticket.created`: `{"eventId":"...","ticketId":42,"categoryId":5,"priority":"HIGH","createdAt":"2026-12-27T04:30:00Z"}`
  - `routing.decided`: `{"eventId":"...","ticketId":42,"outcome":"SELECTED","selectedAgentId":17,"decidedAt":"2026-12-26T04:30:01Z"}`
  - `ticket.resolved`: `{"eventId":"d3f6e718-50a0-49f5-9a75-3bc2dabc1234","ticketId":42,"resolvedAt":"2026-12-28T06:20:00Z"}`

---

## SECTION 8 — Transactional Outbox

```text
[AgentService.resolveTicketInternal()]  (@Transactional)
   |-- 1. UPDATE tickets SET status='RESOLVED', resolved_at=...
   |-- 2. INSERT INTO ticket_outbox (event_id, topic='ticket.resolved', message_key='42', payload, status='PENDING')
   v
[Single MySQL ACID Commit]  (Agar Outbox fail hua -> Ticket resolution bhi ROLLBACK!)
   |
   v  (Har 1000ms @Scheduled)
[OutboxPublisher.publishPendingEvents()]
   |-- OutboxStateService.claimBatch()  (PESSIMISTIC_WRITE + lease lock)
   |-- kafkaTemplate.send(topic, key, payload).get(10s)
   |-- Ack mila -> markPublished() (status='PUBLISHED')
   |-- Failure  -> scheduleRetry() (exponential backoff, max 10 attempts -> FAILED)
```

---

## SECTION 9 — SLA Lifecycle

1. **Policies (`sla_policies`):** `LOW` (1440m / warn 120m), `MEDIUM` (480m / warn 60m), `HIGH` (120m / warn 30m), `CRITICAL` (30m / warn 10m).
2. **`ticket.created`:** `dueAt = createdAt + targetMinutes`, `warnAt = dueAt - warningLeadMinutes`, `slaStatus = ON_TRACK`.
3. **`DeadlineScanner`:** Har 10s mein `WARNING` (`warnAt <= now <= dueAt`) aur `BREACH` (`dueAt < now`) alerts `sla_alerts` mein insert karta hai.
4. **`ticket.resolved`:** `SlaLifecycleService.processTicketResolved()` **actual `event.resolvedAt()`** (kabhi Kafka arrival time nahi!) ko `dueAt` se compare karta hai:
   - `!resolvedAt.isAfter(dueAt)` → `RESOLVED_ON_TIME`
   - `resolvedAt.isAfter(dueAt)` → `RESOLVED_LATE`
   - Agar `ticket.resolved` pehle aa jaaye (`ticket.created` se), toh `PENDING_CREATION` status mein `resolvedAt` store rehta hai aur baad mein `ticket.created` aane par final `RESOLVED_ON_TIME` / `RESOLVED_LATE` set hota hai — kabhi `ON_TRACK` par reset nahi hota.

---

## SECTION 10 — My Complete Contribution (Honest Verification)

| Area | Status | Details |
| :--- | :--- | :--- |
| **A. Ticket Management** | **COMPLETE AND VERIFIED** | `Ticket`, `TicketController`, `TicketService`, `TicketRepository`, `TicketMapper`, CRUD + pagination + role checks. |
| **B. Incident Management & Summary API** | **COMPLETE AND VERIFIED** | Incident creation, active service validation, unique code, `GET /api/incidents/summary` (`IncidentSummaryResponse`), filters, `IncidentSummaryControllerTest`, `IncidentSummaryServiceTest`. |
| **C. Earlier Kafka / Routing Integration** | **COMPLETE AND VERIFIED (Merged in PR #38)** | `TicketCreated`, `OutboxEvent`, `TicketOutboxService`, `OutboxPublisher`, `OutboxStateService`, `RoutingDecisionConsumer`, `RoutingDecisionService`, `RoutingDecisionServiceTest`, `RoutingDecisionConsumerTest`. |
| **D. SLA Lifecycle Integration (27 Dec)** | **COMPLETE AND VERIFIED (Merged in PR #38)** | `V4__sla_lifecycle_idempotency.sql`, `ProcessedSlaEvent`, `SlaStatus`, `DeadlineConsumer`, `SlaLifecycleService`, `DeadlineConsumerTest`, `SlaCreationIdempotencyTest`, `SlaResolutionLifecycleTest`, `SlaLifecycleIntegrationTest`. |
| **E. 28 Dec Resolution Event Assignment** | **COMPLETE AND VERIFIED (Unit/Contract); Live Kafka+MySQL E2E Not Executed** | `TicketResolved` contract, `Ticket.resolvedAt`, atomic `TicketOutboxService.saveTicketResolvedEvent`, unified `AgentService.resolveTicketInternal`, `findByIdAndAssignedAgentIdForUpdate` pessimistic lock (`bfd93ab`), `OutboxPublisherTicketResolvedTest` (`5dfcfe8`), `TicketResolutionOutboxTest`, `TICKET_KAFKA_INTEGRATION.md` (`ab7e958`). |
| **F. 30 Dec Failed Routing Recovery** | **VERIFIED COMPLETE (Unit/Contract); Live Kafka+MySQL E2E Not Executed** | `POST /api/admin/tickets/{ticketId}/routing-retry` (`AdminController`), `RoutingRetryResponse`, `AdminService.retryRouting` (`findByIdForUpdate` + `routingRetryPending`), `TicketOutboxService.saveTicketCreatedRetryEvent` (new `eventId`), `RoutingDecisionService` retry-pending reset & failure reason preservation, plus 5 test suites (`AdminRoutingRetryContractTest`, `AdminRoutingRetryOutboxTest`, `AdminRoutingRetryConcurrencyTest`, `RoutingFailureReasonExposureTest`, `AdminRoutingRetryRegressionTest`). |

---

## SECTION 11 — Java Code Explanation

- **`TicketRepository.findByIdAndAssignedAgentIdForUpdate(ticketId, agentId)`:** `@Lock(LockModeType.PESSIMISTIC_WRITE)` lagata hai taaki do concurrent HTTP requests ek hi ticket ko simultaneously `IN_PROGRESS` padh kar double `ticket.resolved` Outbox row na daal sakein.
- **`AgentService.resolveTicketInternal(ticket, resolutionText)`:** Single source of truth for resolution. Check karta hai `status != RESOLVED` aur `status == IN_PROGRESS`, `Instant.now()` ko `resolvedAt` mein set karta hai, `Ticket` save karta hai, aur `ticketOutboxService.saveTicketResolvedEvent()` call karta hai.
- **`TicketOutboxService.saveTicketResolvedEvent(ticket, resolvedAt)`:** `@Transactional(propagation = Propagation.MANDATORY)` ensure karta hai ki yeh sirf active transaction ke andar hi chale.
- **`SlaLifecycleService.processTicketCreated` & `processTicketResolved`:** `sla_processed_events` (`INSERT IGNORE`) se event-level deduplication aur `ticketDeadlines.findByIdForUpdate` se ticket-level concurrency safety ensure karta hai.

---

## SECTION 12 — Database Design

- **Ticket Service DB:** `tickets` (`id`, `ticket_code`, `title`, `description`, `category_id`, `priority`, `status`, `resolution`, `resolved_at`, `assignment_failure_reason`, `created_by`, `assigned_agent_id`, `created_at`, `updated_at`), `ticket_outbox` (`id`, `event_id` UNIQUE, `topic`, `message_key`, `payload`, `status`, `attempts`, `next_attempt_at`, `locked_until`, `published_at`).
- **`sla_flow` (`V1`–`V4`):** `sla_policies` (`priority` PK), `ticket_deadlines` (`ticket_id` PK, `priority`, `target_minutes`, `warning_lead_minutes`, `created_at`, `warn_at`, `due_at`, `resolved_at`, `sla_status`), `sla_alerts`, `sla_processed_events` (`event_id` PK).
- **`incident_flow` & `routing_flow`:** Separate schemas; cross-service references sirf IDs (`ticketId`, `assigneeId`) aur events/REST ke through hote hain.

---

## SECTION 13 — Security

- Stateless HS256 JWT (`JwtService`, `JwtConfig`, `JwtAuthenticationFilter`).
- Token claims: `sub` (email), `userId`, `role` (`USER`, `AGENT`, `ADMIN`).
- Ticket Service: `TicketController` & `AgentController` user identity JWT se lete hain (`Authentication` / `@AuthenticationPrincipal CustomUserDetails`); `AdminService` `@PreAuthorize("hasRole('ADMIN')")` enforce karta hai.
- SLA Service: `SlaEscalationController` ADMIN-only hai; Surendra ka `TicketSlaController` owner/assigned-agent/admin access verify karta hai.

---

## SECTION 14 — Failure Scenarios

1. **Kafka unavailable:** Outbox row `ticket_outbox` mein `PENDING` rehti hai; `OutboxPublisher` catch karke `scheduleRetry()` se exponential backoff par retry karta hai.
2. **Outbox insert fails:** `saveTicketResolvedEvent` runtime exception throw karta hai → `@Transactional` poora `AgentService` method roll back karta hai → ticket `IN_PROGRESS` hi rehta hai.
3. **Duplicate resolution / close request:** `resolveTicketInternal` `RESOLVED`/`CLOSED` par `BadRequestException` throw karta hai; `RESOLVED -> CLOSED` `resolveTicketInternal` call hi nahi karta.
4. **Duplicate Kafka message:** `sla_processed_events` (`event_id` PK) aur `ticket_deadlines` (`ticket_id` PK) duplicate ko ignore karte hain.
5. **`ticket.resolved` arrives before `ticket.created`:** `PENDING_CREATION` status mein `resolved_at` save hota hai; baad mein `ticket.created` aane par `due_at` calculate hokar `RESOLVED_ON_TIME` / `RESOLVED_LATE` set hota hai.
6. **Two simultaneous resolution requests:** `findByIdAndAssignedAgentIdForUpdate` lock serialize karta hai; second request ko `status == RESOLVED` milta hai aur `BadRequestException` aata hai.
7. **Admin assigns while Routing runs:** Dono `findByIdForUpdate` lock use karte hain; Routing `assignedAgent != null` dekh kar `MANUAL_ASSIGNMENT_PRESERVED` mark karta hai.
8. **SLA deadline crossed / warning after resolution:** `DeadlineScanner` `WHERE resolved_at IS NULL` check karta hai, aur `cleanupProvisionalAlerts()` early-resolved tickets ke provisional alerts delete karta hai.

---

## SECTION 15 — How to Run and Debug

```powershell
# 1. Ticket Service unit & contract tests
cd backend\TicketResolutionEngine
mvn test "-Dtest=OutboxPublisherTicketResolvedTest,TicketResolutionOutboxTest,RoutingDecisionServiceTest,RoutingDecisionConsumerTest"

# 2. SLA Service lifecycle & unit tests
cd ..\..\sla-service
mvn test "-Dtest=DeadlineConsumerTest,SlaCreationIdempotencyTest,SlaResolutionLifecycleTest,SlaLifecycleIntegrationTest,DeadlineBoundaryTest,SlaEscalationServiceTest,SlaEscalationSecurityTest"

# 3. Safe Git checks
git status
git diff --check
```

- **Ports:** Ticket `8080`, Incident `8081`, Routing `8082`, SLA `8083`, Kafka `9092`, Frontend `5173`.
- **Env vars:** `DB_HOST`, `DB_PORT`, `DB_NAME`, `MYSQL_USERNAME`, `MYSQL_PASSWORD`, `JWT_SECRET`, `KAFKA_BOOTSTRAP_SERVERS`, `GROQ_API_KEY` (and per-service `.env` files, never committed).

---

## SECTION 16 — Technical Interview Questions

- **Why Transactional Outbox?** Dual-write problem avoid karne ke liye: DB commit aur Kafka send atomic nahi hote, isliye Outbox row same ACID transaction mein save hoti hai.
- **Why not just generate a new UUID per HTTP request for idempotency?** Kyunki do repeated HTTP calls do alag UUIDs banayengi! Isliye **domain state validation** (`status == IN_PROGRESS`) + **DB pessimistic row lock** (`PESSIMISTIC_WRITE`) zaroori hai.
- **Why `resolvedAt` instead of Kafka consume time?** Consumer lag ya downtime ki wajah se Kafka message late aa sakta hai; SLA fairness ke liye actual agent resolution timestamp (`Instant` UTC) hi authoritative hota hai.
- **Why separate DB per microservice?** Loose coupling aur independent scaling; cross-service coordination Kafka events aur scoped REST APIs se hota hai.

---

## SECTION 17 — Interview Introduction (2–3 Min Pitch)

### English Pitch
> "I worked on **IT Ticket Resolution Engine**, a Spring Boot 4 / Java 25 and React microservices platform with four backend services: Ticket Service, Incident Service, Routing Service, and SLA Service, connected via MySQL and Apache Kafka. My primary ownership covered Ticket Management CRUD, the Incident Creation and `GET /api/incidents/summary` APIs, and the event-driven integration using the Transactional Outbox pattern. Specifically, when a ticket is created or resolved by an agent, Ticket Service updates the ticket and writes the `ticket.created` or `ticket.resolved` event into `ticket_outbox` inside the same database transaction, using pessimistic row locking (`PESSIMISTIC_WRITE`) to prevent duplicate resolution events on concurrent or repeated resolve/close calls. On the consumer side, `sla-service` consumes both topics in its own `sla-service-v1` consumer group, enforces event-level (`sla_processed_events`) and ticket-level idempotency, handles out-of-order `ticket.resolved` events via `PENDING_CREATION`, and evaluates `RESOLVED_ON_TIME` vs `RESOLVED_LATE` using the actual UTC `resolvedAt` timestamp."

### Hinglish Pitch
> "Maine **IT Ticket Resolution Engine** par kaam kiya hai, jo ek Spring Boot aur React based microservices project hai jisme 4 backend services hain — Ticket, Incident, Routing, aur SLA Service — jo MySQL aur Apache Kafka se connect hoti hain. Mera main role Ticket Management, Incident Management & Summary API (`GET /api/incidents/summary`), aur Kafka Transactional Outbox integration tha. Jab employee ticket create karta hai ya agent ticket resolve karta hai, toh Ticket Service database update aur Outbox event (`ticket.created` / `ticket.resolved`) ko **ek hi transaction** mein save karti hai, aur `PESSIMISTIC_WRITE` lock se duplicate resolution events rokhti hai. Phir `OutboxPublisher` reliably Kafka par publish karta hai, aur `sla-service` apne independent consumer group (`sla-service-v1`) mein events consume karke duplicate aur out-of-order events safely handle karte hue `RESOLVED_ON_TIME` ya `RESOLVED_LATE` decide karti hai."

---

## SECTION 18 — Project Ownership Checklist

Before claiming complete ownership, make sure you can answer these 8 questions for any flow:
1. **What happens?** (e.g., Agent resolves ticket -> status becomes `RESOLVED`, `resolvedAt` saved, `ticket.resolved` queued in Outbox.)
2. **Why is it needed?** (Reliable SLA evaluation without dual-write data loss.)
3. **How did we implement it?** (Unified `resolveTicketInternal`, `PESSIMISTIC_WRITE` lock, `Propagation.MANDATORY` Outbox, `sla_processed_events`.)
4. **Which class handles it?** (`AgentService`, `TicketRepository`, `TicketOutboxService`, `OutboxPublisher`, `DeadlineConsumer`, `SlaLifecycleService`.)
5. **Which database table stores it?** (`tickets`, `ticket_outbox`, `ticket_deadlines`, `sla_processed_events`.)
6. **Which API exposes it?** (`PUT /api/agents/tickets/{ticketId}/resolution`, `PATCH /api/agents/tickets/{ticketId}/status`.)
7. **Which event communicates it?** (`ticket.resolved` with `eventId`, `ticketId`, `resolvedAt`.)
8. **What happens when it fails?** (Outbox failure rolls back ticket resolution; Kafka failure triggers `OutboxStateService.scheduleRetry` backoff; duplicate/out-of-order Kafka events are handled idempotently in `sla_flow`.)
