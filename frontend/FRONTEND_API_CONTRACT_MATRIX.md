# Frontend API Contract Matrix — IT Ticket Resolution Engine

**Verified Against Branch:** `feature/vinayak-ticket-entity-dto` (read-only inspection of Spring Boot controllers, services, DTOs, entities, enums, and security config)  
**Base Proxy:** Vite proxies `/api/*` -> `http://localhost:8080` (`frontend/vite.config.js`)  
**Auth Header:** `Authorization: Bearer <accessToken>` attached automatically by `src/app/axiosInstance.js` for all non-`/api/auth/` routes.

---

## Classification Legend
- **Confirmed:** Controller route, service method, request/response DTOs, and security rules exist in the active checked-out backend.
- **Partially available:** Supporting DTOs/entities exist, or related endpoint works only partially, leaving a functional gap.
- **Missing:** No controller endpoint exists in the active checked-out branch.
- **Requires backend-team confirmation:** Exists on an unmerged branch or has ambiguous contract requiring backend team confirmation before integration.

---

## 1. Authentication APIs (`AuthController.java`, `AuthService.java`, `SecurityConfig.java`)

| API / Capability | Status | Method & Path | Auth & Role | Request Payload | Response Payload |
| :--- | :--- | :--- | :--- | :--- | :--- |
| User Login | **Confirmed** | `POST /api/auth/login` | Public (`permitAll`) | `LoginRequestDto`: `{ email (NotBlank, Email), password (NotBlank, max 72) }` | `200 OK` `LoginResponseDto`: `{ message, accessToken, tokenType ("Bearer"), expiresIn (3600), userId, username, email, role }` |
| User Registration | **Confirmed** | `POST /api/auth/register` | Public (`permitAll`) | `RegisterRequestDto`: `{ username (3..40, ^[a-zA-Z0-9_]+$), email (Email, max 150), password (8..72, upper+lower+digit+special @$!%*?&) }` | `200 OK` `RegisterResponseDto`: `{ message, userId, username, email, role ("USER") }` |
| Get Current Profile (`/me`) / Token Refresh | **Missing** | N/A | N/A | N/A | N/A (Frontend restores session from `localStorage` keys `accessToken`, `user`, `expiresAt`). |

**Auth Error Responses:**
- Invalid credentials: `401 Unauthorized` (`ResponseStatusException`).
- Duplicate username or email: `409 Conflict` (`ResponseStatusException`).
- Validation error: `400 Bad Request`.
- Invalid/expired JWT on protected endpoints (`JwtAuthenticationFilter`): `401 Unauthorized` with JSON `{"message":"Invalid or expired JWT token"}` (or disabled user / missing user).

---

## 2. USER / Employee Ticket APIs (`TicketController.java`, `TicketService.java`)

| API / Capability | Status | Method & Path | Auth & Role | Request Payload | Response Payload |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Create Ticket | **Confirmed** | `POST /api/tickets` | JWT Required (`Role.USER` enforced in `TicketService`) | `CreateTicketRequest`: `{ title (NotBlank, max 150), description (NotBlank, max 5000), categoryId (NotNull, Positive Long), priority (LOW \| MEDIUM \| HIGH \| CRITICAL) }` | `201 Created` `TicketResponse` |
| Get My Tickets | **Confirmed** | `GET /api/tickets/my?page=0&size=10&sort=createdAt,desc` | JWT Required (`Role.USER` enforced in `TicketService`) | Query params: `page`, `size`, `sort` (`@PageableDefault(size=10, sort="createdAt", direction=DESC)`) | `200 OK` `Page<TicketResponse>` (`content`, `totalElements`, `totalPages`, `number`, `size`, `first`, `last`, `empty`) |
| Get Ticket By ID | **Confirmed** | `GET /api/tickets/{ticketId}` | JWT Required (`ADMIN`, creator `USER`, or assigned `AGENT`) | Path param: `ticketId` (Long) | `200 OK` `TicketResponse` |
| Update Ticket | **Confirmed** | `PUT /api/tickets/{ticketId}` | JWT Required (creator `USER`, `status == OPEN`, `assignedAgent == null`) | `UpdateTicketRequest`: `{ title (NotBlank, max 150), description (NotBlank, max 5000), categoryId (NotNull, Positive Long), priority }` | `200 OK` `TicketResponse` (`403` if not creator/USER; `409` if not OPEN/unassigned) |
| Delete Ticket | **Confirmed** | `DELETE /api/tickets/{ticketId}` | JWT Required (creator or `ADMIN`, `status == OPEN`, `assignedAgent == null`) | Path param: `ticketId` (Long) | `204 No Content` (`403` if not owner/admin; `409` if not OPEN/unassigned) |
| List Ticket Categories | **Missing / Requires backend-team confirmation** | None in active branch (`origin/feature/comments-global-exception-handling` reportedly has `GET /api/tickets/categories`, unmerged) | N/A | N/A | Needed for `CreateTicketRequest.categoryId` & category switching on `EditTicketPage`. |
| Search / Filter My Tickets (Server) | **Missing** | N/A (`GET /api/tickets/my` accepts only `Pageable`) | N/A | N/A | Client-side search/filter operates only on currently loaded page. |
| Employee Dashboard Stats | **Missing** | N/A (`StatsResponse` DTO exists, no endpoint) | N/A | N/A | UI shows `Page.totalElements` + current-page counts only. |

