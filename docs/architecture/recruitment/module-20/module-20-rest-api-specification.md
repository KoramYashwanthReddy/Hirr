# Module 20 — REST API Specification

## 1. Overview & Authentication
All endpoints are rooted under `/api/recruitment/interviews` and `/api/v1/recruitment/interviews`.
Authentication is enforced via Bearer JWT.
Access control is restricted to recruitment staff:
`@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")`
Tenant identity is derived from the authenticated user's active `CompanyMember` record, with support for an optional `X-Company-Id` header for platform administrators.

---

## 2. API Endpoints

### 2.1 Interview Plans Management

#### `POST /api/recruitment/interviews/plans`
Creates a new interview plan in `DRAFT` status.
- **Request Body**:
```json
{
  "jobId": 12,
  "name": "Senior Full-Stack Engineer Hiring Loop",
  "description": "Standard 4-round technical and cultural interview plan"
}
```
- **Response**: `201 Created`
```json
{
  "success": true,
  "message": "Interview plan created successfully",
  "data": {
    "id": 1,
    "companyId": 100,
    "jobId": 12,
    "name": "Senior Full-Stack Engineer Hiring Loop",
    "description": "Standard 4-round technical and cultural interview plan",
    "status": "DRAFT",
    "createdByUserId": 50,
    "rounds": [],
    "createdAt": "2026-10-29T04:00:00",
    "updatedAt": "2026-10-29T04:00:00"
  }
}
```

#### `GET /api/recruitment/interviews/plans/{id}`
Retrieves a specific interview plan with all configured rounds.
- **Response**: `200 OK`

#### `GET /api/recruitment/interviews/plans`
Lists all interview plans for the active tenant. Optionally filterable by `?jobId={jobId}`.
- **Response**: `200 OK`

#### `POST /api/recruitment/interviews/plans/{id}/activate`
Activates the plan for candidate evaluation. Enforces precondition: at least 1 round must be configured.
- **Response**: `200 OK`

#### `POST /api/recruitment/interviews/plans/{id}/archive`
Archives an interview plan. Future edits and additions to this plan are prohibited.
- **Response**: `200 OK`

---

### 2.2 Interview Rounds Configuration

#### `POST /api/recruitment/interviews/plans/{id}/rounds`
Adds a new round to the interview plan.
- **Request Body**:
```json
{
  "roundName": "System Architecture & Design",
  "roundType": "SYSTEM_DESIGN",
  "sequenceOrder": 2,
  "expectedDurationMinutes": 60,
  "isRequired": true,
  "objective": "Assess microservices, event streaming, and fault tolerance design",
  "evaluationTemplateKey": "SYS_ARCH_V2"
}
```
- **Response**: `201 Created`

#### `PUT /api/recruitment/interviews/plans/{id}/rounds/{roundId}`
Updates an existing round's attributes.
- **Response**: `200 OK`

#### `DELETE /api/recruitment/interviews/plans/{id}/rounds/{roundId}`
Removes a round from a non-archived plan and automatically re-sequences remaining rounds.
- **Response**: `200 OK`

#### `PUT /api/recruitment/interviews/plans/{id}/rounds/reorder`
Reorders all rounds in a plan sequentially.
- **Request Body**:
```json
{
  "roundIds": [103, 101, 102]
}
```
- **Response**: `200 OK`

---

### 2.3 Application Interview Instance Planning

#### `POST /api/recruitment/interviews/applications/{applicationId}/plan-interview`
Instantiates a planned interview for an eligible candidate application.
- Preconditions: Application must exist, belong to tenant, and be in `SCREENING`, `SHORTLISTED`, or `INTERVIEW` stage. If in `SCREENING` or `SHORTLISTED`, triggers transition to `INTERVIEW` state via `ApplicationLifecycleEngine`.
- **Request Body**:
```json
{
  "planRoundId": 101,
  "scheduledAt": "2026-11-05T14:30:00",
  "durationMinutes": 60,
  "interviewType": "VIDEO",
  "meetingPlatform": "Google Meet",
  "meetingLink": "https://meet.google.com/xyz-uvwx-rst",
  "notes": "Candidate prefers camera on; screen sharing required"
}
```
- **Response**: `201 Created` with `InterviewResponse`.

---

### 2.4 Interviewer Assignment & Management

#### `POST /api/recruitment/interviews/{interviewId}/assign`
Assigns an eligible company interviewer to an interview.
- **Request Body**:
```json
{
  "interviewerId": 88,
  "role": "LEAD",
  "notes": "Primary technical evaluator"
}
```
- **Response**: `201 Created`
- Duplicate assignment check: 400 Bad Request / 409 Conflict if already assigned.

#### `PUT /api/recruitment/interviews/{interviewId}/reassign/{assignmentId}`
Reassigns an existing assignment to a new eligible interviewer with an audit reason.
- **Request Body**:
```json
{
  "newInterviewerId": 99,
  "reason": "Prior conflict with quarterly board meeting",
  "notes": "Handover brief sent"
}
```
- **Response**: `200 OK`

#### `DELETE /api/recruitment/interviews/{interviewId}/assignments/{assignmentId}`
Removes an assigned interviewer with optional query param `?reason=...`.
- **Response**: `200 OK`

#### `GET /api/recruitment/interviews/{interviewId}/assignments`
Retrieves all panel assignments for the specified interview.
- **Response**: `200 OK`

#### `GET /api/recruitment/interviews/eligible-interviewers`
Returns all active company members eligible to be assigned as interviewers.
- **Response**: `200 OK`

