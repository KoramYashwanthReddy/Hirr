# REST API Contracts — Module 48 Application Transparency

## 1. Candidate Transparency Endpoints

### `GET /api/v1/applications/{applicationId}/transparency`
Retrieves comprehensive transparent summary for candidate's application.

**Authorization**: Authenticated candidate owner (`application.userId` or `candidateEmailSnapshot`) or authorized recruiter.

**Response `200 OK`**:
```json
{
  "success": true,
  "message": "Application transparency details retrieved successfully",
  "data": {
    "applicationId": 361,
    "jobId": 50,
    "jobTitle": "Senior Backend Engineer",
    "companyName": "Enterprise Cloud Corp",
    "companyId": 10,
    "canonicalStatus": "SCREENING",
    "statusTitle": "Under Active Qualification Review",
    "statusExplanation": "The recruiting and talent team is reviewing your resume, experience, and submission answers against role prerequisites.",
    "expectedNextStep": "Screening feedback will determine if you advance to interview loops.",
    "activeCommitment": {
      "id": 12,
      "applicationId": 361,
      "companyId": 10,
      "commitmentType": "APPLICATION_SCREENING",
      "commitmentTypeDisplayName": "Application Screening",
      "expectedResponseDate": "2026-11-04T17:00:00Z",
      "status": "UPCOMING",
      "computedStatus": "UPCOMING",
      "isOverdue": false,
      "candidateExplanation": "Our engineering talent team will review your qualifications and provide an update by Wednesday.",
      "revisionReason": null,
      "previousExpectedDate": null,
      "revisionCount": 0,
      "metAt": null,
      "createdAt": "2026-10-29T10:00:00Z",
      "updatedAt": "2026-10-29T10:00:00Z"
    },
    "commitmentHistory": [...],
    "timeline": [
      {
        "eventId": "APP_SUBMITTED_361",
        "timestamp": "2026-10-28T18:51:19Z",
        "eventType": "APPLICATION_SUBMITTED",
        "title": "Application Submitted",
        "description": "Application successfully submitted and entered recruitment queue.",
        "badgeType": "primary"
      },
      {
        "eventId": "STATUS_104",
        "timestamp": "2026-10-29T09:15:00Z",
        "eventType": "SCREENING_STARTED",
        "title": "Qualification Screening Commenced",
        "description": "Application moved to active candidate screening.",
        "badgeType": "neutral"
      }
    ],
    "permittedActions": {
      "canWithdraw": true,
      "canViewInterviews": false,
      "canViewOffer": false,
      "canDownloadResume": true
    },
    "appliedDate": "2026-10-28",
    "location": "San Francisco, CA / Remote",
    "employmentType": "FULL_TIME",
    "salary": 165000.00,
    "formattedSalary": "$165000",
    "resumeDocumentId": 3,
    "formAnswers": {
      "work_authorization": "Yes",
      "years_of_experience": "5"
    },
    "terminal": false
  }
}
```

---

## 2. Recruiter Commitment Management Endpoints

### `POST /api/v1/recruiter/applications/{applicationId}/commitments`
**Authorization**: `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN` within company tenant.

**Request Body**:
```json
{
  "commitmentType": "APPLICATION_SCREENING",
  "expectedResponseDate": "2026-11-04T17:00:00Z",
  "candidateExplanation": "Our engineering talent team will review your qualifications and provide an update by Wednesday."
}
```

### `PUT /api/v1/recruiter/commitments/{commitmentId}/revise`
**Request Body**:
```json
{
  "newExpectedResponseDate": "2026-11-08T17:00:00Z",
  "revisionReason": "Key hiring manager on business travel",
  "candidateExplanation": "Hiring manager travel delay; review rescheduled to Friday."
}
```

### `POST /api/v1/recruiter/commitments/{commitmentId}/fulfill`
Marks commitment status `MET` and stamps `metAt = now()`.

### `POST /api/v1/recruiter/commitments/{commitmentId}/cancel`
**Request Body**:
```json
{
  "reason": "Position placed on temporary hiring hold"
}
```