### Exact `TicketResponse` Structure (`TicketMapper.java` + `TicketResponse.java`)
```json
{
  "id": 1,
  "ticketCode": "IT-xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx",
  "title": "Laptop Wi-Fi issue",
  "description": "Unable to connect to office Wi-Fi",
  "categoryId": 1,
  "categoryName": "Network",
  "priority": "HIGH",
  "status": "OPEN",
  "createdById": 2,
  "createdByName": "employee1",
  "assignedAgentId": null,
  "assignedAgentName": null,
  "createdAt": "2026-12-13T10:15:30",
  "updatedAt": "2026-12-13T10:15:30"
}
```
> **Important:** Although `Ticket.java` entity has a `resolution` column, `TicketResponse.java` does **not** include `resolution` or status-change history.

---

## 3. AGENT APIs (`AgentController.java`, `AgentService.java`, `SecurityConfig.java`)

| API / Capability | Status | Method & Path | Auth & Role | Request Payload | Response Payload |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Get Assigned Tickets | **Confirmed** | `GET /api/agents/tickets` | JWT Required (`hasAnyRole("ADMIN", "AGENT")`) | None (Agent ID extracted from `@AuthenticationPrincipal CustomUserDetails`) | `200 OK` `List<AgentTicketResponse>` (JSON array, **not** `Page`) |
| Update Assigned Ticket Status | **Confirmed** | `PATCH /api/agents/tickets/{ticketId}/status` | JWT Required (`ADMIN` or `AGENT`; service verifies `ticket.assignedAgent.id == agentId`) | `StatusUpdateRequest`: `{ status (OPEN \| ASSIGNED \| IN_PROGRESS \| RESOLVED \| CLOSED) }` | `200 OK` `AgentTicketResponse` |
| Provide Ticket Resolution | **Confirmed** | `PUT /api/agents/tickets/{ticketId}/resolution` | JWT Required (`ADMIN` or `AGENT`; service verifies `ticket.assignedAgent.id == agentId` and `status == IN_PROGRESS`) | `ResolutionRequest`: `{ resolution (NotBlank, max 5000) }` | `200 OK` `AgentTicketResponse` (automatically transitions status to `RESOLVED`) |
| Get Rich Ticket Details (for assigned ticket) | **Confirmed** | `GET /api/tickets/{ticketId}` | JWT Required (assigned `AGENT` permitted by `TicketService.checkViewPermission`) | Path param: `ticketId` | `200 OK` `TicketResponse` (provides `categoryName`, `priority`, `createdByName`, which `AgentTicketResponse` omits) |

### Exact `AgentTicketResponse` Structure
```json
{
  "id": 1,
  "ticketCode": "IT-...",
  "title": "Laptop Wi-Fi issue",
  "description": "Unable to connect to office Wi-Fi",
  "status": "IN_PROGRESS",
  "resolution": null,
  "assignedAgentId": 5,
  "createdAt": "2026-12-13T10:15:30",
  "updatedAt": "2026-12-13T11:00:00"
}
```

