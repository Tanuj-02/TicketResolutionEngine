# Frontend Implementation Plan — IT Ticket Resolution Engine

**Audit Date:** 2026-12-13  
**Checked-Out Branch:** `feature/vinayak-ticket-entity-dto`  
**Scope:** Complete Frontend (`USER`, `AGENT`, `ADMIN`, Shared UI, Auth, Comments/Suggestions UI shells, Automated & Integration Testing)  
**Backend Policy:** Strictly read-only (zero modifications to `backend/`)

---

## 1. Repository & Working Tree Audit

### 1.1 Git State Observed
- **Current branch:** `feature/vinayak-ticket-entity-dto` (ahead of `origin/feature/vinayak-ticket-entity-dto` by 12 commits; latest commit `c6a38b3 Merge pull request #12 from Tanuj-02/feature/frontend-authorization`).
- **Other remote branches present (not checked out or merged):** `origin/develop`, `origin/master`, `origin/feature/admin-module`, `origin/feature/agent-ticket-operations`, `origin/feature/auth-dto-entity`, `origin/feature/comments-global-exception-handling`, `origin/feature/folder-structure`, `origin/feature/frontend-authorization`.
- **Tracked modified files:** None in `git diff`.
- **Untracked files currently in working tree (must be preserved):**
  - `frontend/TICKET_FRONTEND_GUIDE.md`
  - `frontend/src/components/common/` (`EmptyState.jsx`, `ErrorState.jsx`, `LoadingState.jsx`, `PriorityBadge.jsx`, `StatusBadge.jsx`, `UnauthorizedPage.jsx`)
  - `frontend/src/features/ticket/components/` (`DeleteConfirmation.jsx`, `TicketFilters.jsx`, `TicketForm.jsx`, `TicketLayout.jsx`, `TicketSummary.jsx`, `TicketTable.jsx`)
  - `frontend/src/features/ticket/pages/` (`CreateTicketPage.jsx`, `EditTicketPage.jsx`, `MyTicketsPage.jsx`, `TicketDetailsPage.jsx`, `TicketHistoryPage.jsx`)
  - `frontend/src/features/ticket/services/ticketApi.js`
  - `frontend/src/features/ticket/utils/ticketHelpers.js`

### 1.2 Existing Frontend Stack & Configuration
- **Dependencies (`frontend/package.json`):**
  - `react`: `^19.3.1`
  - `react-dom`: `^19.3.1`
  - `react-router`: `^7.18.7` (note: imports come from `"react-router"`, not `"react-router-dom"`)
  - `@reduxjs/toolkit`: `^2.16.0`
  - `react-redux`: `^9.3.1`
  - `axios`: `^1.22.0`
- **DevDependencies:**
  - `vite`: `^8.4.0`, `@vitejs/plugin-react`: `^6.3.0`
  - `tailwindcss`: `^4.3.5`, `@tailwindcss/vite`: `^4.3.5`
  - `eslint`: `^10.15.0`, `@eslint/js`: `^10.0.1`, `eslint-plugin-react-hooks`: `^7.1.1`, `eslint-plugin-react-refresh`: `^0.5.8`, `globals`: `^17.14.0`
- **Scripts:** `dev`, `build`, `lint`, `preview`. No test runner is configured yet.
- **Vite Config (`frontend/vite.config.js`):** Enables `@vitejs/plugin-react` and `@tailwindcss/vite`, and proxies `/api` to `http://localhost:8080`.
- **CSS (`frontend/src/index.css` & `App.css`):** `index.css` uses `@import "tailwindcss";` (Tailwind v4). `App.css` contains default Vite template CSS (currently unimported).
- **ESLint (`frontend/eslint.config.js`):** Flat ESLint config for `**/*.{js,jsx}` with `reactHooks` and `reactRefresh`.

### 1.3 Existing Application Code
- **`frontend/src/main.jsx`:** Wraps `<App />` in `<StrictMode>` and `<Provider store={store}>`.
- **`frontend/src/app/store.js`:** Configures Redux store with `{ auth: authReducer }`.
- **`frontend/src/app/axiosInstance.js`:** Creates single `axiosInstance` (`baseURL: ""`, `Content-Type: application/json`).
  - Request interceptor: skips `/api/auth/` URLs, attaches `Authorization: Bearer <accessToken>` from `localStorage`.
  - Response interceptor: on HTTP `401` (for non-`/api/auth/` URLs), removes `accessToken`, `user`, `expiresAt` from `localStorage` and sets `window.location.href = "/login"`.
