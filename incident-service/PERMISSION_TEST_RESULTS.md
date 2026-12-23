# Permission and IDOR Test Results

## 1. Application Services Access

Endpoint: `/api/application-services/**`

| Role | GET | POST | PATCH |
|---|---|---|---|
| ADMIN | Allowed | Allowed | Allowed |
| AGENT | 403 Forbidden | 403 Forbidden | 403 Forbidden |
| USER | 403 Forbidden | 403 Forbidden | 403 Forbidden |

**Result:** Only administrators can access and modify application services.

## 2. Agent Verification

| Test | Observed result |
|---|---|
| Verify enabled agent | 204 No Content |
| Verify disabled agent | 400 Bad Request |
| Verify invalid agent ID | 404 Not Found |

**Result:** Agent verification correctly distinguishes enabled, disabled, and invalid agents.

## 3. Incident Assignment and IDOR Protection

Incident: `INC-TEST-001` (ID: 1)

| Test | Observed result |
|---|---|
| Admin assigns incident to Agent B (ID 3) | 200 OK |
| Agent B accesses their assigned incident | 200 OK |
| Agent A (ID 2) accesses Agent B's incident | 404 Not Found |

**Result:** Agents can access their assigned incidents but cannot access incidents assigned to another agent.

## 4. Conclusion

The tested role-based access restrictions and incident ownership checks behaved as expected. Unauthorized catalog access was rejected, and cross-agent incident access was prevented.