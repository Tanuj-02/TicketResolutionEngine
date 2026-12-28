# IT Ticket Resolution Engine — Complete Project & SLA Lifecycle Guide (Hinglish)

> **Author / Module Owner:** Vinayak  
> **Task Date:** 27 December 2026  
> **Scope:** Complete Project Architecture, Ticket Management, Incident Management, Kafka Outbox Integration, aur SLA Lifecycle Integration

---

## SECTION 1 — Project Introduction

### IT Ticket Resolution Engine kya hai?
**IT Ticket Resolution Engine** ek enterprise-grade **IT Helpdesk aur Incident Management platform** hai jo kisi bhi company ke employees, support agents, aur IT admins ko ek unified system deta hai jisse woh:
- Technical issues (jaise laptop Wi-Fi na chalna, VPN fail hona, software access) **Tickets** ke roop mein raise kar sakein.
- Major production outages (jaise Payment API down hona) **Incidents** ke roop mein track aur resolve kar sakein.
- Har ticket ko **automatically sahi skilled aur available Support Agent** ko assign kar sakein (Routing Service ke through).
- Har ticket par **SLA (Service Level Agreement)** deadline track kar sakein taaki koi bhi ticket time se late na ho.

### Real-World Problem jo yeh solve karta hai
Badi companies mein rozana hazaron IT issues aate hain. Agar sab kuch manual email ya Excel par chale toh:
1. Tickets galat team ke paas chale jaate hain ya unassigned reh jaate hain.
2. High-priority / Critical issues ka deadline miss ho jaata hai (SLA breach).
3. Admin ko visibility nahi milti ki kaunsa agent overloaded hai ya kaunsi service down hai.

Yeh system **microservices + event-driven architecture (Kafka)** use karke poori lifecycle ko automate, fast aur fault-tolerant banata hai.

---

## SECTION 2 — Complete Architecture

```text
+--------------------+         HTTP / JWT          +----------------------------------+
|  React + Vite UI   | --------------------------> |  Ticket Service (Port 8080)      |
|  (Port 5173)       |                             |  - Auth, Users, Categories       |
|  Redux Toolkit     |                             |  - Ticket CRUD & Agent Resolution|
+--------------------+                             |  - Outbox Table (ticket_outbox)  |
         |                                         +----------------------------------+
         | HTTP / JWT                                        |                  ^
         +-------------------------------+                   | OutboxPublisher  |
         |                               |                   v                  |
         v                               v         +-------------------+        |
+--------------------+         +--------------------+   Kafka (9092)   |        |
| Incident Service   |         | SLA Service        | <----------------+        |
| (Port 8081)        |         | (Port 8083)        |  ticket.created           |
| MySQL:incident_flow|         | MySQL: sla_flow    |  ticket.resolved          |
+--------------------+         +--------------------+        |                  |
                                                             v                  |
                                                   +-------------------+        |
                                                   | Routing Service   | -------+
                                                   | (Port 8082)       | routing.decided
                                                   | MySQL:routing_flow|
                                                   +-------------------+
```

### Har Component ka Role:
1. **Frontend (`frontend/`, Port 5173):** React 19 + Vite + Redux Toolkit + Tailwind CSS. `USER`, `AGENT`, aur `ADMIN` roles ke liye alag dashboards aur API integration.
2. **Ticket Service (`backend/TicketResolutionEngine/`, Port 8080):** Core monolith/service jo JWT Auth, User roles, Categories, Ticket CRUD, Agent Resolution, aur Transactional Outbox manage karti hai.
3. **Incident Service (`incident-service/`, Port 8081, DB `incident_flow`):** Major service outages (Application Services) ke incidents, severity, summary API, assignment, aur activity timeline manage karti hai.
4. **Routing Service (`routing-service/`, Port 8082, DB `routing_flow`):** `ticket.created` event sun kar skills, shift timings, aur agent capacity ke hisaab se best agent select karti hai aur `routing.decided` publish karti hai.
5. **SLA Service (`sla-service/`, Port 8083, DB `sla_flow`):** `ticket.created` aur `ticket.resolved` events sun kar `sla_policies` ke hisaab se `warn_at` aur `due_at` calculate karti hai, warnings/breaches scan karti hai, aur final `RESOLVED_ON_TIME` / `RESOLVED_LATE` decision leti hai.
6. **Apache Kafka (Port 9092):** Asynchronous event bus jo services ko loosely coupled rakhta hai.
7. **MySQL 8:** Har microservice ka apna isolated database schema (`incident_flow`, `routing_flow`, `sla_flow`, aur Ticket Service DB).
8. **JWT Authentication:** `JwtService` HS256 signed token banata hai (`userId`, `sub=email`, `role`). Har service usi shared `JWT_SECRET` se token verify karti hai.

