# Module 14 — API Contract & Frontend Integration

## 1. REST API Specification

Module 14 standardizes and governs the API endpoints responsible for application state transitions.

---

### 1.1 Recruiter Status Transition Endpoint

* **Route**: `PATCH /api/v1/recruiter/applications/{id}/status` (also supports `PUT`)
* **Authorization**: `RECRUITER`, `HIRING_MANAGER`, `COMPANY_OWNER`, `COMPANY_ADMIN`, `ADMIN`
* **Request Headers**:
  - `Content-Type: application/json`
  - `Authorization: Bearer <jwt_token>`
* **Request Body** (`ApplicationStatusTransitionRequest`):
```json
{
  "status": "SHORTLISTED",
  "reason": "Strong background in distributed consensus and Spring Boot",
  "notes": "Fast-tracked for round 1 panel interview",
  "expectedVersion": 2
}
```

* **Success Response (HTTP 200 OK)**:
```json
{
  "success": true,
  "message": "Application status updated successfully",
  "data": {
    "id": 1001,
    "jobId": 77,
    "jobTitle": "Principal Java Engineer",
    "companyId": 50,
    "companyName": "Acme Corp",
    "status": "SHORTLISTED",
    "version": 3,
    "updatedAt": "2026-10-29T02:40:00Z"
  }
}
```

* **Error Responses**:
  - **HTTP 400 Bad Request**: Rejection reason missing when `status: "REJECTED"`, or recruiter attempting withdrawal.
  - **HTTP 403 Forbidden**: Recruiter not affiliated with company tenant, or recruiter attempting hire confirmation.
  - **HTTP 404 Not Found**: Application ID does not exist.
  - **HTTP 409 Conflict**: Application in terminal state (`TERMINAL_STATE_IMMUTABLE`), or optimistic concurrency version mismatch.

---

### 1.2 Candidate Withdrawal Endpoint

* **Route**: `POST /api/v1/applications/{id}/withdraw`
* **Authorization**: `USER` (Candidate owner)
* **Request Body** (Optional `JobApplicationWithdrawalRequest`):
```json
{
  "reason": "Accepted another offer"
}
```

* **Success Response (HTTP 200 OK)**:
```json
{
  "success": true,
  "message": "Application withdrawn successfully",
  "data": {
    "id": 1001,
    "status": "WITHDRAWN",
    "withdrawnAt": "2026-10-29T02:41:00Z",
    "version": 2
  }
}
```

* **Error Responses**:
  - **HTTP 400 Bad Request**: Application already withdrawn, rejected, or hired.
  - **HTTP 403 Forbidden**: User is not the owner of the application.
  - **HTTP 404 Not Found**: Application not found.

---

### 1.3 Application Status History Endpoint

* **Route**: `GET /api/v1/recruiter/applications/{id}/history` (Recruiter) / `GET /api/v1/applications/{id}/history` (Candidate)
* **Success Response (HTTP 200 OK)**:
```json
{
  "success": true,
  "message": "Application status history retrieved successfully",
  "data": [
    {
      "id": 201,
      "previousStatus": null,
      "newStatus": "APPLIED",
      "changedAt": "2026-10-20T10:00:00Z",
      "changedByName": "Candidate",
      "actorRole": "CANDIDATE",
      "reason": "Initial application submission"
    },
    {
      "id": 202,
      "previousStatus": "APPLIED",
      "newStatus": "SCREENING",
      "changedAt": "2026-10-22T14:30:00Z",
      "changedByName": "John Doe",
      "actorRole": "RECRUITER",
      "reason": "Resume meets technical baseline criteria"
    },
    {
      "id": 203,
      "previousStatus": "SCREENING",
      "newStatus": "SHORTLISTED",
      "changedAt": "2026-10-24T09:15:00Z",
      "changedByName": "Jane Smith",
      "actorRole": "HIRING_MANAGER",
      "reason": "Candidate shortlisted for technical interview loop"
    }
  ]
}
```

---

## 2. Frontend Integration

### 2.1 Candidate Portal Integration
* **File**: `src/main/resources/static/app/user/applications/applications.js`
* **Features**:
  1. Status badges dynamically color-code canonical states (`APPLIED`: primary, `SCREENING`: info, `SHORTLISTED`/`INTERVIEW`: warning, `OFFER`/`HIRED`: success, `REJECTED`: danger, `WITHDRAWN`: secondary).
  2. Terminal State Check:
     ```javascript
     const isWithdrawn = status === 'WITHDRAWN';
     const isTerminal = isWithdrawn || status === 'REJECTED' || status === 'HIRED';
     // Withdraw button rendered ONLY on active applications:
     ${!isTerminal ? `<button id="adm-withdraw-btn" class="usr-btn usr-btn-danger">Withdraw Application</button>` : ''}
     ```
  3. Action prompt collects withdrawal reason and handles HTTP 409 / error gracefully.

### 2.2 Recruiter Portal Integration
* **Files**:
  - `src/main/resources/static/app/recruiter/applications/applications.api.js`
  - `src/main/resources/static/app/recruiter/application-details/application-details.api.js`
  - `src/main/resources/static/app/recruiter/application-details/application-details.js`
* **Features**:
  1. Exposes `updateStatus(id, status, reason, notes, expectedVersion)` transmitting structured payload.
  2. Renders dynamic timeline with historical progression, showing `toStatus`, `changedAt`, `changedBy`, and `actorRole`.
  3. Disables action buttons on applications already in terminal state.

