# HirrApp Module 49 — API Contracts & Endpoints

## 1. REST Endpoint Specifications

All endpoints are hosted under `/api/v1/recruiter/fair-hiring` and secured with Spring Security (`@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'ADMIN')")`).

### 1.1 `GET /api/v1/recruiter/fair-hiring/jobs/{jobId}/config`
Retrieves effective Fair Hiring configuration for a job requisition.

* **Response (HTTP 200):**
```json
{
  "success": true,
  "message": "Fair Hiring configuration retrieved successfully",
  "data": {
    "id": 1,
    "jobId": 201,
    "companyId": 10,
    "enabled": true,
    "maskedStages": ["APPLIED", "SCREENING", "SHORTLISTED"],
    "maskedFields": ["NAME", "PHOTO", "EMAIL", "PHONE", "LOCATION", "RESUME_DIRECT_DOWNLOAD"],
    "unmaskedRoles": ["ROLE_COMPANY_ADMIN", "ROLE_SUPER_ADMIN"],
    "evaluationRequiredBeforeReveal": true,
    "revealPermittedStages": ["INTERVIEW", "OFFER", "HIRED"],
    "requireStructuredCriteria": true,
    "version": 0,
    "updatedAt": "2026-10-29T21:45:00Z"
  }
}
```

---

### 1.2 `PUT /api/v1/recruiter/fair-hiring/jobs/{jobId}/config`
Updates bias guardrails and masking policies for a job requisition.

* **Request Body:**
```json
{
  "enabled": true,
  "maskedStages": ["APPLIED", "SCREENING"],
  "maskedFields": ["NAME", "EMAIL", "PHONE", "LOCATION"],
  "unmaskedRoles": ["ROLE_COMPANY_ADMIN"],
  "evaluationRequiredBeforeReveal": true,
  "revealPermittedStages": ["INTERVIEW", "OFFER", "HIRED"],
  "requireStructuredCriteria": true
}
```
* **Response (HTTP 200):** Updated `FairHiringConfigDto`.

---

### 1.3 `POST /api/v1/recruiter/fair-hiring/applications/{applicationId}/reveal`
Reveals candidate identity when authorized stage and evaluation preconditions are satisfied.

* **Request Body:**
```json
{
  "reason": "Candidate passed technical screening scorecard; unmasking for panel loop scheduling",
  "revealedFields": "ALL"
}
```
* **Response (HTTP 200):**
```json
{
  "success": true,
  "message": "Candidate information revealed successfully",
  "data": {
    "id": 901,
    "applicationId": 101,
    "companyId": 10,
    "revealedByUserId": 20,
    "revealedByEmail": "recruiter@acme.com",
    "revealedAtStage": "INTERVIEW",
    "reason": "Candidate passed technical screening scorecard; unmasking for panel loop scheduling",
    "revealedFields": "ALL",
    "revealedAt": "2026-10-29T21:55:00Z"
  }
}
```

---

### 1.4 `GET /api/v1/recruiter/fair-hiring/applications/{applicationId}/status`
Returns real-time Fair Hiring metadata and reveal eligibility for recruiter review drawers.

* **Response (HTTP 200):**
```json
{
  "success": true,
  "message": "Fair Hiring application status retrieved successfully",
  "data": {
    "applicationId": 101,
    "blindScreeningActive": true,
    "currentStage": "SCREENING",
    "candidateRevealed": false,
    "evaluationCompleted": false,
    "canReveal": false,
    "revealRestrictedReason": "Reveal not allowed in stage 'SCREENING'. Permitted: [INTERVIEW, OFFER, HIRED]",
    "maskedFields": ["NAME", "PHOTO", "EMAIL", "PHONE", "LOCATION", "RESUME_DIRECT_DOWNLOAD"],
    "revealPermittedStages": ["INTERVIEW", "OFFER", "HIRED"]
  }
}
```

---

### 1.5 `GET /api/v1/recruiter/fair-hiring/applications/{applicationId}/reveal-history`
Returns immutable historical reveal events for a candidate application.

---

### 1.6 `GET /api/v1/recruiter/fair-hiring/jobs/{jobId}/audit-logs`
Returns chronological audit events for Fair Hiring actions on the target job requisition.