---

## SECTION 3 — Complete End-to-End Ticket & SLA Workflow

1. **User Ticket Create karta hai (`POST /api/tickets`):**
   - Employee (`USER` role) title, description, categoryId, aur priority bhejta hai.
   - `TicketService.createTicket()` ek hi `@Transactional` block mein:
     - `tickets` table mein `OPEN` status ke saath ticket save karta hai.
     - `TicketOutboxService.saveTicketCreatedEvent()` call karke `ticket_outbox` table mein `PENDING` row save karta hai.
2. **Outbox Publisher Kafka par bhejta hai:**
   - `OutboxPublisher` har 1 second (`app.outbox.poll-delay-ms=1000`) mein `OutboxStateService.claimBatch()` se pending events lock karke `ticket.created` topic par publish karta hai.
   - Success par row `PUBLISHED` ho jaati hai; failure par exponential backoff retry schedule hota hai.
3. **Parallel Processing (Consumer Groups):**
   - **Routing Service (`routing-service-v1`)** aur **SLA Service (`sla-service-v1`)** dono ke alag consumer groups hain, isliye **dono ko independently** `ticket.created` event milta hai!
4. **Routing Service Agent Select karti hai:**
   - Category skills, agent shift, aur current workload check karke `routing.decided` (`SELECTED` ya failure reason) publish karti hai.
   - Ticket Service ka `RoutingDecisionConsumer` -> `RoutingDecisionService` use karke ticket ko `ASSIGNED` mark karta hai (duplicate events `ProcessedRoutingEvent` se ignore hote hain).
5. **SLA Service Deadline Calculate karti hai:**
   - `DeadlineConsumer.created()` -> `SlaLifecycleService.processTicketCreated()` Sahil ki `SlaPolicy` table se priority ka `target_minutes` aur `warning_lead_minutes` uthata hai:
     - `dueAt = createdAt + targetMinutes`
     - `warnAt = dueAt - warningLeadMinutes`
   - `ticket_deadlines` mein ek unique row (`sla_status = ON_TRACK`) aur `sla_processed_events` mein `eventId` ek hi transaction mein save hota hai.
6. **Warning & Breach Scanning:**
   - `DeadlineScanner` har 10 second mein check karta hai: agar `warnAt <= now <= dueAt` toh `WARNING` alert, aur `dueAt < now` toh `BREACH` alert `sla_alerts` mein insert karta hai.
7. **Agent Ticket Resolve karta hai:**
   - Agent `ASSIGNED -> IN_PROGRESS` karta hai, phir `provideResolution()` ya `updateStatus(RESOLVED)` call karta hai.
   - `AgentService.resolveTicketInternal()` common method `resolvedAt` save karta hai, status `RESOLVED` set karta hai, aur **ek hi DB transaction mein** `ticket.resolved` Outbox event persist karta hai.
8. **SLA Service Final Status Decide karti hai:**
   - `DeadlineConsumer.resolved()` -> `SlaLifecycleService.processTicketResolved()` `ticket_deadlines` par `resolvedAt` save karta hai aur check karta hai:
     - `if (!resolvedAt.isAfter(dueAt))` -> `RESOLVED_ON_TIME`
     - `else` -> `RESOLVED_LATE`
   - Agar agent ne `dueAt` se pehle resolve kar diya aur beech mein koi provisional alert ban gaya tha, toh woh clean up ho jaata hai.

---

## SECTION 4 — Incident Management Workflow

