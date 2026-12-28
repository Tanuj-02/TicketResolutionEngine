# Ticket Resolution Engine

**Resolve** is a full-stack IT support application for reporting issues, assigning support agents, tracking progress, and recording solutions. It also generates AI suggestions for active tickets using resolutions from previously solved tickets in the same category.

The application has three roles: **User**, **Admin**, and **Agent**. Its React frontend connects to a Spring Boot backend, which stores application data in MySQL and uses Spring AI with Groq for suggestions.

This guide covers **local machine setup only**.

## Contents

- [Features](#features)
- [Technology stack](#technology-stack)
- [Architecture](#architecture)
- [Class diagram](#class-diagram)
- [Ticket and AI workflows](#ticket-and-ai-workflows)
- [Repository structure](#repository-structure)
- [Local machine setup](#local-machine-setup)
- [API overview](#api-overview)
- [Current limitations](#current-limitations)
- [Contributors](#contributors)

## Features

### Users

- Register and sign in with an email address and password.
- Create tickets with a title, description, category, and priority.
- Choose **Other / not listed** when the category list does not fit the issue.
- View their own tickets and track ticket status and assignment.
- Edit their own tickets while they are open and unassigned.
- Delete open, unassigned tickets they own.
- View AI suggestions for active, categorized tickets and saved resolutions for solved tickets.

### Admins

- View all tickets and their details.
- Search users by name or email and change their roles.
- Find enabled agents by name or email and assign tickets.
- Create categories and move tickets into the correct category.
- Browse saved solutions by category in the solved library.
- Delete open, unassigned tickets.

### Agents

- View tickets assigned to them.
- Start work on assigned tickets.
- Save a resolution and mark a ticket resolved.
- Close resolved tickets.
- View AI suggestions while working on active tickets.

### Shared application features

- Home page, dashboard, navbar/sidebar, footer, account profile, and appearance settings.
- Responsive layouts with light, dark, and system themes.
- JWT authentication, role checks, and ticket-level access checks.
- Request validation, custom exceptions, and one global exception handler.
- Swagger UI at `/docs` and OpenAPI JSON at `/v3/api-docs`.
- Demo login buttons that autofill existing local demo accounts.

## Technology stack

| Layer | Technologies |
| --- | --- |
| Frontend | React 19, Vite 8, React Router DOM 7 |
| State and requests | Redux Toolkit, RTK Query, Axios |
| Appearance | Tailwind CSS 4, shared CSS, Context API for theme preferences |
| Backend | Java 25, Spring Boot 4.2, Spring Web MVC |
| Authentication | Spring Security, JWT, BCrypt password hashing |
| Persistence | Spring Data JPA, Hibernate, MySQL |
| AI | Spring AI 2.1, `ChatClient`, `ChatModel`, Groq's OpenAI-compatible API |
| API documentation | springdoc-openapi, Swagger UI |
| Build tools | Maven Wrapper, npm |

Versions above describe the current source configuration. See the Maven POM and npm lockfile for dependency details.

## Architecture

The ticket backend is a Spring Boot application on port `8080`. The repository also contains separate incident (`8081`), routing (`8082`) and SLA (`8083`) services. The React frontend uses Vite proxy rules in local development.

![Application architecture](./architecture.excalidraw.png)

This diagram shows the original ticket application. Routing and SLA are separate service projects.

AI suggestions are returned in the API response. They are **not stored** in MySQL. The ticket's `resolution` field stores the agent's actual solution.

## Class diagram

This diagram shows the core entities, their relationships, and the role, status, and priority enums.

![Core class diagram](./class%20diagram.excalidraw.png)

`User.password` contains a BCrypt hash. User search and role-update response DTOs do not expose passwords.

## Ticket and AI workflows

### Ticket lifecycle

```mermaid
stateDiagram-v2
    [*] --> OPEN : User creates a ticket
    OPEN --> ASSIGNED : Admin assigns an agent
    ASSIGNED --> IN_PROGRESS : Agent starts work
    IN_PROGRESS --> RESOLVED : Agent saves a resolution
    RESOLVED --> CLOSED : Agent closes the ticket
```

Users can edit their own tickets only while they are `OPEN` and unassigned. Owners and admins can delete tickets under the same state conditions. Admins can update ticket categories; the assignment endpoint can also reassign tickets.

### AI suggestion flow

1. Opening an active ticket requests `QUERY /api/tickets/{ticketId}/suggestion` with a body such as `{"categoryId":1}`.
2. The backend checks that the caller can view the ticket and that the category matches it.
3. Resolved and closed tickets are rejected for AI generation. Tickets categorized as `Other` receive a message asking for categorization.
4. `TicketSuggestionService` calls `TicketService.getSolvedTickets(...)` **directly**. It does not make an internal HTTP request.
5. The repository retrieves tickets in the same category that are `RESOLVED` or `CLOSED` and have a nonblank resolution. The current ticket is excluded.
6. If no related solved tickets exist, the service returns a message without calling the model.
7. Otherwise, `ChatClient`, configured with `ChatModel`, sends the current issue and past resolutions to Groq and returns a suggestion.

Relatedness currently means **the same category**. There is no embedding search, vector database, chat history, or automatic application of a suggested fix.

## Repository structure

```text
TicketResolutionEngine/
├── backend/TicketResolutionEngine/
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   └── src/main/
│       ├── java/com/runtimerangers/ticketresolutionengine/
│       │   ├── config/
│       │   ├── controller/
│       │   ├── dto/request/ and dto/response/
│       │   ├── entity/
│       │   ├── enums/
│       │   ├── exception/
│       │   ├── filters/ and security/
│       │   ├── mapper/
│       │   ├── repository/
│       │   └── service/
│       └── resources/application.properties
├── frontend/
│   ├── package.json
│   ├── vite.config.js
│   └── src/
│       ├── app/          # Redux store, API endpoints, Axios
│       ├── components/   # Layout and reusable UI
│       ├── context/      # Theme context and provider
│       ├── features/     # Authentication and tickets
│       ├── pages/        # Home, dashboard, profile, admin, settings
│       ├── index.css
│       └── theme.css
└── README.md
```

## Local machine setup

### 1. Prerequisites

- Git.
- **JDK 25**, matching `java.version` in the backend POM.
- **Node.js 20.19+ within the 20.x line, or 22.12+**, matching Vite's supported engine range, and npm.
- A running local MySQL server and access to create a development database.
- A Groq API key and access to the configured model for AI suggestions.

The Maven Wrapper is included, so a separate Maven installation is optional. Initial dependency installation requires an internet connection.

### 2. Clone the repository

```sh
git clone https://github.com/Tanuj-02/TicketResolutionEngine.git
cd TicketResolutionEngine
```

### 3. Create a local database

Run this in your MySQL client:

```sql
CREATE DATABASE IF NOT EXISTS ticket_resolution_engine
    CHARACTER SET utf8mb4;
```

Use your local MySQL account in the environment settings below. The backend uses `spring.jpa.hibernate.ddl-auto=update` to create or update tables on startup; you do not need to manually create the entity tables.

### 4. Configure the backend environment

Create `backend/TicketResolutionEngine/.env` with your own local values. This file is ignored by Git.

```dotenv
DB_HOST=localhost
DB_PORT=3306
DB_NAME=ticket_resolution_engine
MYSQL_USERNAME=your_mysql_username
MYSQL_PASSWORD=your_mysql_password

SECURITY_USERNAME=local_user
SECURITY_PASSWORD=choose_a_local_security_password
JWT_SECRET=replace_with_a_generated_base64_key

GROQ_API_KEY=replace_with_your_groq_api_key
GROQ_BASE_URL=https://api.groq.com/openai/v1
GROQ_MODEL=openai/gpt-oss-20b
GROQ_TEMPERATURE=0.7

SWAGGER_UI_PATH=/docs
```

`SECURITY_USERNAME` and `SECURITY_PASSWORD` are Spring configuration values, not application accounts. Register application accounts through the UI or authentication API.

Generate a JWT key that decodes to at least 32 bytes. For example, in PowerShell:

```powershell
$keyBytes = New-Object byte[] 32
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($keyBytes)
[Convert]::ToBase64String($keyBytes)
```

Copy the generated value into `JWT_SECRET`. Keep credentials out of commits and screenshots.

**Load the variables before starting the backend.** This repository does not automatically import `.env`. Configure your IDE to load this file, or use the following commands in PowerShell from the repository root:

```powershell
cd backend/TicketResolutionEngine

# This reads key=value lines; it does not execute the file as a script.
Get-Content .env | ForEach-Object {
    $line = $_.Trim()
    if ($line -and !$line.StartsWith('#')) {
        $name, $value = $line -split '=', 2
        [Environment]::SetEnvironmentVariable($name.Trim(), $value.Trim(), 'Process')
    }
}

.\mvnw.cmd "-Dmaven.test.skip=true" spring-boot:run
```

Use plain `KEY=value` lines without surrounding quotes for this PowerShell loader. Splitting only on the first `=` preserves Base64 padding in the JWT key.

On macOS/Linux, from `backend/TicketResolutionEngine`, load the same simple environment file and run:

```sh
set -a
. ./.env
set +a
./mvnw -Dmaven.test.skip=true spring-boot:run
```

The shell version sources the file, so use only your own trusted `.env`; quote shell-special characters in its values when necessary. Use your IDE's environment configuration instead if preferred.

The run commands explicitly skip test compilation and execution. They are startup instructions, not a claim about automated test results.

The backend starts at **http://localhost:8080**. Restart it after changing environment variables, and reload those variables in the terminal or IDE first.

### 5. Start the frontend

Open another terminal from the repository root:

```sh
cd frontend
npm ci
npm run dev
```

Open the local URL printed by Vite, normally **http://localhost:5173**. Copy `frontend/.env.example` to `frontend/.env` if you need to change service addresses. The defaults send ticket calls to `8080`, incident calls to `8081`, routing calls to `8082` and SLA calls to `8083`. No frontend API key is needed.

Useful frontend checks:

```sh
npm run lint
npm run build
```

### 6. Bootstrap the first local admin

Registration always creates a `USER`. A new database has no administrator, so bootstrap the first one locally:

1. Register an account through `/register`, for example `aarav.sharma@example.com`.
2. Run the following targeted update in your **local development database**:

   ```sql
   USE ticket_resolution_engine;

   UPDATE users
   SET role = 'ADMIN'
   WHERE email = 'aarav.sharma@example.com';

   SELECT id, username, email, role
   FROM users
   WHERE email = 'aarav.sharma@example.com';
   ```

3. Sign out and sign in again to refresh the frontend's account information.
4. Open **Administration**. Search registered people by name/email and promote the required accounts to `AGENT` or `ADMIN`.

Further role changes use the admin API/UI; no further manual SQL is needed for this workflow.

### 7. Create categories and try a ticket workflow

- The backend adds an `Other` category on startup if it is missing.
- As an admin, add categories such as **Login Issues**, **Network and VPN**, **Email and Calendar**, and **Hardware**.
- As a user, create a ticket. If nothing fits, choose **Other / not listed** and describe the problem.
- As an admin, open the ticket, choose an enabled agent by name/email, and assign it. For an `Other` ticket, create/select a suitable category and update the ticket's category.
- As the assigned agent, start work, record the resolution, and close the ticket when appropriate.
- Create another active ticket in the same category and open it to request a suggestion using the previous solution.

### Local multi-service integration

Start MySQL and a Kafka broker on `localhost:9092`. Create the `routing_flow` and `sla_flow` schemas using the instructions in the service READMEs. Give the routing and SLA services their own local `.env` files based on their `.env.example` files. Use the **same local `JWT_SECRET`** in the ticket, routing and SLA services. Keep the real passwords and secret out of Git.

Start the ticket backend (`8080`), routing service (`8082`), SLA service (`8083`) and then Vite. The incident service (`8081`) is optional for the ticket-routing-SLA flow. Vite routes requests as follows:

| Browser path | Local service |
| --- | --- |
| `/api/routing/**` | Routing, `8082` |
| `/api/sla/**`, `/api/admin/sla-policies/**` | SLA, `8083` |
| `/api/incidents/**`, `/api/application-services/**` | Incident, `8081` |
| Other `/api/**` | Ticket backend, `8080` |

The ticket backend saves a `ticket.created` outbox event with each new ticket and publishes it to Kafka. Both routing and SLA use the event fields `eventId`, `ticketId`, `categoryId`, `priority` and `createdAt`. Routing's `routing.decided` event contains `eventId`, `ticketId`, `outcome`, `selectedAgentId` and `decidedAt`; the ticket backend consumes it with a replay check. SLA uses the ticket priority to calculate a warning and due time.

**Current integration limits:** Routing's listener stays disabled because `AgentSelection` has no implementation in `develop`. Leave `ROUTING_SELECTION_ENABLED=false` until that implementation is merged. The ticket backend does not yet publish `ticket.resolved`, so SLA cannot mark live tickets resolved from that event. The frontend calls `GET /api/sla/tickets/{ticketId}`, but that endpoint is not yet implemented. These gaps prevent a complete ticket-to-assignment-to-SLA demonstration today.

The routing workload HTTP client currently forwards an incoming admin's JWT. A Kafka listener has no incoming HTTP request or user token, so the future `AgentSelection` implementation needs an explicit, limited service-to-service authentication contract before it can call the admin-only workload API. Ticket Service and Routing Service also hold separate capacity values; keep them consistent until the team agrees on one authoritative value.

**Verified locally on 28 Dec:** a fictional user created a Network and VPN ticket through Vite. Its `ticket.created` outbox row reached `PUBLISHED`, and SLA stored the matching MEDIUM-priority deadline (480-minute target, 60-minute warning lead). Admin requests through Vite reached ticket, routing and SLA APIs; regular-user requests to routing skills and SLA policies returned `403`, and anonymous requests returned `401`. Auto-assignment and resolution delivery remain unverified because the implementations above are missing.

For an assignment demo, configure category skills, agent skills and shifts first. Also ensure the ticket backend sees positive `maxCapacity` for the chosen agent; the current local dummy agents have `0`, so its final assignment guard would reject a selected routing decision. The routing capacity table currently has no configured agent rows in this local database.

If an existing SLA database has a failed V2 Flyway record from the old check-constraint name, inspect the schema first, then repair only that failed migration record before restarting. The corrected V2 uses MySQL 8's `sla_policies_chk_1` name. A database that already applied the older V2 successfully may need a reviewed Flyway checksum repair after pulling this change; do not reset its data.

### Local demo autofill

The login page fills the following credentials when a demo role is selected. The accounts must already exist in your local database; the buttons do not create them.

| Button | Email | Expected role |
| --- | --- | --- |
| Login as User | `rohan.desai@example.com` | `USER` |
| Login as Admin | `aarav.sharma@example.com` | `ADMIN` |
| Login as Agent | `arjun.rao@example.com` | `AGENT` |

The local demo password is `Pass@123`. Register these accounts and set their roles as described above if using a fresh database. Selecting a button autofills the form; click **Sign in** to submit it. Existing dummy tickets from one developer's database are not included automatically when cloning the repository.

### Local troubleshooting

| Problem | What to check |
| --- | --- |
| Missing environment placeholder | Load `.env` into the process or IDE before startup. |
| Invalid Base64 or short JWT key | Regenerate `JWT_SECRET`; it must decode to at least 32 bytes. |
| Database connection failure | Confirm MySQL is running, the database exists, and the host, port, username, and password match. |
| Frontend requests fail | Confirm the relevant service is running and check the targets in `frontend/.env` and the Vite proxy table above. |
| AI returns unavailable | Check the Groq key, model access, connectivity, and the base URL including `/openai/v1`. |
| No related solved tickets | Save a resolution on a resolved/closed ticket in the same category first. |
| Demo login fails | Create the demo account locally and check its password and role. |

## API overview

Authenticate through `POST /api/auth/login`. Send the returned token as `Authorization: Bearer <accessToken>` for protected requests. Access also depends on ticket ownership and assignment, not just the role name.

| Method | Endpoint | Purpose / access |
| --- | --- | --- |
| POST | `/api/auth/register` | Register a normal user; public |
| POST | `/api/auth/login` | Sign in; public |
| GET | `/api/categories` | List categories; authenticated |
| POST | `/api/categories` | Create a category; admin |
| POST | `/api/tickets` | Create a ticket; user |
| GET | `/api/tickets/my` | List the user's own tickets |
| GET | `/api/tickets` | List all tickets; admin |
| GET | `/api/tickets/{ticketId}` | View a ticket; owner, assigned agent, or admin |
| PUT | `/api/tickets/{ticketId}` | Edit an open, unassigned ticket; user owner |
| DELETE | `/api/tickets/{ticketId}` | Delete an open, unassigned ticket; owner or admin |
| PATCH | `/api/tickets/{ticketId}/category` | Change a ticket's category; admin |
| QUERY | `/api/tickets/solved` | Retrieve solved tickets in a category; admin |
| QUERY | `/api/tickets/{ticketId}/suggestion` | Suggest a solution for an active ticket; owner, assigned agent, or admin |
| GET | `/api/admin/users` | Search people; admin |
| PATCH | `/api/admin/users/{userId}/role` | Change a user's role; admin |
| PUT | `/api/admin/tickets/assign` | Assign an enabled agent; admin |
| GET | `/api/agents/tickets` | List tickets assigned to the signed-in agent |
| PATCH | `/api/agents/tickets/{ticketId}/status` | Advance an assigned ticket's status |
| PUT | `/api/agents/tickets/{ticketId}/resolution` | Save a resolution on an assigned in-progress ticket |

The solved-ticket and suggestion `QUERY` endpoints both accept:

```json
{"categoryId": 1}
```

For example, using `curl` (`curl.exe` in Windows PowerShell if needed):

```sh
curl -X QUERY "http://localhost:8080/api/tickets/solved?page=0&size=10" \
  -H "Authorization: Bearer YOUR_ACCESS_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"categoryId":1}'
```

User search accepts `search`, optional `role`, optional `enabled`, and pagination parameters. The frontend uses `role=AGENT&enabled=true` for assignment choices. Role changes accept `{"role":"AGENT"}`; assignments accept `{"ticketId":1,"assigneeId":7}`. The UI resolves these IDs from the selected person.

Open **http://localhost:8080/docs** for Swagger UI and **http://localhost:8080/v3/api-docs** for OpenAPI JSON. Use Swagger's **Authorize** button with the login token. The installed Swagger library does not support executing `QUERY`; those operations are described in the API information and can be called with curl or another HTTP client.

Errors use a simple JSON message, with a `fieldErrors` map for validation failures. Custom exceptions map to `400`, `401`, `403`, `404`, `409`, or `503`; unexpected failures return a safe `500` message.

## Current limitations

- Profile details can be viewed, but profile editing and password changes do not have backend endpoints yet.
- Ticket search/status filters in the frontend apply to the loaded page. User and admin ticket lists support server pagination.
- AI retrieval is category-based and sends all matching saved resolutions in the prompt; a large history may exceed the model's context limit.
- Ticket text and saved resolutions are sent to the external AI provider. Avoid passwords, tokens, and sensitive information in this content; prompt instructions are not a complete data-protection mechanism.
- AI suggestions are advisory, generated on request, and not persisted. They do not change ticket status or apply a fix.
- No deployment instructions or workload-capacity claims are included in this guide.

## Contributors

| Contributor | Responsibilities |
| --- | --- |
| Tanuj | AI Suggestions|
| Sahil | Security |
| Vinayak | Ticket-related tasks |
| Naman | Admin-related tasks |
| Surendra | Agent-related tasks |
| Ankit | Exception Handling and Documentation |

The contributor responsibilities above follow the team's supplied assignments. Setup instructions in this README currently cover local development only.

## SLA Policy Demo and Boundary Verification

### Temporary demo policy

For local demonstrations, an administrator can configure a short HIGH-priority SLA policy using:

`PUT /api/admin/sla-policies/HIGH`

Request body:

```json
{
  "targetMinutes": 2,
  "warningLeadMinutes": 1
}
```

This creates a 2-minute resolution target with a warning 1 minute before the deadline.

After the demonstration, restore the original HIGH-priority policy:

```json
{
  "targetMinutes": 120,
  "warningLeadMinutes": 30
}
```

Use an ADMIN bearer token for both requests. Apply demo policies only in a local development environment.

### Applied policy snapshot

When a ticket is first processed, the service stores its priority, target minutes, warning lead minutes, creation timestamp, warning timestamp and due timestamp. Later policy changes do not recalculate existing ticket deadlines.

### Deadline boundary tests

Run the automated tests:

```powershell
mvn test
```

The `DeadlineBoundaryTest` verifies:

- A ticket is not breached exactly at its due time.
- A ticket is breached after its due time.
- Resolution exactly at the due time is considered on time.

The tests verify the time-comparison rules; the database scanner queries are separate runtime behavior.
