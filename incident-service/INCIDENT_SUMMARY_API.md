# Incident Summary API

This document describes the dashboard summary endpoint exposed by Incident Service.

## Endpoint

```http
GET /api/incidents/summary
```

The endpoint returns a paginated collection of compact incident summaries. It is intended for dashboard lists. It does not replace the existing `GET /api/incidents` list endpoint or `GET /api/incidents/{id}` detail endpoint.

## Authentication and authorization

Send the verified access token in the Authorization header:

```http
Authorization: Bearer <access-token>
```

Access rules:

- **ADMIN:** can view all incidents that match the supplied filters.
- **AGENT:** can view only incidents assigned to the authenticated agent. The viewer ID must come from the verified `CurrentUser` context, not from a client-supplied parameter.
- **USER:** is not allowed to access this summary endpoint and receives `403 Forbidden` from the service-level role check.
- Missing or invalid authentication receives `401 Unauthorized` from Spring Security.

## Query parameters

| Parameter | Required | Description |
|---|---|---|
| `status` | No | Filter by `OPEN`, `ACKNOWLEDGED`, `INVESTIGATING`, `RESOLVED`, or `CLOSED`. |
| `severity` | No | Filter by `P1`, `P2`, `P3`, or `P4`. |
| `applicationServiceId` | No | Filter by the affected application service ID. |
| `assignedResponderId` | No | Filter by the assigned responder's numeric user ID. |
| `page` | No | Zero-based page number. Default: `0`. |
| `size` | No | Page size. Default: `20`; maximum: `100`. |

Supplied filters are combined. For an agent, the authenticated agent visibility condition is also combined with the optional filters in the repository query before pagination.

The expected ordering is newest first: `createdAt DESC`, then `id DESC` as a stable tie-breaker.

## Example: Admin request

```http
GET /api/incidents/summary?page=0&size=20
Authorization: Bearer <admin-token>
```

## Example: Agent request

```http
GET /api/incidents/summary?page=0&size=20
Authorization: Bearer <agent-token>
```

The backend derives the agent ID from the verified authentication context. The client must not supply a viewer ID.

## Example: Combined filters

```http
GET /api/incidents/summary?status=INVESTIGATING&severity=P1&applicationServiceId=7&assignedResponderId=42&page=0&size=10
Authorization: Bearer <admin-token>
```

Replace example IDs with application service and responder IDs that exist in the test database.

## Response fields

Each item in `content` contains only these dashboard fields:

| Field | Description |
|---|---|
| `id` | Incident database ID |
| `code` | Unique incident code |
| `title` | Incident title |
| `service` | Related application service name |
| `severity` | Incident severity |
| `status` | Current incident status |
| `assignee` | Assigned responder's numeric user ID, or `null` when unassigned |
| `createdAt` | Incident creation timestamp |

`assignee` is a numeric user ID; it is not an agent username.

## Example successful response

```json
{
  "content": [
    {
      "id": 10,
      "code": "INC-101",
      "title": "Payment API timeout",
      "service": "Payments API",
      "severity": "P1",
      "status": "INVESTIGATING",
      "assignee": 42,
      "createdAt": "2026-12-23T09:30:00Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1
}
```

## Example empty response

```json
{
  "content": [],
  "page": 0,
  "size": 20,
  "totalElements": 0
}
```

An empty result is a successful response and should return `200 OK`.

## Expected error responses

| HTTP status | Meaning |
|---|---|
| `400 Bad Request` | Invalid enum value or invalid page, size, or positive-ID parameter (where method validation is active). |
| `401 Unauthorized` | Missing, invalid, or expired access token. |
| `403 Forbidden` | Authenticated user is not permitted to access the summary (for example, a USER role). |

## Verification checklist

Record the observed result after running the service against the local test database. Do not mark a case complete until it has actually been tested.

- [ ] Admin receives all summaries matching the filters.
- [ ] Agent receives only summaries assigned to the authenticated agent.
- [ ] USER receives `403 Forbidden`.
- [ ] Missing or invalid token receives `401 Unauthorized`.
- [ ] No matching incidents returns `200 OK` with empty `content`.
- [ ] Status, severity, service, and assignee filters work together.
- [ ] Pagination metadata reflects the filtered result count.
- [ ] Results are ordered newest first with a stable ID tie-breaker.
- [ ] Existing `GET /api/incidents` list response is unchanged.
- [ ] Existing `GET /api/incidents/{id}` detail response is unchanged.

## Example local request

```bash
curl -G "http://localhost:8081/api/incidents/summary" \
  -H "Authorization: Bearer <admin-token>" \
  --data-urlencode "status=INVESTIGATING" \
  --data-urlencode "severity=P1" \
  --data-urlencode "applicationServiceId=7" \
  --data-urlencode "assignedResponderId=42" \
  --data-urlencode "page=0" \
  --data-urlencode "size=10"
```
