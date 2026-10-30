# Module 17 — API Contract

## 1. Overview

The Screening, Qualification & Assessment engine is accessible via REST endpoints prefixed under `/api/recruitment/screening` (with `/api/v1/recruitment/screening` and `/api/recruiter/screening` aliases). All endpoints require authentication and authorization by an authorized company recruitment role (`RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN`, `SUPER_ADMIN`).

---

## 2. Endpoints Specification

### 2.1 Automated Application Qualification Evaluation
Triggers the deterministic evaluation engine for a candidate application.

- **Method**: `POST`
- **Path**: `/api/recruitment/screening/applications/{applicationId}/evaluate`
- **Aliases**: `/api/v1/recruitment/screening/applications/{applicationId}/evaluate`, `/api/recruitment/screening/evaluate/{applicationId}`
- **Security**: Authenticated Recruiter / Hiring Manager / Admin. Company boundary enforced.
- **Response**: `200 OK`
```json
{
  "success": true,
  "message": "Application qualification evaluated successfully",
  "data": {
    "applicationId": 1001,
    "jobId": 501,
    "companyId": 100,
    "criteriaVersion": 1,
    "evaluatedAt": "2026-10-29T03:20:00",
    "overallResult": "PASS",
    "totalScore": 88.50,
    "passingScore": 70.00,
    "isQualified": true,
    "passedCriteriaCount": 4,
    "failedCriteriaCount": 0,
    "needsReviewCount": 0,
    "incompleteCount": 0,
    "summary": "Candidate passed all screening criteria with score 88.50% (passing threshold: 70.00%).",
    "itemOutcomes": [
      {
        "criterionItemId": 1,
        "criterionName": "Years of Experience",
        "category": "EXPERIENCE",
        "ruleType": "NUMERIC_THRESHOLD",
        "isRequired": true,
        "weight": 30,
        "status": "PASS",
        "score": 5,
        "percentageScore": 100.0,
        "reasonCode": "EXPERIENCE_THRESHOLD_MET",
        "explanation": "Candidate has 7 years of experience, meeting the required threshold of 5 years.",
        "candidateValue": "7 years",
        "expectedValue": "5+ years",
        "missingData": false
      }
    ]
  }
}
```

---

### 2.2 Configure Job Screening Criteria
Configures or updates the versioned screening criteria rubric for a job posting.

- **Method**: `POST`
- **Path**: `/api/recruitment/screening/jobs/{jobId}/criteria`
- **Security**: Authenticated Recruiter / Company Admin.
- **Request Body (`ScreeningCriteriaDto`)**:
```json
{
  "title": "Senior Backend Rubric",
  "description": "Qualification rubric for distributed Java engineers",
  "minimumPassingScore": 75.0,
  "isWeighted": true,
  "items": [
    {
      "name": "Spring Boot",
      "category": "SKILL",
      "weight": 30,
      "minScore": 1,
      "maxScore": 5,
      "isRequired": true,
      "ruleType": "PASS_FAIL"
    },
    {
      "name": "Experience",
      "category": "EXPERIENCE",
      "weight": 30,
      "minScore": 5,
      "maxScore": 5,
      "isRequired": true,
      "ruleType": "NUMERIC_THRESHOLD"
    }
  ]
}
```
- **Response**: `200 OK` with created criteria details.

---

### 2.3 Submit Assessment Scorecard
Saves a draft, submits a finalized scorecard, or requests a second opinion.

- **Method**: `POST`
- **Path**: `/api/recruitment/screening/submit` (alias: `/api/recruitment/screening/assessments`)
- **Security**: Authenticated Recruiter / Hiring Manager.
- **Request Body (`ScreeningAssessmentSubmitRequest`)**:
```json
{
  "applicationId": 1001,
  "recommendation": "SHORTLIST",
  "summaryNotes": "Candidate demonstrated strong distributed architecture skills.",
  "isDraft": false,
  "requestSecondReview": false,
  "secondReviewerId": null,
  "items": [
    {
      "criterionItemId": 1,
      "score": 5,
      "passed": true,
      "notes": "Excellent Spring experience"
    }
  ]
}
```
- **Response**: `200 OK` with `ScreeningAssessmentDto`. Triggers Module 14 status transition if `SHORTLIST` or `REJECT`.

---

### 2.4 Get Application Screening Assessment
Retrieves the recorded screening assessment for an application.

- **Method**: `GET`
- **Path**: `/api/recruitment/screening/applications/{applicationId}`
- **Security**: Authenticated Recruiter / Hiring Manager.
- **Response**: `200 OK` with `ScreeningAssessmentDto`.

---

### 2.5 Recruiter Screening Queue
Lists applications in the screening queue.

- **Method**: `GET`
- **Path**: `/api/recruitment/screening/queue`
- **Query Params**: `page`, `size`, `status`, `reviewerId`
- **Response**: `200 OK` with `PageResponse<ScreeningAssessmentDto>`.

