# Ticket Comment & Global Exception Handling API Documentation

Base URL: `/api`  
Swagger UI: `/swagger-ui.html` | OpenAPI JSON: `/v3/api-docs`

All `/api/tickets/**` endpoints require a valid JWT Bearer token:
`Authorization: Bearer <accessToken>`

---

## Standard Error Response Format

All error responses across the backend follow a consistent JSON schema (`ErrorResponse`):

```json
{
  "timestamp": "2026-12-08T10:30:00",
  "status": 404,
  "error": "NOT_FOUND",
  "message": "Ticket not found with id: '100'",
  "path": "/api/tickets/100/comments",
  "details": null
}
```

Validation errors (`400 VALIDATION_FAILED`) populate `details` with field-level messages:

```json
{
  "timestamp": "2026-12-08T10:30:00",
  "status": 400,
  "error": "VALIDATION_FAILED",
  "message": "Request validation failed",
  "path": "/api/tickets/100/comments",
  "details": {
    "content": "Comment cannot be empty"
  }
}
```

---

## Comment & Discussion Endpoints

### 1. Create Top-Level Comment
- **Method & URL:** `POST /api/tickets/{ticketId}/comments`
- **Authentication:** Required (JWT Bearer)
- **Required Role / Permission:**
  - `ADMIN`: any ticket
  - `AGENT`: tickets assigned to the agent
  - `USER` (Employee): tickets created by the employee
- **Request Body:**
```json
{
  "content": "The Wi-Fi issue is still occurring."
}
```
- **Successful Response (`201 Created`):**
```json
{
  "id": 1,
  "ticketId": 100,
  "parentCommentId": null,
  "authorId": 1,
  "authorUsername": "ankit_kumar",
  "authorRole": "USER",
  "content": "The Wi-Fi issue is still occurring.",
  "edited": false,
  "deleted": false,
  "canEdit": true,
  "canDelete": true,
  "canReply": true,
  "createdAt": "2026-12-08T10:30:00",
  "updatedAt": null,
  "replies": []
}
```
- **Possible Error Responses:** `400 BAD_REQUEST` / `VALIDATION_FAILED`, `401 UNAUTHORIZED`, `403 FORBIDDEN`, `404 NOT_FOUND`, `500 INTERNAL_SERVER_ERROR`

---

### 2. Reply to an Existing Comment
- **Method & URL:** `POST /api/tickets/{ticketId}/comments/{commentId}/replies`
- **Authentication:** Required (JWT Bearer)
- **Required Role / Permission:** Ticket creator (`USER`), assigned `AGENT`, or `ADMIN`
- **Request Body:**
```json
{
  "content": "Please restart the network adapter."
}
```
- **Successful Response (`201 Created`):** `CommentResponse` with `parentCommentId` set to `{commentId}`.
- **Possible Error Responses:** `400 VALIDATION_FAILED`, `401 UNAUTHORIZED`, `403 FORBIDDEN`, `404 NOT_FOUND` (missing ticket or parent comment), `422 UNPROCESSABLE_ENTITY` (parent comment belongs to a different ticket or is deleted), `500 INTERNAL_SERVER_ERROR`

---

### 3. Retrieve Ticket Comments (Nested Tree)
- **Method & URL:** `GET /api/tickets/{ticketId}/comments?page=0&size=20`
- **Authentication:** Required (JWT Bearer)
- **Required Role / Permission:** Ticket creator (`USER`), assigned `AGENT`, or `ADMIN`
- **Request Body:** None
- **Successful Response (`200 OK`):**
```json
{
  "ticketId": 100,
  "totalComments": 2,
  "page": 0,
  "size": 20,
  "totalTopLevelComments": 1,
  "totalPages": 1,
  "comments": [
    {
      "id": 1,
      "ticketId": 100,
      "parentCommentId": null,
      "authorId": 1,
      "authorUsername": "ankit_kumar",
      "authorRole": "USER",
      "content": "The Wi-Fi issue is still occurring.",
      "edited": false,
      "deleted": false,
      "canEdit": true,
      "canDelete": true,
      "canReply": true,
      "createdAt": "2026-12-08T10:30:00",
      "updatedAt": null,
      "replies": [
        {
          "id": 2,
          "ticketId": 100,
          "parentCommentId": 1,
          "authorId": 3,
          "authorUsername": "agent_rahul",
          "authorRole": "AGENT",
          "content": "Please restart the network adapter.",
          "edited": false,
          "deleted": false,
          "canEdit": false,
          "canDelete": false,
          "canReply": true,
          "createdAt": "2026-12-08T10:35:00",
          "updatedAt": null,
          "replies": []
        }
      ]
    }
  ]
}
```
- **Possible Error Responses:** `400 VALIDATION_FAILED` (invalid query/path parameters), `401 UNAUTHORIZED`, `403 FORBIDDEN`, `404 NOT_FOUND`

---

### 4. Retrieve Specific Comment
- **Method & URL:** `GET /api/tickets/{ticketId}/comments/{commentId}`
- **Authentication:** Required (JWT Bearer)
- **Required Role / Permission:** Ticket creator (`USER`), assigned `AGENT`, or `ADMIN`
- **Request Body:** None
- **Successful Response (`200 OK`):** `CommentResponse`
- **Possible Error Responses:** `401 UNAUTHORIZED`, `403 FORBIDDEN`, `404 NOT_FOUND`

---

### 5. Edit Comment
- **Method & URL:** `PUT /api/tickets/{ticketId}/comments/{commentId}`
- **Authentication:** Required (JWT Bearer)
- **Required Role / Permission:** Original comment author OR `ADMIN` (`AGENT` cannot edit other users' comments)
- **Request Body:**
```json
{
  "content": "Updated comment text."
}
```
- **Successful Response (`200 OK`):** `CommentResponse` with `edited: true`, original `createdAt` preserved, and `updatedAt` populated.
- **Possible Error Responses:** `400 VALIDATION_FAILED`, `401 UNAUTHORIZED`, `403 FORBIDDEN`, `404 NOT_FOUND`, `422 UNPROCESSABLE_ENTITY` (comment is deleted)

---

### 6. Soft-Delete Comment
- **Method & URL:** `DELETE /api/tickets/{ticketId}/comments/{commentId}`
- **Authentication:** Required (JWT Bearer)
- **Required Role / Permission:** Original comment author OR `ADMIN` (`AGENT` cannot delete other users' comments)
- **Request Body:** None
- **Successful Response (`200 OK`):**
```json
{
  "id": 1,
  "ticketId": 100,
  "deleted": true,
  "message": "Comment deleted successfully"
}
```
- **Possible Error Responses:** `401 UNAUTHORIZED`, `403 FORBIDDEN`, `404 NOT_FOUND`, `422 UNPROCESSABLE_ENTITY` (comment is already deleted)
