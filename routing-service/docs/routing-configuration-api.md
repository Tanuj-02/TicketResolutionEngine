# Routing Configuration API Reference (`routing-service`)

Base URL (local default): `http://localhost:8082`  
Interactive API docs (when `routing-service` is running):
- Swagger UI: `http://localhost:8082/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8082/v3/api-docs`

---

## Authentication & Authorization

- All `/api/routing/**` endpoints require an HS256 JWT issued by `backend/TicketResolutionEngine` in the header:
  ```text
  Authorization: Bearer <jwt>
  ```
- Required role: `ADMIN` (`ROLE_ADMIN`).
- Missing/invalid JWT returns `401 Unauthorized`.
- Authenticated non-admin user (e.g. `ROLE_USER` or `ROLE_AGENT`) returns `403 Forbidden`.
- Standard error payload format (aligned with `backend/TicketResolutionEngine`):
  - Single error:
    ```json
    {
      "message": "Agent not found with id: 99"
    }
    ```
  - Field validation error (`400 Bad Request`):
    ```json
    {
      "message": "Skill name is required",
      "fieldErrors": {
        "name": "Skill name is required"
      }
    }
    ```

---

## Schema Migrations

- `V1__routing_foundation.sql` defines `skills`, `category_skills`, `agent_skills`, `agent_shifts`, `agent_capacities`, and `routing_attempts`.
- `V2__skill_metadata.sql` extends `skills` with `description VARCHAR(500) NULL` and `active BOOLEAN NOT NULL DEFAULT TRUE`.

---

## Endpoints

### 1. Skills (`/api/routing/skills`)

#### `POST /api/routing/skills`
Creates a routing skill (`201 Created`). Duplicate names (case-insensitive after trimming) return `409 Conflict`.

Request:
```json
{
  "name": "Java",
  "description": "Backend JVM and Spring Boot incidents",
  "active": true
}
```
Response (`201 Created`):
```json
{
  "id": 1,
  "name": "Java",
  "description": "Backend JVM and Spring Boot incidents",
  "active": true
}
```

#### `GET /api/routing/skills`
Lists all skills sorted alphabetically by name, or filters by `?active=true` / `?active=false`.

Response (`200 OK`):
```json
[
  {
    "id": 1,
    "name": "Java",
    "description": "Backend JVM and Spring Boot incidents",
    "active": true
  }
]
```

#### `PUT /api/routing/skills/{skillId}`
Updates a skill's `name`, `description`, and optional `active` flag (`404` if missing, `409` on case-insensitive name collision with another skill).

---

### 2. Category Skill Mapping (`/api/routing/categories`)

> Note: `V1__routing_foundation.sql` models `category_skills.category_id` as the primary key (one required skill per ticket category).

#### `GET /api/routing/categories`
Lists all configured category-to-skill mappings sorted by `categoryId`.

#### `GET /api/routing/categories/{categoryId}/skill`
Gets the configured required skill mapping for `categoryId` (`404` if not configured).

#### `PUT /api/routing/categories/{categoryId}/skill`
Assigns or replaces the required skill for `categoryId`. Verifies the category exists via `ticket.backend.base-url` (`GET /api/categories`) and requires the referenced `skillId` to exist and be `active = true`.

Request:
```json
{
  "skillId": 1
}
```
Response (`200 OK`):
```json
{
  "categoryId": 3,
  "skillId": 1,
  "skillName": "Java",
  "skillActive": true
}
```

---

### 3. Agent Skills (`/api/routing/agents/{agentId}/skills`)

#### `PUT /api/routing/agents/{agentId}/skills`
Atomically replaces the agent's skill assignments. Validates the agent via `GET /api/admin/agents/{agentId}/verify` (`404` if missing or not an agent, `400` if account disabled), rejects missing (`404`) or inactive (`400`) skills, and deduplicates `skillIds`. Pass `"skillIds": []` to clear all skills.

Request:
```json
{
  "skillIds": [1, 2]
}
```
Response (`200 OK`):
```json
{
  "agentId": 7,
  "skills": [
    {
      "id": 1,
      "name": "Java",
      "description": "Backend JVM and Spring Boot incidents",
      "active": true
    },
    {
      "id": 2,
      "name": "Networking",
      "description": null,
      "active": true
    }
  ]
}
```

#### `GET /api/routing/agents/{agentId}/skills`
Verifies the agent exists/is active and returns their currently assigned skills.

---

### 4. Agent Shifts (`/api/routing/agents/{agentId}/shift`)

