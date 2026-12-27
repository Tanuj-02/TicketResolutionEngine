# Admin SLA Escalations API Reference (`sla-service`)

Base URL (local default): `http://localhost:8083` (proxied at `/api/sla` in Vite dev server)

---

## Authentication & Authorization

- Endpoint requires an HS256 Bearer JWT issued by `backend/TicketResolutionEngine` (`iss: "ticket-resolution-engine"`):
  ```text
  Authorization: Bearer <jwt>
  ```
- Required role: `ADMIN` (`ROLE_ADMIN` mapped from the JWT `role` claim).
- Unauthenticated or invalid JWT -> `401 Unauthorized`
- Authenticated `USER` or `AGENT` -> `403 Forbidden`

---

## Endpoint

### `GET /api/sla/escalations`

Returns paginated SLA escalation items sorted at the database level so **unresolved active breaches appear first**, ordered by **oldest SLA deadline ascending (`due_at ASC`)** with a deterministic secondary sort on **`ticket_id ASC`**.

#### Query Parameters

| Parameter | Type | Default | Description |
| :--- | :--- | :--- | :--- |
| `page` | integer (`>= 0`) | `0` | Zero-based page index. |
| `size` | integer (`1..100`) | `10` | Page size. |
| `priority` | string (optional) | *(none)* | Filter by priority: `LOW`, `MEDIUM`, `HIGH`, `CRITICAL` (case-insensitive). |
| `status` | string (optional) | *(none)* | Filter by escalation status: `ACTIVE` (unresolved & overdue) or `RESOLVED_LATE` (`resolvedAt > dueAt`). When omitted, both `ACTIVE` and `RESOLVED_LATE` escalations are returned with `ACTIVE` first. |

#### Classification Semantics (reusing `sla-service` `V1` rules)
- **Active breach (`ACTIVE`)**: `due_at < now AND resolved_at IS NULL`. `overdueDurationMinutes` = whole minutes elapsed between `due_at` and current UTC clock.
- **Resolved late (`RESOLVED_LATE`)**: `resolved_at IS NOT NULL AND resolved_at > due_at`. `overdueDurationMinutes` = whole minutes elapsed between `due_at` and `resolved_at`.
- **Resolved on time (`resolved_at <= due_at`)** & **not yet due (`due_at >= now AND resolved_at IS NULL`)**: Excluded from all escalation queries.

---

## Request & Response Examples

### Request: All Escalations (Page 0, Size 10)
```http
GET /api/sla/escalations?page=0&size=10
Authorization: Bearer <admin-jwt>
```

### Request: Active High-Priority Breaches
```http
GET /api/sla/escalations?page=0&size=10&priority=HIGH&status=ACTIVE
Authorization: Bearer <admin-jwt>
```

### Request: Resolved-Late History
```http
GET /api/sla/escalations?page=0&size=10&status=RESOLVED_LATE
Authorization: Bearer <admin-jwt>
```

### Success Response (`200 OK`)
```json
{
  "content": [
    {
      "ticketId": 1042,
      "ticketReference": "TKT-1042",
      "priority": "CRITICAL",
      "status": "ACTIVE",
      "slaDeadline": "2026-12-27T08:00:00Z",
      "resolvedAt": null,
      "overdueDurationMinutes": 260
    },
    {
      "ticketId": 1025,
      "ticketReference": "TKT-1025",
      "priority": "MEDIUM",
      "status": "RESOLVED_LATE",
      "slaDeadline": "2026-12-27T07:00:00Z",
      "resolvedAt": "2026-12-27T07:45:00Z",
      "overdueDurationMinutes": 45
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 2,
  "totalPages": 1,
  "summary": {
    "activeBreaches": 1,
    "resolvedLateTickets": 1
  }
}
```

### Error Responses
- **`400 Bad Request`** (unsupported `priority`, unsupported `status`, negative `page`, out-of-range `size`, or non-numeric query parameter):
  ```json
  {
    "message": "Unsupported priority filter 'UNKNOWN'. Expected one of: LOW, MEDIUM, HIGH, CRITICAL."
  }
  ```
- **`401 Unauthorized`**:
  ```json
  {
    "message": "Authentication is required or the JWT is invalid."
  }
  ```
- **`403 Forbidden`**:
  ```json
  {
    "message": "You do not have permission to perform this action."
  }
  ```

---

## `curl` Examples

```bash
ADMIN_TOKEN="<admin-jwt-from-backend-login>"

# 1. Fetch active SLA breaches (oldest breach first)
curl -s "http://localhost:8083/api/sla/escalations?page=0&size=10&status=ACTIVE" \
  -H "Authorization: Bearer $ADMIN_TOKEN"

# 2. Fetch HIGH priority active breaches
curl -s "http://localhost:8083/api/sla/escalations?page=0&size=10&priority=HIGH&status=ACTIVE" \
  -H "Authorization: Bearer $ADMIN_TOKEN"

# 3. Fetch resolved-late history
curl -s "http://localhost:8083/api/sla/escalations?page=0&size=10&status=RESOLVED_LATE" \
  -H "Authorization: Bearer $ADMIN_TOKEN"

# 4. Verify non-admin rejection (returns 403 Forbidden)
curl -i "http://localhost:8083/api/sla/escalations" \
  -H "Authorization: Bearer <agent-or-user-jwt>"

# 5. Verify unauthenticated rejection (returns 401 Unauthorized)
curl -i "http://localhost:8083/api/sla/escalations"
```

---

## Security & Integration Test Coverage

Verified in `SlaEscalationSecurityTest` (`@WebMvcTest` with real HS256 JWT signatures) and `SlaEscalationIntegrationTest` (`@SpringBootTest` + Flyway `V1__sla_foundation.sql` + H2 `MODE=MySQL`):
- Unauthenticated or malformed Bearer token -> `401 Unauthorized`
- `USER` JWT -> `403 Forbidden`
- `AGENT` JWT -> `403 Forbidden`
- `ADMIN` JWT -> `200 OK` with verified sorting, priority/status filtering, boundary exclusion (`resolvedAt <= dueAt`), DB summary counts, and DB pagination metadata.
