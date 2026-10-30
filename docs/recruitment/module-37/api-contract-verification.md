# Module 37: API Contract Verification Report

## 1. Executive Summary

This report documents the empirical verification of REST API contracts between the HirrApp frontend client layer (vanilla JavaScript `*.api.js` adapters) and the Spring Boot backend REST endpoints (`@RestController`).

Verification confirms that endpoint routes, HTTP request methods, query parameters, path variables, JSON schemas, authentication headers, and HTTP status codes adhere strictly to enterprise production standards.

---

## 2. API Contract Verification by Domain

### 2.1 Recruitment Analytics & Dashboard
- **Adapter:** `src/main/resources/static/app/recruiter/analytics/analytics.api.js`
- **Backend Controller:** `RecruitmentAnalyticsController.java`
- **Endpoint:** `GET /api/recruiter/analytics`
  - **Query Params:** `period` (`30d`, `60d`, `90d`, `12m`), `companyId` (optional, validated against token).
  - **Headers:** `Authorization: Bearer <JWT>`, `X-Company-Id: <ID>`.
  - **Response Payload:** `RecruitmentAnalyticsSummaryDto` containing `period`, `companyId`, `generatedAt`, `activeJobsCount`, `totalApplications`, `interviewsScheduled`, `offersExtended`, `offersAccepted`, `hireRatePercentage`.
  - **Verified Behavior:** HTTP 200 returned for authorized company recruiter. HTTP 403 returned if querying a mismatched company ID.

### 2.2 Candidate Screening & Assessment
- **Adapter:** `src/main/resources/static/app/recruiter/screening/screening.api.js`
- **Backend Controller:** `ScreeningWorkflowController.java`
- **Endpoint:** `GET /api/recruitment/screening/queue`
  - **Query Params:** `jobId` (optional), `status` (optional), `page`, `size`.
  - **Response:** `ApiResponse<Page<ScreeningAssessmentDto>>`.
- **Endpoint:** `POST /api/recruitment/screening/submit`
  - **Request Body:** `ApplicationScreeningRequest` (`applicationId`, `jobId`, `criteriaVersion`, `percentageScore`, `passedRequiredCriteria`, `recommendation`, `itemAssessments`).
  - **Verified Behavior:** Disqualifies applicants failing required criteria regardless of aggregate percentage score. Dispatches outbox event.

### 2.3 Hiring Decisions & Approvals
- **Adapter:** `src/main/resources/static/app/recruiter/hiring-decisions.api.js`
- **Backend Controller:** `HiringCollaborationController.java`
- **Endpoint:** `GET /api/v1/recruitment/decisions/eligibility?applicationId={id}`
  - **Response:** `ApiResponse<DecisionEligibilityDto>` indicating evaluation completion status and blockers.
- **Endpoint:** `POST /api/v1/recruitment/decisions`
  - **Request Body:** `HiringDecisionCreateRequest` (`applicationId`, `decision`: `HIRE`|`NO_HIRE`|`HOLD`, `rationale`, `proposedCompensation`).
- **Endpoint:** `POST /api/v1/recruitment/decisions/{id}/approve`
  - **Verified Behavior:** Restricted to `COMPANY_OWNER` and `COMPANY_ADMIN`. Transitions status to `APPROVED`, unlocking offer creation.

### 2.4 Offer Creation, Delivery & Acceptance
- **Adapters:** `job-offers.api.js`, `offer-delivery.api.js`, `candidate-offers.api.js`
- **Backend Controllers:** `JobOfferController.java`, `RecruiterOfferDeliveryController.java`, `CandidateOfferController.java`
- **Recruiter Dispatch:** `POST /api/v1/recruitment/offers/{id}/deliver`
  - **Response:** `ApiResponse<JobOfferResponse>` with status `EXTENDED`.
- **Candidate Retrieval:** `GET /api/v1/candidate/offers`
  - **Response:** `ApiResponse<Page<CandidateOfferSummaryDto>>`.
- **Candidate Action:** `POST /api/v1/candidate/offers/{id}/accept`
  - **Request Body:** `{"accepted": true, "termsAcknowledged": true}`.
  - **Verified Behavior:** Moves offer to `ACCEPTED`, automatically triggers `ApplicationLifecycleEngineImpl` transitioning application to `HIRED`, and kicks off pre-hire workflow.

### 2.5 Pre-Hire Verification & Confirmation
- **Adapters:** `pre-hire-verification.api.js`, `candidate-pre-hire.api.js`
- **Backend Controllers:** `RecruiterPreHireVerificationController.java`, `CandidatePreHireController.java`
- **Candidate Submission:** `POST /api/v1/candidate/pre-hire/cases/{caseId}/submit-evidence`
- **Recruiter Confirmation:** `POST /api/v1/recruitment/pre-hire/workflows/{id}/confirm-hiring`
  - **Verified Behavior:** Requires all mandatory verification cases to be either `VERIFIED` or explicitly `WAIVED` by an authorized admin.

---

## 3. Standardized Error Handling Verification

All endpoints conform to standardized JSON error payloads:

```json
{
  "success": false,
  "message": "Human-readable description of error or rejection reason",
  "data": null,
  "timestamp": "2026-10-29T15:20:00Z"
}
```

- **HTTP 400 Bad Request:** Field validation failure, missing required body properties, malformed dates.
- **HTTP 401 Unauthorized:** Missing or expired JWT bearer token, invalid signature.
- **HTTP 403 Forbidden:** Insufficient role privileges, cross-tenant resource access attempt.
- **HTTP 404 Not Found:** Entity ID does not exist within the tenant workspace.
- **HTTP 409 Conflict:** Concurrent update collision, duplicate resource submission, idempotent rejection.

