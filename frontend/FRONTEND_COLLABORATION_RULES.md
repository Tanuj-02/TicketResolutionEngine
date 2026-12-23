# Frontend Collaboration & Git Rules — IT Ticket Resolution Engine

This document defines strict collaboration, ownership, and Git safety rules for the multi-developer team working on **IT Ticket Resolution Engine**.

---

## 1. Current Repository & Working Tree Snapshot

- **Active Local Branch:** `feature/vinayak-ticket-entity-dto`
- **Remote Branches:** `origin/develop`, `origin/master`, `origin/feature/admin-module`, `origin/feature/agent-ticket-operations`, `origin/feature/auth-dto-entity`, `origin/feature/comments-global-exception-handling`, `origin/feature/folder-structure`, `origin/feature/frontend-authorization`.
- **Current Uncommitted / Untracked Files (to preserve, never discard):**
  - `frontend/TICKET_FRONTEND_GUIDE.md`
  - `frontend/src/components/common/*`
  - `frontend/src/features/ticket/*`

---

## 2. Absolute Backend Read-Only Boundary

Frontend contributors **must never modify**:
- Any files under `backend/`
- Java controllers, services, repositories, entities, DTOs, mappers, enums, filters
- `SecurityConfig.java`, `JwtConfig.java`, `JwtService.java`
- `application.properties`, `application.yml`, `pom.xml`
- Database schemas or migrations

If an API is missing, incomplete, or returns unexpected fields:
1. Document the gap in `FRONTEND_API_CONTRACT_MATRIX.md`.
2. Render an honest dependency/fallback state in the UI.
3. Coordinate with the backend owner to expose/confirm the endpoint before integrating it.

---

## 3. Team Module Ownership Matrix

| Team Member / Role | Owned Frontend Directories | Notes |
| :--- | :--- | :--- |
| **Sahil** (Authentication) | `src/features/auth/` | Core `authService.js`, `authSlice.js`, `Protected.jsx`, `LogoutButton.jsx` must be preserved. |
| **Vinayak** (Employee Tickets) | `src/features/ticket/` | Employee (`USER`) ticket dashboard, create, details, edit, delete, history. |
| **Surendra** (Agent Operations) | `src/features/agent/` | Agent (`AGENT`) assigned list, workflow transitions, resolution submission. |
| **Naman** (Admin Module) | `src/features/admin/` | Admin (`ADMIN`) all-tickets view, ticket assignment, admin views. |
| **Ankit** (Comments & Exceptions) | `src/features/comments/` (and backend exception handling) | Comments UI integration once backend route is confirmed. |
| **AI / Suggestions** | `src/features/suggestions/` | Suggestions UI shell until backend AI route is confirmed. |
| **Tanuj** (Integration & Coordination) | Shared integration files (see Section 4) | Coordinates merges, central routing, and cross-module compatibility. |

---

## 4. Single-Owner Rule for Shared Central Files

To avoid merge conflicts across branches, shared files are updated **only during coordinated integration**:

- `frontend/package.json` & `frontend/package-lock.json`
- `frontend/index.html`
- `frontend/src/main.jsx`
- `frontend/src/App.jsx` (central route registration)
- `frontend/src/app/store.js` (Redux store reducer registration)
- `frontend/src/app/axiosInstance.js` (single shared HTTP client)
- `frontend/src/index.css` & `frontend/src/App.css`
- `frontend/src/context/AppUIContext.jsx`
- `frontend/src/components/ui/`, `frontend/src/components/layout/`, `frontend/src/components/common/`
- `frontend/src/utils/`

### Feature Export Pattern
Each feature module (`auth`, `ticket`, `agent`, `admin`, `comments`, `suggestions`) keeps its own `Service`, `Slice`, `components/`, and `pages/` inside its own directory and exposes clean page/reducer exports for central registration in `store.js` and `App.jsx`.

---

## 5. Git Safety & PR Workflow Rules

### Prohibited Destructive Git Commands
Never run:
- `git reset --hard`
- `git clean -fd`
- `git checkout .`
- `git restore .`
- `git push --force`

Never commit, push, rebase, merge, or switch branches without explicit user approval. Never discard or overwrite uncommitted teammate/local changes.

### Recommended Feature PR Workflow
1. Sync with the agreed integration branch (`develop`).
2. Create a scoped feature branch (e.g., `feature/frontend-agent-module`).
3. Keep all edits strictly inside `frontend/` and your assigned module (plus agreed docs).
4. Verify before opening a PR:
   - `npm run lint` passes with zero errors.
   - `npm run build` succeeds.
   - `npm run test:run` passes (once Phase 6 test runner is configured).
   - `git diff --name-only` confirms no `backend/` or unrelated teammate files were touched.
5. Open a PR for review; merge one PR at a time.
6. During conflict resolution, inspect both incoming and current changes side-by-side (especially in `App.jsx` and `store.js`) to preserve every module's routes and reducers.
7. Re-run `lint`, `build`, and `test:run` immediately after every merge.
