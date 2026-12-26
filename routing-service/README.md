# Routing Service

Start from the repository root. The service uses JDK 25, Maven, MySQL 8 and Kafka. Default HTTP port: 8082. It owns routing configuration and attempts. The ticket backend owns ticket creation, assignment and status.

## Local setup

1. Create the local schema and service account with a MySQL administrator. Substitute a local password.

   ```sql
   CREATE DATABASE routing_flow CHARACTER SET utf8mb4;
   CREATE USER 'routing_app'@'localhost' IDENTIFIED BY '<local-password>';
   GRANT ALL PRIVILEGES ON routing_flow.* TO 'routing_app'@'localhost';
   ```

2. Start a Kafka broker with a reachable bootstrap listener (default localhost:9092). For a local Apache Kafka 4.x binary distribution, use its native KRaft startup commands. On Windows from the Kafka distribution directory:

   ```powershell
   $clusterId = .\bin\windows\kafka-storage.bat random-uuid
   # Format a fresh broker data directory once.
   .\bin\windows\kafka-storage.bat format --standalone -t $clusterId -c config/server.properties
   .\bin\windows\kafka-server-start.bat config/server.properties
   ```

3. Open another PowerShell window in the project root:

   ```powershell
   Set-Location routing-service
   Copy-Item .env.example .env
   # Set ROUTING_DB_PASSWORD in .env before starting.
   mvn spring-boot:run
   ```

   Flyway applies V1 and Hibernate validates the schema. Spring Kafka declares the two local topics with one partition and one replica. The listener stays off during foundation setup. Once an AgentSelection bean is available, set ROUTING_SELECTION_ENABLED=true in the process environment and restart. Enabling it without the bean fails startup.

## Team handoff

- Sahil implements AgentSelection.select(TicketCreated). Return the input eventId and ticketId, the routing outcome, optional selected agent ID and decision time. Configuration exposes one required skill per category. Agent shifts use UTC instants with an inclusive start and exclusive end. Capacity zero means no available slots.
- Ankit owns the admin configuration endpoints for skills, category mappings, agent skills, shifts and capacities. Surendra consumes them in the admin UI. Proposed paths under /api/routing are /skills, /categories/{categoryId}/skill and /agents/{agentId}/configuration. For the agent configuration, exchange skillIds, shifts (startsAt, endsAt) and maxActive. These HTTP endpoints are team implementation tasks.
- Naman supplies active workload from the ticket backend. Count ASSIGNED and IN_PROGRESS, including agents with zero tickets. Vinayak publishes creation events from the ticket outbox and applies decisions in the ticket backend, checking eligibility, remaining capacity and manual assignment before writing.
- Every external ID is numeric. Routing tables reference local skills by foreign key, and tickets, categories and agents by external IDs.

## Kafka contract

Use UTF-8 JSON values and the ticket ID as a decimal string key on both topics. Use a UUID eventId per routing request. Retries retain the same ID. A deliberate reroute creates a new ID. Timestamps are UTC. Priority uses the existing ticket priority name.

ticket.created (ticket backend to routing):

```json
{"eventId":"40b50bd5-d139-489f-ad30-83c95ee1af44","ticketId":42,"categoryId":5,"priority":"HIGH","createdAt":"2026-12-26T04:30:00Z"}
```

routing.decided (routing to ticket backend):

```json
{"eventId":"40b50bd5-d139-489f-ad30-83c95ee1af44","ticketId":42,"outcome":"SELECTED","selectedAgentId":17,"decidedAt":"2026-12-26T04:30:01Z"}
```

For CATEGORY_UNMAPPED, NO_SKILL_MATCH, OFF_SHIFT or AT_CAPACITY, set selectedAgentId to null. The attempt is persisted before publishing. Replayed input reuses the stored decision and can publish it again. Deduplicate by eventId when applying a decision.

## Foundation verification

Verified local startup, Hibernate validation and Flyway V1 against MySQL. Using a temporary single-node Kafka broker and a temporary selection bean that returned agent 17, sent the same ticket.created event twice. Both routing.decided records had ticket key 42 and the expected event ID and agent. The database contained the routing attempt under its unique event ID. This verifies transport and replay with the selection contract. The production selection rules and ticket backend integration are the next team deliverables.