#### `PUT /api/routing/agents/{agentId}/shift`
Replaces the agent's UTC shift windows (`Instant`). Rejects any window where `startsAt >= endsAt` or either timestamp is missing (`400`).

Request:
```json
{
  "shifts": [
    {
      "startsAt": "2026-12-28T09:00:00Z",
      "endsAt": "2026-12-28T17:00:00Z"
    }
  ]
}
```
Response (`200 OK`):
```json
{
  "agentId": 7,
  "shifts": [
    {
      "id": 10,
      "startsAt": "2026-12-28T09:00:00Z",
      "endsAt": "2026-12-28T17:00:00Z"
    }
  ]
}
```

---

### 5. Agent Capacity (`/api/routing/agents/{agentId}/capacity`)

#### `PUT /api/routing/agents/{agentId}/capacity`
Creates or updates the agent's maximum concurrent active ticket limit (`maxActive >= 0`). Set `0` to temporarily pause automatic ticket assignment for the agent.

Request:
```json
{
  "maxActive": 5
}
```
Response (`200 OK`):
```json
{
  "agentId": 7,
  "maxActive": 5
}
```

---

### 6. Combined Agent Routing Configuration (`/api/routing/agents/{agentId}/configuration`)

#### `GET /api/routing/agents/{agentId}/configuration`
Returns the agent's complete routing snapshot, including assigned skills, UTC shifts sorted chronologically, configured `maxActive` (or `null` if unset), and any `categoryMappings` covered by those skills.

Response (`200 OK`):
```json
{
  "agentId": 7,
  "skillIds": [1],
  "skills": [
    {
      "id": 1,
      "name": "Java",
      "description": "Backend JVM and Spring Boot incidents",
      "active": true
    }
  ],
  "shifts": [
    {
      "id": 10,
      "startsAt": "2026-12-28T09:00:00Z",
      "endsAt": "2026-12-28T17:00:00Z"
    }
  ],
  "maxActive": 5,
  "categoryMappings": [
    {
      "categoryId": 3,
      "skillId": 1,
      "skillName": "Java",
      "skillActive": true
    }
  ]
}
```

#### `PUT /api/routing/agents/{agentId}/configuration`
Atomically applies any non-null subset of `{ skillIds, shifts, maxActive }` for the verified agent in a single transaction, then returns the full updated configuration snapshot.

---

## Quick `curl` Examples

```bash
TOKEN="<admin-jwt-from-backend-login>"

# 1. Create a skill
curl -s -X POST http://localhost:8082/api/routing/skills \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name":"Java","description":"Backend incidents","active":true}'

# 2. Map category 3 -> skill 1
curl -s -X PUT http://localhost:8082/api/routing/categories/3/skill \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"skillId":1}'

# 3. Assign skills, shifts, and capacity together
curl -s -X PUT http://localhost:8082/api/routing/agents/7/configuration \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "skillIds": [1],
    "shifts": [{"startsAt":"2026-12-28T09:00:00Z","endsAt":"2026-12-28T17:00:00Z"}],
    "maxActive": 5
  }'

# 4. Read full agent configuration
curl -s http://localhost:8082/api/routing/agents/7/configuration \
  -H "Authorization: Bearer $TOKEN"
```

---

## Team Integration Notes

### For Sahil (Ticket Routing / `AgentSelection` Engine)
`AgentSelection` already lives in `routing-service` (`routing_flow` database) and can query the persisted tables directly via Spring Data JPA repositories:
1. Resolve category's required skill from `CategorySkillRepository` (`category_skills.category_id -> skill_id`), and check `Skill.isActive()` if soft-deactivation is enforced.
2. Find matching agents via `AgentSkillRepository` (`agent_skills.skill_id`).
3. Check current UTC timestamp (`Instant.now()`) against `AgentShiftRepository.findByAgentIdOrderByStartsAtAsc(agentId)` (`starts_at <= now < ends_at`).
4. Check `AgentCapacityRepository.findById(agentId)` (`max_active > 0`) against the agent's active workload before writing `RoutingAttempt`.

### For Surendra (React Frontend Routing Setup UI)
1. Ensure Vite dev proxy (or API Gateway) forwards `/api/routing/*` requests to `http://localhost:8082` while forwarding `/api/*` auth/categories/agents requests to `http://localhost:8080`.
2. Send the same logged-in Admin JWT (`Authorization: Bearer <token>`) to `routing-service` (`jwt.secret` must match `backend/TicketResolutionEngine`'s signing secret).
3. All validation and domain errors return `{ "message": "...", "fieldErrors": { ... } }`, compatible with the frontend error normalization utilities.