### Validated Agent State Transitions (`AgentService.java`)
1. `ASSIGNED` -> `IN_PROGRESS` (via `PATCH /api/agents/tickets/{ticketId}/status`)
2. `IN_PROGRESS` -> `RESOLVED` (via `PUT /api/agents/tickets/{ticketId}/resolution`, which sets `resolution` and `status = RESOLVED`; or `PATCH .../status` to `RESOLVED` only if non-blank `resolution` already exists)
3. `RESOLVED` -> `CLOSED` (via `PATCH /api/agents/tickets/{ticketId}/status`)
4. Any other transition throws `400 Bad Request`. Calling `provideResolution` when not `IN_PROGRESS` throws `400 Bad Request`. Unassigned or another agent's ticket throws `404 Not Found`.

---

## 4. ADMIN APIs (`AdminController.java`, `AdminService.java`, `TicketController.java`)

| API / Capability | Status | Method & Path | Auth & Role | Request Payload | Response Payload |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Get All Tickets | **Confirmed** | `GET /api/tickets?page=0&size=10&sort=createdAt,desc` | JWT Required (`Role.ADMIN` enforced in `TicketService`) | Query params: `page`, `size`, `sort` | `200 OK` `Page<TicketResponse>` |
| Get Ticket By ID | **Confirmed** | `GET /api/tickets/{ticketId}` | JWT Required (`Role.ADMIN` permitted) | Path param: `ticketId` | `200 OK` `TicketResponse` |
| Assign Ticket to Agent | **Confirmed** | `PUT /api/admin/tickets/assign` | JWT Required (`hasRole("ADMIN")` in `SecurityConfig`) | `AssignmentRequest`: `{ ticketId (NotNull Long), assigneeId (NotNull Long) }` | `200 OK` `AgentTicketResponse` (sets `assignedAgent` and `status = ASSIGNED`; `404` if ticket/agent missing; `400` if agent disabled) |
| Delete Any OPEN Unassigned Ticket | **Confirmed** | `DELETE /api/tickets/{ticketId}` | JWT Required (`Role.ADMIN` permitted when `OPEN` and unassigned) | Path param: `ticketId` | `204 No Content` |
| Agent Directory / List Agents | **Missing** | N/A | N/A | N/A | UI must use validated numeric `assigneeId` input; do not fabricate agent dropdown |
| Admin Dashboard Statistics | **Missing / Partially available** | N/A (`StatsResponse` DTO exists: `{ totalTickets, openTickets, inProgressTickets, resolvedTickets, closedTickets }`, no endpoint) | N/A | N/A | UI displays only `Page.totalElements` and clearly labelled loaded-page counts |
| Category Management (List/Create/Update/Delete) | **Missing / Partially available** | N/A (`CategoryRequest` & `CategoryResponse` DTOs exist, no controller routes) | N/A | N/A | Requires backend-team confirmation |
| User Management (List/Enable/Disable) | **Missing** | N/A | N/A | N/A | Out of scope until backend exposes endpoints |

---

## 5. Comments, Suggestions & Global Exception Handling

| Area | Status | Notes |
| :--- | :--- | :--- |
| Comments API | **Missing / Requires backend-team confirmation** | No comments controller/DTO/entity on checked-out branch (`feature/vinayak-ticket-entity-dto`). Note `origin/feature/comments-global-exception-handling` exists remotely and has not been merged. |
| AI Suggestions API | **Missing / Requires backend-team confirmation** | Spring AI dependency (`spring-ai-starter-model-openai` / Groq config) is in `pom.xml`/`application.properties`, but no controller/service routes exist in the active branch. |
| Global Exception Handler | **Missing** | `exception/` package contains only `.gitkeep`. Backend currently relies on Spring Boot's default error handling for `ResponseStatusException` and `MethodArgumentNotValidException` (`status`, `error`, optional `message`/`errors`). Frontend error parser must handle both structured Spring validation errors and default `/error` payloads gracefully. |

---

## 6. Summary of Backend Dependencies to Coordinate with Team

1. **Category List Endpoint (`GET`):** Required for `USER` Create Ticket and full Edit Ticket category switching.
2. **Agent Directory Endpoint (`GET`):** Required for `ADMIN` agent dropdown selection (currently using numeric `assigneeId` input).
3. **Dashboard Statistics Endpoint (`GET`):** `StatsResponse` exists; endpoint needed if system-wide counts by status are desired.
4. **Comments & Suggestions Controllers:** Needed before replacing UI dependency shells with live data.
5. **Global Exception Handler (`@RestControllerAdvice`):** Helpful for standardized JSON error responses across `400`/`403`/`404`/`409`.
