# Ticket Resolution Engine frontend

Run `npm ci` and `npm run dev` to start the frontend. The Vite dev server
proxies ticket APIs to port 8080, incident APIs to 8081, routing APIs to 8082
and SLA APIs to 8083. Admin SLA policy requests also go to 8083.

Copy `.env.example` to `.env` to customize `TICKET_PROXY_TARGET`,
`INCIDENT_PROXY_TARGET`, `ROUTING_PROXY_TARGET` or `SLA_PROXY_TARGET`.
The proxy reads these values when Vite starts, so restart Vite after edits.
The `.env` file stays local; do not put secrets in frontend environment files.

React Router DOM handles navigation. Redux Toolkit stores authentication and
RTK Query caches API data, using the shared Axios instance. ThemeProvider uses
Context API for light, dark, and system themes; the choice is saved in this browser.
Tailwind utilities and the shared styles in `index.css` and `theme.css` style the pages.

Pages: home (`/`), login/register, dashboard, ticket list/detail/create/edit,
profile, appearance settings, admin role/category management, and solved library.
Role-specific pages and actions follow backend permissions. The profile displays
account details; the backend has no profile-edit or password-change endpoint.
Admins search by name or email to select users for role changes and enabled agents
for assignment. The protected user search API is paginated and returns only safe
account details. Passwords are never returned.
Users can choose Other / not listed when no category fits. This default category
is added on backend startup. Admins can create categories and recategorize tickets
from their detail page. AI matching is skipped for Other tickets until categorized.
Ticket search and status filtering apply to the loaded page; server pagination
is available for employee and admin lists.

The login demo buttons autofill the previously seeded user, admin, or agent
credentials. They do not submit the form automatically.
Active tickets request AI suggestions using HTTP QUERY and a category body.
Resolved and closed tickets display the saved agent resolution and do not
request AI suggestions. The backend also rejects suggestion requests for these states.

## Vite template notes

This template provides a minimal setup to get React working in Vite with HMR and some ESLint rules.

Currently, two official plugins are available:

- [@vitejs/plugin-react](https://github.com/vitejs/vite-plugin-react/blob/main/packages/plugin-react) uses [Oxc](https://oxc.rs)
- [@vitejs/plugin-react-swc](https://github.com/vitejs/vite-plugin-react/blob/main/packages/plugin-react-swc) uses [SWC](https://swc.rs/)

## React Compiler

The React Compiler is not enabled on this template because of its impact on dev & build performances. To add it, see [this documentation](https://react.dev/learn/react-compiler/installation).

## Expanding the ESLint configuration

If you are developing a production application, we recommend using TypeScript with type-aware lint rules enabled. Check out the [TS template](https://github.com/vitejs/vite/tree/main/packages/create-vite/template-react-ts) for information on how to integrate TypeScript and [`typescript-eslint`](https://typescript-eslint.io) in your project.