- **`frontend/src/features/auth/`:**
  - `authService.js`: `login`, `register`, `logout`, `getAuthData` (`accessToken`, `user`, `expiresAt` in `localStorage`).
  - `authSlice.js`: `loginUser`, `registerUser` thunks; `logout`, `clearAuthError` reducers; restores initial auth state from `localStorage`.
  - `Login.jsx`: Controlled form (`email`, `password`), dispatches `loginUser`, navigates to `/dashboard`.
  - `Register.jsx`: Controlled form (`username`, `email`, `password`, `confirmPassword`) matching backend `RegisterRequestDto` regex/length constraints, navigates to `/login`.
  - `LogoutButton.jsx`: Clears `localStorage` + Redux auth state and navigates to `/login`.
  - `Protected.jsx`: `ProtectedRoute({ allowedRoles })` checks `isAuthenticated` -> `/login`, and `allowedRoles.includes(user?.role)` -> `/unauthorized` (note: `/unauthorized` route is not yet registered in `App.jsx`).
- **`frontend/src/App.jsx`:** Registers `/`, `/login`, `/register`, `/dashboard` (protected, placeholder view), and `*` -> `/login`.
- **Empty feature placeholders (`.gitkeep` only):** `features/admin/`, `features/agent/`, `features/comments/`, `features/suggestions/`.

---

## 2. Proposed Architecture (Phases 1–8)

### 2.1 State Management Split (Redux Toolkit + Context API)
- **Redux Toolkit (`src/app/store.js`):**
  - `auth`: Existing `authReducer` (preserved).
  - `tickets`: `ticketReducer` managing `myTickets` (Spring `Page` for `USER`), `adminTickets` (Spring `Page` for `ADMIN`), `selectedTicket` (`TicketResponse`), mutation states (`createStatus`, `updateStatus`, `deleteStatus`), and isolated error states.
  - `agent`: `agentReducer` managing `assignedTickets` (List for `AGENT`), selected agent ticket, status update state, and resolution submission state.
  - `admin`: `adminReducer` managing ticket assignment (`PUT /api/admin/tickets/assign`) status, last assignment result, and error state.
  - *Strict isolation:* `USER` `/api/tickets/my`, `ADMIN` `/api/tickets`, and `AGENT` `/api/agents/tickets` are stored in separate state slices/fields and never mixed.
- **Context API (`src/context/AppUIContext.jsx`):**
  - Strictly limited to UI state: `sidebarCollapsed`, `mobileDrawerOpen`, `toggleSidebar`, `openMobileDrawer`, `closeMobileDrawer`, and optional UI toast/density preferences.
  - Never duplicates `auth`, `user`, `role`, or ticket data.

### 2.2 Folder Structure Proposal
We will extend the existing structure without breaking `features/auth/` or discarding existing uncommitted `features/ticket/` work:

```text
frontend/src/
├── app/
│   ├── axiosInstance.js       (preserved)
│   ├── store.js               (extended with tickets, agent, admin slices)
│   └── hooks.js               (typed/helper wrappers for useDispatch/useSelector if helpful)
├── context/
│   └── AppUIContext.jsx       (UI-only state: sidebar, mobile drawer)
├── components/
│   ├── common/                (StatusBadge, PriorityBadge, LoadingSkeleton, EmptyState, ErrorState, UnauthorizedPage, NotFoundPage, RoleGuard)
│   ├── ui/                    (Button, Input, Select, Textarea, Card, Modal, ConfirmDialog, DataTable, Pagination, SearchBar, FilterBar)
│   └── layout/                (AppLayout, Sidebar, TopNavbar, PageHeader, Breadcrumbs)
├── features/
│   ├── auth/                  (preserved core files + role-redirect enhancements & password toggle)
│   ├── ticket/                (USER / Employee module: ticketService, ticketSlice, components, pages)
│   ├── agent/                 (AGENT module: agentService, agentSlice, components, pages)
│   ├── admin/                 (ADMIN module: adminService, adminSlice, components, pages)
│   ├── comments/              (Honest UI shell + dependency status banner)
│   └── suggestions/           (Honest UI shell + dependency status banner)
├── utils/
│   ├── apiError.js            (shared Spring HTTP error parser for 400/401/403/404/409/500/network)
│   ├── dateUtils.js           (shared date formatting)
│   └── ticketConstants.js     (Priority, TicketStatus, Role constants & transitions)
├── test/                      (Phase 6: Vitest setup, MSW handlers, test fixtures isolated from production)
└── App.jsx                    (central role-based route registry)
```

> **Note on `features/ticket/` vs `features/tickets/`:** Because `frontend/src/features/ticket/` already exists in git (`.gitkeep` + uncommitted files), keeping the folder name `features/ticket/` avoids unnecessary folder churn and preserves existing work cleanly.

