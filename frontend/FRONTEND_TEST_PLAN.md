# Frontend Test Plan — IT Ticket Resolution Engine

**Current Script Status (`frontend/package.json`):**
- Available: `dev`, `build`, `lint`, `preview`
- Automated test runner: **Not yet configured** (scheduled for Phase 6)

---

## 1. Proposed Automated Test Stack (Phase 6)

Must remain 100% compatible with **React 19.3.1**, **Vite 8.4.0**, **Redux Toolkit 2.16.0**, **React Router 7.18.7**, and **Tailwind CSS 4.3.5** without downgrading or upgrading core app libraries:

| Tool | Purpose |
| :--- | :--- |
| `vitest` | Fast Vite-native unit & component test runner (`npm run test:run`) |
| `@testing-library/react` + `@testing-library/jest-dom` + `@testing-library/user-event` | Accessible DOM rendering, interaction, and assertion helpers |
| `jsdom` | Browser DOM environment for Vitest |
| `msw` (Mock Service Worker) | Isolated HTTP contract mocking in tests (strictly excluded from production bundles) |
| `@playwright/test` | End-to-end browser tests (`npm run test:e2e`) across desktop and mobile viewports |

---

## 2. Automated Unit, Component & Redux Test Matrix

### 2.1 Redux Toolkit Tests
1. Initial state shapes for `auth`, `tickets`, `agent`, and `admin` slices.
2. Async thunk `pending` -> sets loading flags and clears prior error.
3. Async thunk `fulfilled` -> stores normalized `Page<TicketResponse>` (for `USER` & `ADMIN`) or `List<AgentTicketResponse>` (for `AGENT`).
4. Async thunk `rejected` -> stores formatted `{ statusCode, message, fieldErrors }`.
5. Payload verification -> `createTicket` / `updateTicket` send only `{ title, description, categoryId, priority }`.
6. Strict state isolation -> `myTickets` (`USER`), `adminTickets` (`ADMIN`), and `assignedTickets` (`AGENT`) never overwrite each other.

### 2.2 Authentication Module Tests
1. Login form client validation (required email/password).
2. Successful login -> stores `accessToken`/`user`/`expiresAt` and redirects by role (`USER` -> `/user/dashboard`, `AGENT` -> `/agent/dashboard`, `ADMIN` -> `/admin/dashboard`).
3. Invalid credentials (`401`) -> displays error message without crashing or looping.
4. Registration client validation (username regex, email, strong password regex, confirm password match).
5. Duplicate account response (`409 Conflict`) -> displays server message.
6. Logout -> clears `localStorage` and Redux auth state, navigates to `/login`.
7. Session restoration -> valid non-expired `localStorage` restores `isAuthenticated: true`.
8. Expired session -> `expiresAt <= Date.now()` clears storage and stays unauthenticated.
9. `ProtectedRoute` -> unauthenticated user redirects to `/login`.
10. Unauthorized role -> e.g., `USER` accessing `/admin/dashboard` or `/agent/dashboard` redirects to `/unauthorized`.
11. Unknown route -> renders clean 404 / fallback handling without exposing protected views.

### 2.3 USER / Employee Module Tests
1. My Tickets list renders `GET /api/tickets/my` data (`ticketCode`, `title`, `categoryName`, `priority`, `status`, dates).
2. Server-side pagination (`page`, `size`, `sort`) dispatches updated queries and updates page controls.
3. Loading skeleton and empty state (`totalElements === 0` vs filter mismatch) render properly.
4. Ticket details view renders full `TicketResponse` and 5-stage workflow progress.
5. Create form validation enforces required fields and max lengths (`150` title, `5000` description).
6. Missing Category API state disables creation and explains the backend dependency without fake categories.
7. Successful creation (when valid category options are supplied in isolated test) navigates to details.
8. Edit eligibility: `OPEN` + unassigned + owner allows edit; `ASSIGNED`/`IN_PROGRESS`/`RESOLVED`/`CLOSED` or assigned ticket blocks edit.
9. Delete confirmation modal shows `ticketCode` + `title`, waits for `204 No Content` before updating list.
10. API error handling for `400`, `401`, `403`, `404`, `409`, `500`, and network error.
11. Backend permission rejection on direct edit/delete request surfaces `403`/`409` feedback gracefully.

