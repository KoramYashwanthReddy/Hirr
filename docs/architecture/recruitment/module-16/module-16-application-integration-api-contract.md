# Module 16 — Application Integration API Contract

## 1. Overview

The integration between the canonical Job domain and the Application Ingestion engine is governed by strict REST contracts. These contracts guarantee that candidates, recruiters, and hiring managers have unambiguous, typed interfaces for pre-flight eligibility checks, job retrieval, and application submissions.

---

## 2. API Endpoints

### 2.1 Candidate Eligibility Pre-flight Check

Evaluates whether the currently authenticated candidate (or an unauthenticated candidate specifying their email address) is eligible to apply for a specified job.

- **Method**: `GET`
- **Path**: `/api/v1/applications/jobs/{jobId}/eligibility`
- **Query Parameters**:
  - `email` (optional, string): Email of the candidate. If omitted, resolved from the authenticated JWT principal.
- **Security**: Publicly accessible or Authenticated Candidate (`ROLE_USER`).
- **Response Status Codes**:
  - `200 OK`: Eligibility evaluation complete (see payload below).
  - `404 NOT FOUND`: Job posting does not exist in canonical `jobs` table.

#### Response Payload (`ApplicationEligibilityResponse`):
```json
{
  "jobId": 501,
  "eligible": true,
  "reason": "Candidate is eligible to apply for this job posting",
  "reasonCodes": [],
  "messages": [],
  "canReapply": true,
  "hasActiveApplication": false,
  "cooldownActive": false,
  "cooldownDaysRemaining": null,
  "cooldownExpiresAt": null,
  "candidateHasResume": true,
  "checkedAt": "2026-10-29T03:15:00",
  "requirements": [
    "Complete job-specific screening questions"
  ],
  "hasDynamicForm": true,
  "formVersionId": 105
}
```

#### Ineligible Response Example (Reapplication Cooldown):
```json
{
  "jobId": 501,
  "eligible": false,
  "reason": "A 90-day cooldown period applies to reapplications for this job posting. You may reapply in 45 days.",
  "reasonCodes": [
    "REAPPLICATION_COOLDOWN_ACTIVE"
  ],
  "messages": [
    "A 90-day cooldown period applies to reapplications for this job posting. You may reapply in 45 days."
  ],
  "canReapply": false,
  "hasActiveApplication": false,
  "cooldownActive": true,
  "cooldownDaysRemaining": 45,
  "cooldownExpiresAt": "2026-12-13",
  "candidateHasResume": true,
  "checkedAt": "2026-10-29T03:15:00",
  "requirements": [],
  "hasDynamicForm": false,
  "formVersionId": null
}
```

---

### 2.2 Public Job Retrieval (Candidate View)

Candidate view endpoint strictly enforcing public visibility rules (published, active, approved, within valid publication window).

- **Method**: `GET`
- **Path**: `/api/v1/jobs/public/{id}`
- **Security**: Public (Permit All).
- **Response**:
  - `200 OK`: Job details if publicly accessible.
  - `404 NOT FOUND`: If job is in `DRAFT`, `PAUSED`, `CLOSED`, expired, or scheduled in future.

---

### 2.3 Application Submission (with Authoritative TOCTOU Revalidation)

Submits an application for the job posting. Server-side logic re-runs `JobEligibilityEngine.evaluateEligibility` before persisting the application.

- **Method**: `POST`
- **Path**: `/api/v1/applications/jobs/{jobId}/apply`
- **Security**: Authenticated Candidate (`ROLE_USER` or `ROLE_CANDIDATE`).
- **Request Body (`JobApplicationRequest`)**:
```json
{
  "jobId": 501,
  "coverLetter": "I am passionate about building distributed backend systems...",
  "resumeId": 201,
  "formVersionId": 105,
  "dynamicFormAnswers": {
    "years_exp": 6,
    "work_auth": "Citizen",
    "notice_period": "30 days"
  }
}
```
- **Response Status Codes**:
  - `201 CREATED`: Application successfully accepted and persisted.
  - `400 BAD REQUEST`: Missing required fields (e.g. required resume, incomplete dynamic form answers, past deadline).
  - `404 NOT FOUND`: Job does not exist or candidate profile not found.
  - `409 CONFLICT`: Duplicate application exists or cooldown active (`ApplicationDuplicateException`).