---

## 3. Feature-by-Feature Implementation Matrix

### 3.1 Authentication & Shared Foundation (Phase 1)
- **Existing:** `Login.jsx`, `Register.jsx`, `LogoutButton.jsx`, `Protected.jsx`, `authService.js`, `authSlice.js`, `axiosInstance.js`.
- **Required:**
  - Role-aware post-login & `/dashboard` redirect (`USER` -> `/user/dashboard`, `AGENT` -> `/agent/dashboard`, `ADMIN` -> `/admin/dashboard`).
  - Password visibility toggle and inline validation polish on `Login.jsx` / `Register.jsx` while preserving `authService.js`, `authSlice.js`, `axiosInstance.js`, `Protected.jsx`, and `LogoutButton.jsx`.
  - Register `/unauthorized` (`UnauthorizedPage`) and unknown route (`NotFoundPage` / `*`) in `App.jsx`.
  - Verify `401` handling avoids redirect loops if already on `/login` or `/register`.
- **Backend Endpoints:** `POST /api/auth/login`, `POST /api/auth/register` (Confirmed).
- **Role Permissions:** Public endpoints; registration creates `Role.USER`.
- **Missing Dependencies:** None for login/register. (No refresh token or `/api/auth/me` endpoint exists; session restoration relies on `localStorage` + `expiresAt`).
- **Files Likely Created/Modified:** `src/context/AppUIContext.jsx`, `src/utils/*`, `src/components/ui/*`, `src/components/layout/*`, `src/components/common/*`, `src/app/store.js`, `src/main.jsx`, `src/App.jsx`, minimal UX enhancements in `Login.jsx`/`Register.jsx`.

### 3.2 USER / Employee Module (Phase 2)
- **Existing:** Uncommitted prototype files in `features/ticket/` (using local component state).
- **Required:**
  - Integrate with Redux Toolkit (`ticketSlice.js` + `ticketService.js`) for `myTickets`, `selectedTicket`, create, update, delete.
  - Routes: `/user/dashboard`, `/user/tickets`, `/user/tickets/new`, `/user/tickets/:ticketId`, `/user/tickets/:ticketId/edit` (plus optional compatibility redirects from `/tickets/*` if helpful).
  - Refactor existing uncommitted `features/ticket/` components to use shared design system (`src/components/ui/`, `AppLayout`) and Redux `ticketSlice`.
  - Enforce UI eligibility checks (`USER` owner + `status === OPEN` + `assignedAgentId == null`) and handle 400/401/403/404/409.
- **Backend Endpoints:** `POST /api/tickets`, `GET /api/tickets/my`, `GET /api/tickets/{ticketId}`, `PUT /api/tickets/{ticketId}`, `DELETE /api/tickets/{ticketId}` (Confirmed).
- **Missing Dependencies:**
  - **Category list GET endpoint:** Required by `CreateTicketRequest`/`UpdateTicketRequest` (`categoryId`). Until confirmed, `CreateTicketPage` displays an honest Category Dependency State and disables submission; `EditTicketPage` preserves the ticket's existing `categoryId`/`categoryName` from `GET /api/tickets/{ticketId}`.
  - **Employee statistics endpoint & server-side search/filter params:** `TicketSummary` displays server `totalElements` + loaded-page counts; filters explicitly search loaded page rows.
- **Files Likely Created/Modified:** `src/features/ticket/ticketService.js`, `src/features/ticket/ticketSlice.js`, `src/features/ticket/pages/*`, `src/features/ticket/components/*`.

### 3.3 AGENT Module (Phase 3)
- **Existing:** `features/agent/.gitkeep` only.
- **Required:**
  - Screens: `AgentDashboardPage` (`/agent/dashboard`), `AgentAssignedTicketsPage` (`/agent/tickets`), `AgentTicketDetailsPage` (`/agent/tickets/:ticketId`).
  - `agentService.js` + `agentSlice.js`:
    - Fetch `GET /api/agents/tickets` (returns `List<AgentTicketResponse>`, NOT a Spring `Page`).
    - Fetch richer details via `GET /api/tickets/{ticketId}` when viewing details (agent is authorized for assigned tickets).
    - Enforce exact valid workflow in UI:
      1. `ASSIGNED` -> `IN_PROGRESS` via `PATCH /api/agents/tickets/{ticketId}/status` (`{ "status": "IN_PROGRESS" }`).
      2. `IN_PROGRESS` -> Submit Resolution via `PUT /api/agents/tickets/{ticketId}/resolution` (`{ "resolution": "..." }`), which sets status to `RESOLVED`.
      3. `RESOLVED` -> `CLOSED` via `PATCH /api/agents/tickets/{ticketId}/status` (`{ "status": "CLOSED" }`).
    - Confirmation dialogs before status transitions / resolution submission; non-empty resolution validation (1–5000 chars).