### 2.4 AGENT Module Tests
1. Assigned tickets list renders `List<AgentTicketResponse>` from `GET /api/agents/tickets`.
2. Empty assigned queue renders clear empty state.
3. Ticket detail view fetches and displays ticket info (and enriches with `GET /api/tickets/{ticketId}` when authorized).
4. `ASSIGNED` -> `IN_PROGRESS` action dispatches `PATCH /api/agents/tickets/{ticketId}/status` with `{ status: "IN_PROGRESS" }`.
5. Resolution submission dispatches `PUT /api/agents/tickets/{ticketId}/resolution` with `{ resolution }`.
6. Automatic transition to `RESOLVED` reflected in UI after resolution response.
7. `RESOLVED` -> `CLOSED` action dispatches `PATCH /api/agents/tickets/{ticketId}/status` with `{ status: "CLOSED" }`.
8. Invalid status transitions are blocked in UI and backend `400` errors display cleanly.
9. Empty / whitespace resolution blocked by client validation (`@NotBlank`, max 5000).
10. Unauthorized / non-assigned ticket response (`403` / `404`) displays error state.

### 2.5 ADMIN Module Tests
1. All-tickets list renders `Page<TicketResponse>` from `GET /api/tickets`.
2. Server-side pagination (`page`, `size`, `sort`) works properly.
3. Ticket detail view displays all metadata and current assignment.
4. Assignment form validates positive numeric `ticketId` and `assigneeId`.
5. Invalid / non-numeric IDs show inline validation errors without API calls.
6. Valid assignment sends exact `{ ticketId, assigneeId }` payload to `PUT /api/admin/tickets/assign`.
7. Assignment success updates UI and shows confirmation banner.
8. Backend error responses (`400` disabled agent, `404` ticket/agent not found, `403` forbidden) render clearly.

### 2.6 Shared UI, Layout & Accessibility Tests
1. Desktop sidebar collapse/expand via `AppUIContext`.
2. Mobile navigation drawer opens/closes and closes on Escape / backdrop click.
3. Modal & ConfirmDialog focus management and Escape key handling.
4. Responsive table/card behavior without horizontal page overflow.
5. Error display (`ErrorState`) with HTTP status and Retry trigger.
6. Loading display (`LoadingSkeleton` / `LoadingState` with `role="status"`).
7. Keyboard navigation across interactive controls and visible focus rings.
8. Accessible `<label htmlFor=...>` bindings on all form inputs.

---

## 3. Real Backend Integration Test Plan (Phase 7)

Run against the locally running Spring Boot backend (`http://localhost:8080`) with a dedicated test database and seeded test accounts (`USER`, `AGENT`, `ADMIN`):

1. **USER E2E Flow:** Login -> `/user/dashboard` -> My Tickets -> Ticket Details -> Edit `OPEN` unassigned ticket -> Delete eligible ticket -> verify `/admin/*` & `/agent/*` blocked -> verify category gap UI -> test creation only if backend category endpoint is added.
2. **AGENT E2E Flow:** Login -> `/agent/dashboard` -> Assigned Tickets -> open `ASSIGNED` ticket -> `ASSIGNED -> IN_PROGRESS` -> submit resolution -> verify `RESOLVED` -> `RESOLVED -> CLOSED` -> verify invalid transition rejection.
3. **ADMIN E2E Flow:** Login -> `/admin/dashboard` -> All Tickets -> Ticket Details -> Assign ticket to valid `AGENT` ID -> test invalid `AGENT` ID (`404`) -> verify `USER`/`AGENT` cannot access `/admin/*`.
4. **Cross-Cutting Error Cases:** Missing JWT, expired JWT (`401`), `400` validation error, `403` forbidden, `404` not found, `409` conflict, backend offline / network failure, empty list responses.

---

## 4. Phase Exit Quality Gates

Every phase from Phase 1 to Phase 8 must pass before advancing:
- `npm run lint` — 0 errors
- `npm run build` — clean Vite production bundle
- `npm run test:run` — all unit/component/Redux tests passing (from Phase 6 onward)
- `git diff --name-only` — confirms zero changes in `backend/` and no unintended edits to teammate-owned files.
