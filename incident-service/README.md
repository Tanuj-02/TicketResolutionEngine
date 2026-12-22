# Incident Management Service

The **Incident Management Service** is a Spring Boot microservice within the Ticket Resolution Engine platform for tracking production incidents, responder workflows, immutable activity timelines, and standardized error responses.

## Technology Stack

- **Language:** Java 25
- **Framework:** Spring Boot 4.2.0 (Spring Web MVC, Spring Data JPA, Spring Security, OAuth2 Resource Server, Bean Validation)
- **Database & Migrations:** MySQL 8 + Flyway
- **API Documentation:** Springdoc OpenAPI / Swagger UI (`3.2.1`)
- **Utilities:** Lombok, Jackson
- **Testing:** JUnit 5, Spring Boot Test, MockMvc, H2 (MySQL compatibility mode)

## Prerequisites

- JDK 25
- Maven (or use the repository wrapper `../backend/TicketResolutionEngine/mvnw`)
- Local MySQL 8 instance

## Database Setup

In MySQL, create a separate database and account. Replace the password placeholder locally:

```sql
CREATE DATABASE incident_flow CHARACTER SET utf8mb4;
CREATE USER 'incident_app'@'localhost' IDENTIFIED BY '<your-local-password>';
GRANT ALL PRIVILEGES ON incident_flow.* TO 'incident_app'@'localhost';
```

## Environment Variable Configuration

Copy `.env.example` to `.env` inside `incident-service/` and fill in your local values (never commit real passwords or JWT secrets):

- **PowerShell:**
  ```powershell
  Set-Location incident-service
  Copy-Item .env.example .env
  ```
- **macOS / Linux:**
  ```bash
  cd incident-service
  cp .env.example .env
  ```

| Variable | Description | Default |
|---|---|---|
| `INCIDENT_DB_URL` | JDBC URL for the MySQL database | `jdbc:mysql://localhost:3306/incident_flow` |
| `INCIDENT_DB_USER` | MySQL database username | `incident_app` |
| `INCIDENT_DB_PASSWORD` | MySQL database password (**required**) | *(none)* |
| `INCIDENT_PORT` | HTTP server port | `8081` |
| `JWT_SECRET` | Base64-encoded HS256 secret (≥ 32 decoded bytes, shared with auth service; **required**) | *(none)* |
| `TICKET_BACKEND_BASE_URL` | Base URL of the main Ticket Resolution Engine backend | `http://localhost:8080` |
| `APP_CORS_ALLOWED_ORIGINS` | Comma-separated allowed frontend origins | `http://localhost:5173` |

## Startup & Build Commands

Run from `incident-service/` so Spring loads `.env`:

```bash
# Start the service (Flyway applies migrations, then Hibernate validates the schema)
mvn spring-boot:run

# Run tests
mvn test

# Package without tests
mvn package -Dmaven.test.skip=true
```

> If Maven is not installed globally, use `bash ../backend/TicketResolutionEngine/mvnw` in place of `mvn`.

Flyway applies versioned SQL in `src/main/resources/db/migration`, then Hibernate validates the schema. Add new numbered migrations for schema changes.

## Swagger / OpenAPI Documentation

Once the service is running locally:

- **Swagger UI:** `http://localhost:8081/swagger-ui/index.html`
- **OpenAPI JSON:** `http://localhost:8081/v3/api-docs`

## Authentication Instructions

All `/api/**` endpoints are stateless JWT-protected resources using `HS256` tokens issued by `ticket-resolution-engine`.

1. Obtain a JWT access token from the login endpoint of the main Ticket Resolution Engine backend.
2. In **Swagger UI**, click **Authorize**, paste the raw JWT token (without the `Bearer ` prefix), and confirm.
3. For `curl` or HTTP clients, send the header:
   ```http
   Authorization: Bearer <your-jwt-token>
   ```

Expected JWT claims include `userId` (numeric user ID), `role` (`ADMIN`, `AGENT`, or `USER`), and `iss: "ticket-resolution-engine"`.

## API Endpoint Overview

All paths below start with `/api`. Success responses use JSON. Creation returns `201` and updates return `200` with the updated resource. A catalog item contains `id`, `name`, `environment`, `description` and `active`. Incident detail contains `id`, `code`, `title`, `description`, `applicationServiceId`, `severity`, `status`, `createdByUserId`, `assignedResponderId`, `resolution`, `createdAt`, `acknowledgedAt`, `resolvedAt`, `closedAt` and `version`. Serialize timestamps in UTC. Use `P1` (highest) through `P4`. List responses use `content`, `page`, `size` and `totalElements`. Default `page` is `0`, `size` is `20`, maximum `100`.

