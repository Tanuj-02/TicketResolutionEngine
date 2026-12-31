# Routing Diagnostics API

## 1. Overview

The Routing Diagnostics API allows administrators to inspect routing attempts made for a particular ticket.

It provides information about routing outcomes, selected agents, event IDs, and decision timestamps.

## 2. Endpoint

**HTTP Method:** `GET`

**URL:**
```http
/api/routing/admin/tickets/{ticketId}/attempts
```

**Example:**
```http
GET /api/routing/admin/tickets/100/attempts
```

## 3. Authentication and Authorization

This endpoint requires JWT authentication.

- The client must provide a valid JWT access token.
- Only users with the `ADMIN` role can access this endpoint.
- Agents and regular users are forbidden from accessing it.

**Request header:**
```http
Authorization: Bearer <access_token>
```

## 4. Query Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| page | Integer | 0 | Zero-based page number |
| size | Integer | 10 | Number of records per page |

**Example:**
```http
GET /api/routing/admin/tickets/100/attempts?page=0&size=5
```

Results are sorted by `decidedAt` in descending order, so the newest routing attempts appear first.

## 5. Response Fields

| Field | Type | Description |
|---|---|---|
| eventId | String | Unique routing event identifier |
| ticketId | Long | Ticket associated with the routing attempt |
| outcome | Enum | Routing outcome |
| selectedAgentId | Long | ID of the selected agent, if applicable |
| decidedAt | Instant | Timestamp when the routing decision was made |

The response is a Spring Data paginated response containing `content`, `totalElements`, `totalPages`, `size`, and pagination metadata.

## 6. Example Successful Response

**HTTP Status:** `200 OK`

```json
{
  "content": [
    {
      "eventId": "event-100",
      "ticketId": 100,
      "outcome": "SELECTED",
      "selectedAgentId": 5,
      "decidedAt": "2026-12-31T10:00:00Z"
    }
  ],
  "totalElements": 1,
  "totalPages": 1,
  "size": 10,
  "number": 0
}
```

## 7. Empty Results

If no routing attempts exist for the requested ticket, the API returns `200 OK` with an empty content array.

```json
{
  "content": [],
  "totalElements": 0,
  "totalPages": 0,
  "size": 10,
  "number": 0
}
```

## 8. Error Responses

| HTTP Status | Meaning |
|---|---|
| 401 Unauthorized | Missing or invalid JWT token |
| 403 Forbidden | Authenticated user does not have the ADMIN role |

## 9. cURL Example

```bash
curl -X GET "http://localhost:8082/api/routing/admin/tickets/100/attempts?page=0&size=10" \
  -H "Authorization: Bearer <access_token>"
```

Replace the port with the configured routing-service port if different.

## 10. Implementation Components

The endpoint is implemented using the following components:

- `RoutingDiagnosticsController` – Exposes the REST endpoint.
- `RoutingDiagnosticsService` – Retrieves and maps routing attempt data.
- `RoutingAttemptRepository` – Queries routing attempts by ticket ID.
- `RoutingAttemptResponse` – Defines the response DTO.
- `SecurityConfig` – Enforces ADMIN-only access.

## 11. Test Coverage

The endpoint has been tested for:

1. Successful retrieval by an administrator.
2. Empty results when no attempts exist.
3. Forbidden access by a non-admin user.
4. Unauthorized access without authentication.

All four controller tests passed successfully.