- **Ticket vs Incident:** Ticket ek individual employee ki request hoti hai (e.g., "Mera Outlook crash ho raha hai"). **Incident** ek bade technical failure ko track karta hai jo kisi **Application Service** (e.g., "Payment Gateway API") ko affect karta hai.
- **Application Service:** `ApplicationService` entity har service ko represent karti hai; incident creation par validate hota hai ki affected service valid aur active hai.
- **Unique Incident Code & Creation:** `IncidentService` unique incident code generate karta hai aur `ActivityRecorder` ke through creation activity (`IncidentActivity`) record karta hai.
- **Admin & Agent Permissions:** Role-based security decide karti hai kaun incident create, assign, investigate, resolve ya close kar sakta hai.
- **Incident Summary API (`GET /api/incidents/summary`):** Vinayak ka banaya hua `IncidentSummaryResponse` lightweight fields (ID, code, title, service, severity, status, assignee, createdAt) newest-first order mein filters aur pagination ke saath return karta hai.
- **Full Lifecycle:** Assignment -> Agent Acknowledgment -> Investigation & Investigation Notes -> Resolution -> Administrator Closure -> Complete Activity Timeline (`IncidentActivityRepository`).

---

## SECTION 5 — My Complete Contribution (Honest Verification)

| Category | Verified Work |
| :--- | :--- |
| **Verified Completed Work (Earlier)** | • **Ticket Management:** `Ticket` entity, `TicketController`, `TicketService` (CRUD, pagination, role checks), `CreateTicketRequest`/`UpdateTicketRequest`/`TicketResponse`, `TicketMapper`, `TicketRepository`.<br>• **Incident Management & Summary API:** Incident DTOs, creation, service validation, unique code, `GET /api/incidents/summary` (`IncidentSummaryControllerTest`, `IncidentSummaryServiceTest`).<br>• **Kafka Outbox & Routing Integration:** `TicketCreated` event, `OutboxEvent`, `TicketOutboxService`, `OutboxPublisher`, `OutboxStateService`, `RoutingDecisionConsumer`, `RoutingDecisionService`, `RoutingDecisionServiceTest`, `RoutingDecisionConsumerTest`. |
| **New Assigned SLA Work (Completed Now)** | • **Task 1:** Connected `DeadlineConsumer` (`sla-service-v1`) cleanly to `ticket.created` via `TicketCreatedEvent` and `SlaLifecycleService`.<br>• **Task 2:** Added Flyway `V4__sla_lifecycle_idempotency.sql` (`sla_processed_events` + `sla_status`), `ProcessedSlaEvent`, pessimistic locking, and original-deadline preservation.<br>• **Task 3:** Added `Ticket.resolvedAt`, `TicketResolved`, `TicketOutboxService.saveTicketResolvedEvent`, unified `AgentService.resolveTicketInternal` across both resolution paths with duplicate-resolution guard.<br>• **Task 4:** Implemented `TicketResolvedEvent` consumer and `RESOLVED_ON_TIME` / `RESOLVED_LATE` calculation using `resolvedAt` vs `dueAt`.<br>• **Task 5:** Handled out-of-order (`ticket.resolved` before `ticket.created`) via `PENDING_CREATION` state, never resetting resolved tickets to `ON_TRACK`, plus concurrency & integration tests. |
| **Known Pre-Existing Limitation (Not My Code)** | • `sla-service`'s pre-existing `SlaEscalationIntegrationTest` fails in H2 because `V2__update_sla_policy_constraints.sql` uses `DROP CONSTRAINT CONSTRAINT_1` (MySQL/older-H2 syntax). Sahil's `V2` migration was left untouched per team rules. |

---

## SECTION 6 — My Code Explanation (Step-by-Step)

### 1. `TicketOutboxService.java` (Ticket Service)
- `@Transactional(propagation = Propagation.MANDATORY)` ensure karta hai ki yeh method **kabhi bhi** bina existing database transaction ke call na ho.
- `saveTicketResolvedEvent(Ticket ticket, Instant resolvedAt)` event ko JSON string mein serialize karta hai (`tools.jackson.databind.ObjectMapper`) aur `OutboxEvent` entity ko `ticket_outbox` table mein `PENDING` status ke saath save karta hai.

