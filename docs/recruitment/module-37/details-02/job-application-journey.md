# Module 37: Job Discovery to Application Journey Verification

## 1. Journey Architecture & Workflow Stages

The candidate application journey connects public-facing job discovery with secure multi-tenant ATS tracking.

```
[ Candidate Job Search ]
         │
         ▼
[ Eligibility Check ] ──> `GET /api/applications/jobs/{jobId}/eligibility`
         │
         ├── Check active posting status & expiry
         ├── Verify cooldown period (if previously rejected)
         └── Ensure no concurrent active application for same job
         │
         ▼
[ Application Submission ] ──> `POST /api/v1/applications`
         │
         ├── Persist `JobApplication` with status = `APPLIED`
         ├── Upload / attach `ApplicationDocument` (Resume)
         ├── Snapshot candidate profile (Name, Email, Phone)
         └── Publish `APPLICATION_SUBMITTED` domain outbox event
         │
         ▼
[ Recruiter Ingress & ATS Stage Pipeline ]
```

---

## 2. Verification Evidence & Contracts

### 2.1 Candidate Eligibility Check
- Endpoint: `GET /api/applications/jobs/{jobId}/eligibility`
- Returned JSON:
  ```json
  {
    "eligible": true,
    "cooldownRemainingDays": 0,
    "hasExistingActiveApplication": false
  }
  ```

### 2.2 Application Submission
- Endpoint: `POST /api/v1/applications`
- Request Payload:
  ```json
  {
    "jobId": 101,
    "notes": "Experienced architect applying for Staff role",
    "resumeDocumentId": 501
  }
  ```
- Response Status: `201 Created` or `200 OK`
- Database Result: `JobApplication` created with:
  - `status = APPLIED`
  - `company_id = 1`
  - `user_id = <candidateId>`
  - `applied_date = CURRENT_DATE`

### 2.3 Idempotency & Duplicate Prevention
- Attempting to submit a second application while an existing application is active returns a validation rejection (`400 Bad Request` or `409 Conflict`), preventing duplicate candidate records and spam submissions.