| Owner | Method and path | Input and access |
|---|---|---|
| Sahil | `PUT /incidents/{incidentId}/assign` | Admin assigns an enabled agent (`agentId`). |
| Vinayak | `POST /incidents` | Admin sends `title`, `description`, `applicationServiceId` and `severity`. Require active catalog entry. Generate a unique code and record `CREATED`. |
| Vinayak | `GET /incidents` and `GET /incidents/{id}` | Admin sees all. Agent sees assigned only. Filter list by `status`, `severity`, `applicationServiceId` and `assignedResponderId`. |
| Naman | `POST /application-services`, `GET /application-services`, `PATCH /application-services/{id}` | Admin creates `name`, `environment` and `description`. Patch supplied fields, including `active`. Unique `name`/`environment`. |
| Naman | `PATCH /incidents/{id}/assignment` or `/severity` | Admin sends `assignedResponderId` or `severity`. Confirm responder is an enabled agent through Sahil's lookup. |
| Naman | `POST /incidents/{id}/close` | Admin. Empty body. |
| Surendra | `GET /incidents/assigned-to-me` | Paginated list scoped to authenticated agent. |
| Surendra | `POST /incidents/{id}/acknowledge` or `/investigate` | Assigned agent. Empty body. |
| Surendra | `POST /incidents/{id}/notes` or `/resolve` | Assigned agent sends `message` or `resolution`, respectively. |
| Ankit | `GET /incidents/{incidentId}/activities` | Admin or assigned agent. Supports `page`, `size` (1–100), and `sort` (`occurredAt` or `id`, `asc`/`desc`). |

## Error Response Examples

All controller exceptions are handled centrally by `GlobalExceptionHandler` using the `ErrorResponse` JSON contract without exposing stack traces, credentials, or SQL details.

### 404 Not Found
```json
{
  "timestamp": "2026-12-22T10:30:00Z",
  "status": 404,
  "error": "NOT_FOUND",
  "message": "Incident not found",
  "path": "/api/incidents/999/activities"
}
```

### 400 Validation Failed
```json
{
  "timestamp": "2026-12-22T10:30:00Z",
  "status": 400,
  "error": "VALIDATION_FAILED",
  "message": "Request validation failed",
  "path": "/api/incidents/10/assign",
  "fieldErrors": {
    "agentId": "Agent ID is required"
  }
}
```

### 409 Concurrent Update (Optimistic Locking)
```json
{
  "timestamp": "2026-12-22T10:30:00Z",
  "status": 409,
  "error": "CONCURRENT_UPDATE",
  "message": "This incident was modified by another user. Please refresh and try again.",
  "path": "/api/incidents/10"
}
```

## Activity Timeline API Example

**Request:**
```http
GET /api/incidents/10/activities?page=0&size=20&sort=occurredAt,desc HTTP/1.1
Authorization: Bearer <your-jwt-token>
```

**Response (`200 OK`):**
```json
{
  "content": [
    {
      "id": 2,
      "incidentId": 10,
      "actorUserId": 102,
      "type": "ASSIGNED",
      "message": "Incident assigned to agent ID: 202",
      "occurredAt": "2026-12-22T10:35:00Z"
    },
    {
      "id": 1,
      "incidentId": 10,
      "actorUserId": 101,
      "type": "CREATED",
      "message": "Incident created",
      "occurredAt": "2026-12-22T10:30:00Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 2,
  "totalPages": 1
}
```

## Foundation Handoff

`IncidentApplication` starts the service. The `entity` package owns `Incident`, `ApplicationService`, `IncidentActivity` and their enums. The `repository` package contains their JPA repositories. Feature owners add controllers, request/response DTOs, mapper, security and exception classes under `com.runtimerangers.incident`. Users live in the original application. Store only their numeric IDs here. The existing login issues the token. Sahil owns token validation and supplies authenticated user ID and role to the feature services.

Feature services load the incident and perform the permission check, change, and `ActivityRecorder.record` call inside one `@Transactional` method. Pass the trusted actor ID and a short activity message (maximum 1000 characters). The recorder requires an existing transaction. `Incident.version` uses optimistic locking. A concurrent edit rolls back the change and its activity. Return `409` and refresh the incident before retrying. Assignment leaves status unchanged. Responder actions require the currently assigned agent. Lifecycle: `OPEN -> ACKNOWLEDGED -> INVESTIGATING -> RESOLVED -> CLOSED`. Resolution requires text. Only an admin closes a resolved incident.

Sahil owns 401/403 security filter responses and agent verification. Ankit owns the global exception handler, validation/concurrency error handling, paginated activity timeline API, and Swagger documentation. Use `status` and `message` in error bodies. Return `400` for bad inputs, `401` for missing/invalid authentication, `403` for role/permission denial, `404` for absent incidents, `409` for invalid transitions or concurrent writes, and `503` if agent verification is unavailable. Ordinary users continue to access tickets in the existing application.

For integration, demonstrate creation, assignment, acknowledgment, investigation, resolution and closure, then check that each successful action has an activity entry and failed actions have none.

The create, list and detail endpoints use IncidentPrincipal(userId) as Spring Security's authenticated principal. Sahil's integration must supply the verified numeric user ID and ROLE_ADMIN or ROLE_AGENT authorities. The list endpoint returns newest incidents first and applies responder visibility before pagination.