### 2. `AgentService.java` (Ticket Service)
- Pehle `provideResolution()` aur `updateStatus(..., RESOLVED)` alag-alag status update karte the.
- Ab dono ek common method `resolveTicketInternal(Ticket ticket, String resolutionText)` call karte hain:
  1. Agar `ticket.getStatus() == TicketStatus.RESOLVED` hai toh `BadRequestException` throw hota hai -> **duplicate event kabhi nahi banega**.
  2. Status `IN_PROGRESS` verify karta hai.
  3. `Instant.now()` ko `ticket.setResolvedAt(resolvedAt)` mein store karta hai.
  4. `ticketRepository.save(ticket)` aur `ticketOutboxService.saveTicketResolvedEvent(savedTicket, resolvedAt)` **ek hi transaction** mein run hote hain. Agar Outbox save fail hua, toh ticket resolution bhi roll back ho jaata hai!

### 3. `DeadlineConsumer.java` & `SlaLifecycleService.java` (SLA Service)
- `DeadlineConsumer` sirf Kafka message deserialize aur validate karta hai (thin listener), aur business logic `SlaLifecycleService` mein hai.
- `claimEvent(...)` `INSERT IGNORE INTO sla_processed_events` se check karta hai ki kya yeh `eventId` pehle process ho chuka hai.
- `ticketDeadlines.findByIdForUpdate(ticketId)` row par pessimistic lock lagata hai taaki concurrent threads ek hi ticket ko corrupt na karein.
- Out-of-order scenario mein `PENDING_CREATION` status `resolvedAt` ko safely database mein hold karta hai jab tak `ticket.created` na aa jaaye.

---

## SECTION 7 — System Design Concepts

- **Microservices & Database Ownership:** Har service ka apna DB hai (`sla_flow`, `routing_flow`, `incident_flow`). Koi service doosri service ke DB table ko directly query nahi karti — communication ya toh REST API ya Kafka events se hota hai.
- **Synchronous vs Asynchronous:** Login / Ticket Create UI ke liye synchronous REST chahiye (turant response). Routing aur SLA calculation asynchronous Kafka events se hote hain taaki agar Routing Service 2 second slow ho toh user ka Ticket Create slow na ho.
- **Transactional Outbox Pattern:** Agar hum DB save ke baad directly `kafkaTemplate.send()` karein aur beech mein server crash ho jaaye, toh DB mein ticket hoga par Kafka par event nahi! Outbox pattern mein ticket aur event **ek hi DB transaction** mein save hote hain, aur background `OutboxPublisher` reliable delivery + retry ensure karta hai.
- **Consumer Groups:** `routing-service-v1` aur `sla-service-v1` alag consumer groups hain, isliye Kafka dono ko har message ki apni copy deta hai.
- **Idempotency & Duplicate Events:** Network retry ki wajah se Kafka "at-least-once" delivery deta hai. `sla_processed_events` (`event_id` PK) + `ticket_deadlines` (`ticket_id` PK) ensure karte hain ki chahe event 10 baar aaye, result hamesha 1 hi record aur exact same deadline rahega.
- **Out-of-Order Events:** Kafka mein do alag topics (`ticket.created` aur `ticket.resolved`) ke beech ordering guarantee nahi hoti. Isliye `PENDING_CREATION` state DB mein resolution timestamp ko safely store karta hai.

---

## SECTION 8 — Real-World Examples

1. **Employee cannot log in:** Employee ticket create karta hai (`HIGH` priority, `120 min` target). `10:00 AM` par `createdAt` -> SLA `dueAt = 12:00 PM`, `warnAt = 11:30 AM`.
2. **Payment API down:** Yeh single user issue nahi balki service outage hai -> `Incident Service` mein `CRITICAL` incident banta hai aur activity timeline track hoti hai.
3. **Agent resolves BEFORE deadline:** Agent `11:20 AM` par resolve karta hai. `!11:20.isAfter(12:00)` true -> SLA status **`RESOLVED_ON_TIME`**.
4. **Agent resolves EXACTLY at deadline:** Agent `12:00:00 PM` par resolve karta hai. `!12:00.isAfter(12:00)` true -> SLA status **`RESOLVED_ON_TIME`**.
5. **Agent resolves AFTER deadline:** Agent `12:05 PM` par resolve karta hai -> SLA status **`RESOLVED_LATE`**, aur yeh Admin ke Escalations queue (`RESOLVED_LATE`) mein dikhta hai.

