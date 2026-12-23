# Incident Service

Run from the repository root in PowerShell. Install JDK 25, Maven and local MySQL 8 first.

1. In MySQL, create a separate database and account. Replace the password placeholder locally.

   ```sql
   CREATE DATABASE incident_flow CHARACTER SET utf8mb4;
   CREATE USER 'incident_app'@'localhost' IDENTIFIED BY '<your-local-password>';
   GRANT ALL PRIVILEGES ON incident_flow.* TO 'incident_app'@'localhost';
   ```

2. Configure the service.

   ```powershell
   Set-Location incident-service
   Copy-Item .env.example .env
   ```

   Set INCIDENT_DB_PASSWORD in .env. The default port is 8081. Start from this directory so Spring loads .env.

3. Run `mvn spring-boot:run`. Flyway applies versioned SQL in src/main/resources/db/migration, then Hibernate validates the schema. Add new numbered migrations for schema changes. Build with `mvn package -Dmaven.test.skip=true`.

## Foundation handoff

IncidentApplication starts the service. The entity package owns Incident, ApplicationService, IncidentActivity and their enums. The repository package contains their JPA repositories. Feature owners add controllers, request/response DTOs, mapper, security and exception classes under com.runtimerangers.incident. Users live in the original application. Store only their numeric IDs here. Sign in through the ticket backend. Send its access token as a Bearer token to Incident Service. Spring Security validates the token, maps the role claim to a ROLE_ authority, and CurrentUser reads the numeric userId claim for ownership and activity records.

Feature services load the incident and perform the permission check, change, and ActivityRecorder.record call inside one @Transactional method. Pass the trusted actor ID and a short activity message (maximum 1000 characters). The recorder requires an existing transaction. Incident.version uses optimistic locking. A concurrent edit rolls back the change and its activity. Return 409 and refresh the incident before retrying. Assignment leaves status unchanged. Responder actions require the currently assigned agent. OPEN -> ACKNOWLEDGED -> INVESTIGATING -> RESOLVED -> CLOSED. Resolution requires text. Only an admin closes a resolved incident.

## Feature contracts for implementation

All paths below start with /api. These endpoints are assigned to their feature owners. Success responses use JSON. Creation returns 201 and updates return 200 with the updated resource. A catalog item contains id, name, environment, description and active. Incident detail contains id, code, title, description, applicationServiceId, severity, status, createdByUserId, assignedResponderId, resolution, createdAt, acknowledgedAt, resolvedAt, closedAt and version. Serialize timestamps in UTC. Use P1 (highest) through P4. List responses use content, page, size and totalElements. Default page 0 and size 20, maximum 100.

| Owner | Method and path | Input and access |
|---|---|---|
| Vinayak | POST /incidents | Admin sends title, description, applicationServiceId and severity. Require active catalog entry. Generate a unique code and record CREATED. |
| Vinayak | GET /incidents and GET /incidents/{id} | Admin sees all. Agent sees assigned only. Filter list by status, severity, applicationServiceId and assignedResponderId. |
| Naman | POST /application-services, GET /application-services, PATCH /application-services/{id} | Admin creates name, environment and description. Patch supplied fields, including active. Unique name/environment. |
| Naman | PATCH /incidents/{id}/assignment or PUT /incidents/{id}/assign | Admin assigns or reassigns an incident. Both endpoints use the same assignment operation and verify that the responder is an enabled agent. |
| Naman | PATCH /incidents/{id}/severity | Admin updates incident severity. Record the authenticated admin's ID in the SEVERITY_CHANGED activity. |
| Naman | PATCH /incidents/{id}/close | Admin closes a resolved incident. Record the authenticated admin's ID in the CLOSED activity. An incident that is not resolved returns 409 Conflict. |
| Surendra | GET /incidents/assigned-to-me | Paginated list scoped to authenticated agent. |
| Surendra | POST /incidents/{id}/acknowledge or /investigate | Assigned agent. Empty body. |
| Surendra | POST /incidents/{id}/notes or /resolve | Assigned agent sends message or resolution, respectively. |
| Ankit | GET /incidents/{id}/activities | Same visibility as incident detail. Page by occurredAt then id. Items include id, incidentId, actorUserId, type, message and occurredAt. |

Sahil owns 401/403 responses and agent verification. Ankit owns the global handler, validation responses and Swagger. Use status and message in error bodies. Return 400 for bad inputs, 401 for missing/invalid authentication, 403 for role denial, 404 for absent or out-of-scope incidents, 409 for invalid transitions or concurrent writes, and 503 if agent verification is unavailable. Ordinary users continue to access tickets in the existing application.

For integration, demonstrate creation, assignment, acknowledgment, investigation, resolution and closure, then check that each successful action has an activity entry and failed actions have none.

The list endpoint returns newest incidents first and applies responder visibility before pagination.

## Local integration walkthrough (23 December)

Start both backends with their local environments and the same JWT secret. From the frontend directory run npm run dev. The Vite proxy sends login and ticket requests to port 8080 and incident and catalog requests to port 8081. For parallel local instances set TICKET_PROXY_TARGET and INCIDENT_PROXY_TARGET before starting Vite, and point TICKET_BACKEND_BASE_URL at the ticket backend when starting Incident Service.

Using local demo accounts through that proxy, the admin created a catalog entry and a P2 incident, then assigned it to an enabled agent. The agent loaded the assigned queue, acknowledged, investigated and submitted a resolution. The admin closed the incident. Reading the detail returned CLOSED. The incident list and summary both returned HTTP 200.

For the verified local incident (ID 1), MySQL showed CREATED and ASSIGNED by admin 1, ACKNOWLEDGED, INVESTIGATION_STARTED and RESOLVED by agent 7, then CLOSED by admin 1. IDs are specific to this demo database. To inspect another run, substitute its ID:

```sql
SELECT type, actor_user_id FROM incident_activities
WHERE incident_id = 1 ORDER BY id;
```

A normal user's catalog creation request returned 403. A different agent's detail request returned 404.