- **Backend Endpoints:** `GET /api/agents/tickets`, `PATCH /api/agents/tickets/{ticketId}/status`, `PUT /api/agents/tickets/{ticketId}/resolution`, `GET /api/tickets/{ticketId}` (Confirmed).
- **Missing Dependencies:** `AgentTicketResponse` omits `categoryName`, `priority`, and `createdByName` (available only by calling `GET /api/tickets/{ticketId}`).
- **Files Likely Created/Modified:** `src/features/agent/agentService.js`, `src/features/agent/agentSlice.js`, `src/features/agent/pages/*`, `src/features/agent/components/*`, `src/App.jsx`, `src/app/store.js`.

### 3.4 ADMIN Module (Phase 4)
- **Existing:** `features/admin/.gitkeep` only.
- **Required:**
  - Screens: `AdminDashboardPage` (`/admin/dashboard`), `AdminAllTicketsPage` (`/admin/tickets`), `AdminTicketDetailsPage` (`/admin/tickets/:ticketId`), `AdminAssignmentsPage` (`/admin/assignments`).
  - `adminService.js` + `ticketSlice.js` (`adminTickets`) + `adminSlice.js`:
    - Fetch `GET /api/tickets?page=0&size=10` (Spring `Page<TicketResponse>`).
    - Fetch `GET /api/tickets/{ticketId}`.
    - Assign ticket via `PUT /api/admin/tickets/assign` (`{ ticketId, assigneeId }`) with numeric positive ID validation, confirmation dialog, and feedback.
- **Backend Endpoints:** `GET /api/tickets`, `GET /api/tickets/{ticketId}`, `PUT /api/admin/tickets/assign` (Confirmed).
- **Missing Dependencies:**
  - **Agent directory GET endpoint:** No endpoint lists `AGENT` users. Use a validated numeric Agent ID input (`assigneeId`) instead of a fake dropdown.
  - **Admin statistics endpoint:** `StatsResponse` DTO exists without a controller route. Display only `Page.totalElements` and clearly labelled loaded-page counts.
  - **Category CRUD endpoints:** `CategoryRequest`/`CategoryResponse` DTOs exist without controller routes; do not fabricate category management APIs.
- **Files Likely Created/Modified:** `src/features/admin/adminService.js`, `src/features/admin/adminSlice.js`, `src/features/admin/pages/*`, `src/features/admin/components/*`, `src/App.jsx`, `src/app/store.js`.

### 3.5 Comments & Suggestions UI Shells (Phase 5)
- **Existing:** `features/comments/.gitkeep`, `features/suggestions/.gitkeep` only.
- **Required:**
  - Routes `/comments` and `/suggestions` (protected for authenticated users) plus embeddable `TicketCommentsPanel` and `TicketSuggestionsPanel` shells.
  - Honest "Backend Integration Pending" dependency state explaining no comments or AI suggestion endpoints exist in the active checked-out branch. Zero fake comments or fake AI suggestions.
- **Backend Endpoints:** None on active branch (Missing / Requires backend-team confirmation).
- **Files Likely Created/Modified:** `src/features/comments/*`, `src/features/suggestions/*`, `src/App.jsx`.

---

## 4. Phased Delivery Roadmap

1. **Phase 0 (Current):** Complete read-only audit and create the 4 planning/contract/collaboration/test documents. Await user approval.
2. **Phase 1:** Shared design system (`ui/`, `layout/`, `common/`), `AppUIContext`, Redux store structure, error/date utilities, role-based `App.jsx` routing, and Auth UX polish.
3. **Phase 2:** Complete `USER` ticket module (`ticketSlice`, `ticketService`, all 5 user screens, category dependency handling).
4. **Phase 3:** Complete `AGENT` module (`agentSlice`, `agentService`, assigned list, workflow transitions, resolution form).
5. **Phase 4:** Complete `ADMIN` module (`adminSlice`, `adminService`, paginated all-tickets, assignment workflow).
6. **Phase 5:** `Comments` and `Suggestions` UI shells with honest dependency notices.
7. **Phase 6:** Automated frontend test setup (`Vitest`, `RTL`, `MSW`, `Playwright`) and full unit/component/Redux/E2E suite.
8. **Phase 7:** Real backend integration verification across `USER`, `AGENT`, `ADMIN`, and all error cases.
9. **Phase 8:** Final responsive, accessibility, security, lint, build, `FRONTEND_TEST_REPORT.md`, and Git diff review.
