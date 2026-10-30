# HirrApp Module 13 — Application API Contract Specification

## 1. Overview & Base Routing

Module 13 establishes the canonical REST API contracts for job application submissions, duplicate detection pre-checks, idempotency replays, and status evaluations. In alignment with HirrApp API Governance, all endpoints support dual prefix routing (`/api/v1/applications` primary, `/api/applications` compatibility legacy alias).

---

## 2. API Endpoints

### 2.1 Check Application Eligibility (Pre-flight Inspection)
- **Method & Path**: `GET /api/v1/applications/jobs/{jobId}/eligibility`
- **Aliases**: `GET /api/applications/jobs/{jobId}/eligibility`, `GET /api/jobs/{id}/eligibility`
- **Authorization**: `ROLE_USER` / `ROLE_CANDIDATE` (Authenticated)
- **Summary**: Pre-flight evaluation of candidate eligibility to apply for a specified job listing.

#### Request Headers
| Header | Type | Required | Description |
| :--- | :--- | :--- | :--- |
| `Authorization` | String | Yes | `Bearer <JWT_TOKEN>` |

#### Response 200 OK — Candidate Eligible
```json
{
  "success": true,
  "message": "Application eligibility retrieved successfully",
  "data": {
    "jobId": 501,
    "eligible": true,
    "reason": "Eligible to apply",
    "canReapply": true,
    "hasActiveApplication": false,
    "cooldownActive": false,
    "requireResume": true,
    "candidateHasResume": true,
    "candidatePrimaryResumeId": 301
  }
}
```

#### Response 200 OK — Active Application Conflict
```json
{
  "success": true,
  "message": "Application eligibility retrieved successfully",
  "data": {
    "jobId": 501,
    "eligible": false,
    "reason": "You currently have an active application for this job (Senior Backend Engineer) in status SCREENING.",
    "canReapply": false,
    "hasActiveApplication": true,
    "existingApplicationId": 888,
    "existingApplicationStatus": "SCREENING",
    "cooldownActive": false
  }
}
```

#### Response 200 OK — 90-Day Cooldown Active
```json
{
  "success": true,
  "message": "Application eligibility retrieved successfully",
  "data": {
    "jobId": 501,
    "eligible": false,
    "reason": "Reapplication policy: You cannot reapply until the 90-day cooldown period expires. You may reapply on 2026-12-13 (45 days remaining).",
    "canReapply": false,
    "hasActiveApplication": false,
    "existingApplicationId": 777,
    "existingApplicationStatus": "REJECTED",
    "cooldownActive": true,
    "cooldownRemainingDays": 45,
    "cooldownExpiresAt": "2026-12-13"
  }
}
```

---

### 2.2 Submit Job Application
- **Method & Path**: `POST /api/v1/applications/jobs/{jobId}/apply`
- **Aliases**: `POST /api/applications/jobs/{jobId}/apply`, `POST /api/jobs/{id}/apply`
- **Authorization**: `ROLE_USER` / `ROLE_CANDIDATE` (Authenticated)
- **Summary**: Creates and commits an official job application submission.

#### Request Headers
| Header | Type | Required | Description |
| :--- | :--- | :--- | :--- |
| `Authorization` | String | Yes | `Bearer <JWT_TOKEN>` |
| `Idempotency-Key` | String | Optional | Unique client submission key (UUID / timestamp token) |

#### Request Body (`JobApplicationSubmissionRequest`)
```json
{
  "resumeDocumentId": 301,
  "formVersionId": 12,
  "formAnswers": {
    "years_of_experience": "6",
    "notice_period": "30_DAYS",
    "visa_sponsorship_required": false
  },
  "coverLetter": "Excited to contribute to HirrApp platform scaling.",
  "notes": "Available for interviews on weekdays after 2 PM EST."
}
```

#### Response 201 Created — Successful Submission
```json
{
  "success": true,
  "message": "Application submitted successfully",
  "data": {
    "id": 901,
    "jobId": 501,
    "companyId": 201,
    "companyName": "Acme Corp",
    "jobTitle": "Senior Backend Engineer",
    "applicantName": "Jane Candidate",
    "applicantEmail": "candidate@example.com",
    "location": "New York, NY",
    "status": "APPLIED",
    "stage": "Applied",
    "appliedDate": "2026-10-29",
    "resumeDocumentId": 301,
    "resumeDownloadUrl": "/api/v1/candidates/me/resumes/301/download",
    "formVersionId": 12,
    "formAnswers": {
      "years_of_experience": "6",
      "notice_period": "30_DAYS",
      "visa_sponsorship_required": false,
      "candidate_email": "candidate@example.com",
      "full_name": "Jane Candidate",
      "candidate_phone": "+1-555-0199",
      "resume_doc": "RESUME_ATTACHMENT_301"
    },
    "version": 1,
    "createdAt": "2026-10-29T02:04:28",
    "updatedAt": "2026-10-29T02:04:28"
  }
}
```

#### Response 409 Conflict — Duplicate Active Application
```json
{
  "status": 409,
  "error": "Conflict",
  "errorCode": "DUPLICATE_RESOURCE",
  "message": "You have already submitted an active application for this job (Senior Backend Engineer). Application ID: 888, Status: SCREENING",
  "path": "/api/v1/applications/jobs/501/apply"
}
```

#### Response 409 Conflict — 90-Day Cooldown Policy
```json
{
  "status": 409,
  "error": "Conflict",
  "errorCode": "DUPLICATE_RESOURCE",
  "message": "Reapplication policy: You cannot reapply for this job until the 90-day cooldown period expires. You may reapply on 2026-12-28 (60 days remaining).",
  "path": "/api/v1/applications/jobs/501/apply"
}
```

#### Response 409 Conflict — Idempotency Payload Mutation
```json
{
  "status": 409,
  "error": "Conflict",
  "errorCode": "IDEMPOTENCY_CONFLICT",
  "message": "This Idempotency-Key has already been used with a different application request.",
  "path": "/api/v1/applications/jobs/501/apply"
}
```

---

### 2.3 Withdraw Job Application
- **Method & Path**: `POST /api/v1/applications/{id}/withdraw`
- **Aliases**: `POST /api/applications/{id}/withdraw`
- **Authorization**: `ROLE_USER` / `ROLE_CANDIDATE` (Authenticated Application Owner)
- **Summary**: Transition an active application to `WITHDRAWN`. Once withdrawn, the candidate becomes immediately eligible to reapply without cooldown penalties.

#### Request Body (`ApplicationWithdrawalRequest`)
```json
{
  "reason": "Accepted another offer"
}
```

#### Response 200 OK
```json
{
  "success": true,
  "message": "Application withdrawn successfully",
  "data": {
    "id": 901,
    "status": "WITHDRAWN",
    "withdrawnAt": "2026-10-29T02:09:14"
  }
}
```