---

## SECTION 9 — Interview Preparation (Q&A)

1. **Q: Aapne Transactional Outbox kyun use kiya, direct `KafkaTemplate.send()` kyun nahi?**
   - **A:** Direct Kafka send DB transaction ka part nahi hota. Agar DB commit ho gaya aur Kafka broker down hua toh event lose ho jaayega (dual-write problem). Outbox mein ticket aur `ticket_outbox` row ek hi ACID transaction mein commit hote hain.
2. **Q: Agar `ticket.resolved` Kafka par `ticket.created` se pehle aa jaaye toh kya hoga?**
   - **A:** `SlaLifecycleService` resolution event ko drop nahi karta; woh `ticket_deadlines` mein `resolved_at` aur `PENDING_CREATION` status save kar deta hai. Jab baad mein `ticket.created` aata hai, toh original `createdAt` + `SlaPolicy` se `dueAt` calculate karke `resolved_at` se compare hota hai aur final `RESOLVED_ON_TIME` ya `RESOLVED_LATE` set ho jaata hai — kabhi `ON_TRACK` par reset nahi hota.
3. **Q: Duplicate events ko aapne kaise handle kiya?**
   - **A:** Do layers par: (1) `sla_processed_events` table mein `event_id` primary key par `INSERT IGNORE` (event-level idempotency), aur (2) `ticket_deadlines` mein `ticket_id` primary key + `@Lock(PESSIMISTIC_WRITE)` aur `created_at IS NULL` / `resolved_at IS NULL` guards (business-entity idempotency).
4. **Q: SLA on-time vs late decision ke liye aap Kafka message receive time kyun use nahi karte?**
   - **A:** Agar Kafka lag ya consumer restart ki wajah se message 20 minute baad consume ho, toh receive time galat hoga. Isliye humesha Ticket Service se aaya hua `event.resolvedAt()` vs `dueAt` compare kiya jaata hai.
5. **Q: `AgentService` mein resolution ke kitne paths the aur aapne kya fix kiya?**
   - **A:** Do paths the: `provideResolution()` aur `updateStatus(..., RESOLVED)`. Dono ko ek common `resolveTicketInternal()` method mein unify kiya jo `resolvedAt` save karta hai, already-`RESOLVED` ticket par exception throw karta hai, aur ek hi transaction mein `ticket.resolved` outbox event likhta hai.

---

## SECTION 10 — My Ownership Guide (Quick Commands & Debugging)

### Important Folders
- Ticket Service: `backend/TicketResolutionEngine/src/main/java/com/runtimerangers/ticketresolutionengine/`
- SLA Service: `sla-service/src/main/java/com/runtimerangers/sla/`
- SLA Migrations: `sla-service/src/main/resources/db/migration/` (`V1`–`V4`)

### How to Run Tests
```powershell
# Ticket Service unit tests
cd backend\TicketResolutionEngine
mvn test "-Dtest=TicketResolutionOutboxTest,RoutingDecisionServiceTest,RoutingDecisionConsumerTest"

# SLA Service lifecycle & unit tests
cd ..\..\sla-service
mvn test "-Dtest=DeadlineConsumerTest,SlaCreationIdempotencyTest,SlaResolutionLifecycleTest,SlaLifecycleIntegrationTest,DeadlineBoundaryTest,SlaEscalationServiceTest,SlaEscalationSecurityTest"
```

### Inspecting MySQL Data Locally
```sql
-- Check Outbox events in Ticket Service DB
SELECT id, event_id, topic, message_key, status, attempts, published_at FROM ticket_outbox ORDER BY id DESC;

-- Check SLA Deadlines & Processed Events in sla_flow
SELECT ticket_id, priority, created_at, warn_at, due_at, resolved_at, sla_status FROM sla_flow.ticket_deadlines;
SELECT event_id, event_type, ticket_id, processed_at FROM sla_flow.sla_processed_events ORDER BY processed_at DESC;
```
