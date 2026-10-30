# HirrApp Module 08 — Canonical Recruitment API Catalog

**Document Reference:** `docs/architecture/recruitment/module-08/module-08-canonical-recruitment-api-catalog.md`  
**Module ID:** Module 08  
**Module Name:** Recruitment API Contracts, Event Schemas & Frontend Integration Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal API Architect & Systems Integration Lead  

---

## 1. Catalog Overview & Design Standards

This catalog establishes the definitive, unified REST API contract for HirrApp's enterprise recruitment platform. It reconciles existing controllers, fixes defective legacy patterns, introduces missing subsystem contracts (Offers, Pre-Hire, Sanitized Candidate Portal), and ensures complete traceability to requirements (`REQ-FUNC-001` through `REQ-FUNC-030`).

### Universal Contract Rules
1. **URI Prefix:** All canonical recruitment APIs reside under `/api/v1/`.
2. **Standard Envelopes:** All responses return `ApiResponse<T>` or `ApiResponse<PageResponse<T>>`.
3. **Optimistic Locking:** Every state-modifying `PATCH`, `PUT`, or lifecycle `POST` must require or honor `expectedVersion`.
4. **Idempotency:** All creation endpoints (`POST /apply`, `/schedule`, `/offers`, etc.) mandate the `Idempotency-Key` HTTP header.
5. **Auditing & Correlation:** All requests receive or generate an `X-Correlation-Id` passed through execution threads and outbox events.

---

## 2. Subsystem 1: Application Lifecycle & Ingestion (`/api/v1/applications`)

### OP-APP-01: Submit Job Application
- **Method & Path:** `POST /api/v1/applications/jobs/{jobId}/apply`
- **Domain Ownership:** Application Ingestion & Lifecycle Domain
- **RBAC Roles:** `ROLE_CANDIDATE`, `ROLE_USER`
- **Idempotency Required:** YES (`Idempotency-Key: <UUID>`)
- **Request DTO:** `JobApplicationSubmitRequest`
  - `resumeUrl`: String, URL format, mandatory
  - `coverLetter`: String, max 4000 chars, optional
  - `screeningAnswers`: List of `QuestionAnswerDto`, optional
  - `consentGdpr`: Boolean, mandatory (`true`)
- **Response DTO:** `ApiResponse<JobApplicationResponse>` (HTTP 201 Created)
- **Validation Rules:** Job must be in `PUBLISHED` status; candidate must not have an active application for this job within the cooldown period (REC-001); candidate profile must meet minimum completeness.
- **Traceability:** `REQ-FUNC-001`, `REQ-FUNC-002`, `REC-001`
- **Frontend Consumer:** Candidate Job Details View (`/app/jobs/view.html`)

### OP-APP-02: Withdraw Application
- **Method & Path:** `POST /api/v1/applications/{id}/withdraw`
- **Domain Ownership:** Application Lifecycle Domain
- **RBAC Roles:** `ROLE_CANDIDATE` (owner), `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`
- **Request DTO:** `ApplicationWithdrawRequest`
  - `reasonCode`: Enum (`ACCEPTED_ANOTHER_OFFER`, `LOCATION_MISMATCH`, `SALARY_EXPECTATION`, `PERSONAL_REASONS`, `OTHER`), mandatory
  - `reasonDetails`: String, max 1000 chars, optional
- **Response DTO:** `ApiResponse<JobApplicationResponse>` (HTTP 200 OK)
- **Validation Rules:** Application must be in a non-terminal state (`SUBMITTED`, `SCREENING`, `INTERVIEWING`, `OFFER_PENDING`).
- **Traceability:** `REQ-FUNC-003`, `REC-002`
- **Frontend Consumer:** Candidate Applications Dashboard (`/app/user/my-applications.html`)

### OP-APP-03: Move Application Stage (Kanban Drag-and-Drop)
- **Method & Path:** `POST /api/v1/applications/pipeline/move`
- **Domain Ownership:** Recruitment Pipeline Domain
- **RBAC Roles:** `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_COMPANY_ADMIN`
- **Request DTO:** `MoveStageRequest`
  - `applicationId`: Long, mandatory
  - `toStage`: Enum `ApplicationStatus`, mandatory
  - `expectedVersion`: Long, mandatory (concurrency check)
  - `reason`: String, max 255 chars, optional
  - `notes`: String, max 2000 chars, optional
- **Response DTO:** `ApiResponse<JobApplicationResponse>` (HTTP 200 OK)
- **Status Codes:** `200 OK`, `400 Bad Request` (invalid transition), `409 Conflict` (version mismatch).
- **Traceability:** `REQ-FUNC-004`, `REQ-FUNC-005`
- **Frontend Consumer:** Recruiter Kanban Board (`/app/recruiter/pipeline/pipeline.html`)

### OP-APP-04: Assign Recruiter to Application
- **Method & Path:** `POST /api/v1/applications/{id}/assign`
- **Domain Ownership:** Recruitment Pipeline Domain
- **RBAC Roles:** `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`
- **Request DTO:** `AssignRecruiterRequest`
  - `recruiterUserId`: Long, mandatory
  - `notes`: String, optional
- **Response DTO:** `ApiResponse<JobApplicationResponse>` (HTTP 200 OK)
- **Traceability:** `REQ-FUNC-006`
- **Frontend Consumer:** Recruiter Pipeline / Application Details (`/app/recruiter/application-details/`)

---

## 3. Subsystem 2: Screening & Eligibility (`/api/v1/recruitment/screening`)

### OP-SCR-01: Configure Job Screening Criteria
- **Method & Path:** `POST /api/v1/recruitment/screening/jobs/{jobId}/criteria`
- **Domain Ownership:** Screening Subsystem
- **RBAC Roles:** `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_COMPANY_ADMIN`
- **Request DTO:** `ScreeningCriteriaDto`
  - `minimumExperienceYears`: Integer, min 0
  - `requiredSkills`: List of String
  - `preferredSkills`: List of String
  - `minPassingScore`: Integer, range 0..100
  - `knockoutQuestionIds`: List of Long
- **Response DTO:** `ApiResponse<ScreeningCriteriaDto>` (HTTP 200 OK)
- **Traceability:** `REQ-FUNC-007`
- **Frontend Consumer:** Recruiter Screening Setup (`/app/recruiter/screening/`)

### OP-SCR-02: Retrieve Screening Queue
- **Method & Path:** `GET /api/v1/recruitment/screening/queue`
- **Domain Ownership:** Screening Subsystem
- **RBAC Roles:** `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`
- **Query Parameters:** `jobId` (optional), `status` (optional), `page` (default 0), `size` (default 20)
- **Response DTO:** `ApiResponse<PageResponse<ScreeningAssessmentDto>>` (HTTP 200 OK)
- **Traceability:** `REQ-FUNC-008`
- **Frontend Consumer:** Recruiter Screening Workspace (`/app/recruiter/screening/index.html`)

### OP-SCR-03: Submit Screening Assessment
- **Method & Path:** `POST /api/v1/recruitment/screening/assessments`
- **Domain Ownership:** Screening Subsystem
- **RBAC Roles:** `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`
- **Request DTO:** `ScreeningAssessmentSubmitRequest`
  - `applicationId`: Long, mandatory
  - `passedKnockout`: Boolean, mandatory
  - `rubricScore`: Integer, 0..100
  - `decision`: Enum (`ADVANCE_TO_INTERVIEW`, `REJECT_KNOCKOUT`, `REJECT_QUALIFICATIONS`, `HOLD`)
  - `screeningNotes`: String, max 2000 chars
- **Response DTO:** `ApiResponse<ScreeningAssessmentDto>` (HTTP 201 Created)
- **Traceability:** `REQ-FUNC-009`
- **Frontend Consumer:** Screening Assessment Modal (`/app/recruiter/screening/`)

---

## 4. Subsystem 3: Interview Coordination & Scheduling (`/api/v1/interviews`)

### OP-INT-01: Schedule Interview Round
- **Method & Path:** `POST /api/v1/interviews`
- **Domain Ownership:** Interview & Scheduling Subsystem
- **RBAC Roles:** `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_COMPANY_ADMIN`
- **Idempotency Required:** YES (`Idempotency-Key`)
- **Request DTO:** `InterviewCreateRequest`
  - `applicationId`: Long, mandatory
  - `round`: Enum `InterviewRound` (`TECHNICAL_ROUND_1`, `TECHNICAL_ROUND_2`, `SYSTEM_DESIGN`, `BEHAVIORAL`, `EXECUTIVE`), mandatory
  - `interviewerUserIds`: List of Long (min 1, max 5)
  - `startTime`: ISO-8601 UTC Instant, mandatory
  - `endTime`: ISO-8601 UTC Instant, mandatory
  - `meetingType`: Enum (`GOOGLE_MEET`, `MICROSOFT_TEAMS`, `ZOOM`, `IN_PERSON`)
  - `locationOrUrl`: String, optional
- **Response DTO:** `ApiResponse<InterviewResponse>` (HTTP 201 Created)
- **Validation Rules:** Start time must be in future; interviewers must not have double-booking conflicts; candidate must be in `INTERVIEWING` stage.
- **Traceability:** `REQ-FUNC-010`, `REQ-FUNC-011`
- **Frontend Consumer:** Recruiter Interview Scheduling Modal (`/app/recruiter/interview-scheduling/`)

### OP-INT-02: Reschedule Interview Round
- **Method & Path:** `POST /api/v1/interviews/{id}/reschedule`
- **Domain Ownership:** Interview & Scheduling Subsystem
- **RBAC Roles:** `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`
- **Request DTO:** `InterviewRescheduleRequest`
  - `newStartTime`: ISO-8601 UTC Instant, mandatory
  - `newEndTime`: ISO-8601 UTC Instant, mandatory
  - `rescheduleReason`: String, max 500 chars, mandatory
- **Response DTO:** `ApiResponse<InterviewResponse>` (HTTP 200 OK)
- **Traceability:** `REQ-FUNC-012`
- **Frontend Consumer:** Recruiter & Interviewer Calendar View (`/app/recruiter/calendar/`)

### OP-INT-03: Cancel Interview Round
- **Method & Path:** `POST /api/v1/interviews/{id}/cancel`
- **Domain Ownership:** Interview & Scheduling Subsystem
- **RBAC Roles:** `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_COMPANY_ADMIN`
- **Request DTO:** `InterviewCancelRequest`
  - `cancellationReason`: String, max 500 chars, mandatory
  - `notifyCandidate`: Boolean, default true
- **Response DTO:** `ApiResponse<InterviewResponse>` (HTTP 200 OK)
- **Traceability:** `REQ-FUNC-013`
- **Frontend Consumer:** Recruiter Interview Details (`/app/recruiter/interview-details/`)

### OP-INT-04: Get Interviewer Assigned Rounds
- **Method & Path:** `GET /api/v1/interviewer/interviews`
- **Domain Ownership:** Interview Subsystem
- **RBAC Roles:** `ROLE_INTERVIEWER`, `ROLE_HIRING_MANAGER`, `ROLE_RECRUITER`
- **Query Parameters:** `filter` (`UPCOMING`, `PENDING_FEEDBACK`, `COMPLETED`), `page`, `size`
- **Response DTO:** `ApiResponse<PageResponse<InterviewResponse>>` (HTTP 200 OK)
- **Traceability:** `REQ-FUNC-014`
- **Frontend Consumer:** Interviewer Dashboard (`/app/interviewer/dashboard/index.html`)

---

## 5. Subsystem 4: Candidate Evaluation & Scorecards (`/api/v1/evaluations`)

### OP-EVAL-01: Auto-Save Scorecard Draft
- **Method & Path:** `PUT /api/v1/interviewer/evaluations/{interviewId}/draft`
- **Domain Ownership:** Candidate Evaluation Subsystem
- **RBAC Roles:** `ROLE_INTERVIEWER`
- **Request DTO:** `ScorecardDraftRequest`
  - `ratings`: Map<String, Integer> (e.g. `{"CODING": 4, "PROBLEM_SOLVING": 5}`)
  - `roughNotes`: String, max 10000 chars
- **Response DTO:** `ApiResponse<ScorecardDraftResponse>` (HTTP 200 OK)
- **Traceability:** `REQ-FUNC-015`
- **Frontend Consumer:** Interviewer Evaluation Form (`/app/interviewer/evaluation-form/`)

### OP-EVAL-02: Submit Final Interview Scorecard
- **Method & Path:** `POST /api/v1/interviews/{id}/evaluations`
- **Domain Ownership:** Candidate Evaluation Subsystem
- **RBAC Roles:** `ROLE_INTERVIEWER`, `ROLE_HIRING_MANAGER`
- **Request DTO:** `InterviewEvaluationRequest`
  - `interviewId`: Long, mandatory
  - `competencyRatings`: List of `CompetencyScoreDto` (1 to 5 scale), mandatory
  - `recommendation`: Enum (`STRONG_YES`, `YES`, `LEANING_YES`, `LEANING_NO`, `NO`, `STRONG_NO`), mandatory
  - `technicalFeedback`: String, mandatory, min 50 chars
  - `softSkillsFeedback`: String, optional
  - `redFlags`: String, optional
- **Response DTO:** `ApiResponse<InterviewEvaluationResponse>` (HTTP 201 Created)
- **Validation Rules:** Submitting user must be an assigned interviewer for this interview round; interview must not already be in `EVALUATED` state for this reviewer.
- **Traceability:** `REQ-FUNC-016`
- **Frontend Consumer:** Interviewer Scorecard Modal (`/app/interviewer/evaluation-form/`)

---

## 6. Subsystem 5: Hiring Collaboration & Decisions (`/api/v1/recruitment/decisions`)

### OP-DEC-01: Record Hiring Manager Recommendation
- **Method & Path:** `POST /api/v1/recruitment/decisions`
- **Domain Ownership:** Hiring Collaboration Subsystem
- **RBAC Roles:** `ROLE_HIRING_MANAGER`, `ROLE_RECRUITER`
- **Request DTO:** `HiringDecisionRequest`
  - `applicationId`: Long, mandatory
  - `decision`: Enum (`PROCEED_TO_OFFER`, `REJECT`, `PUT_ON_HOLD`)
  - `proposedLevel`: String, optional
  - `justification`: String, max 4000 chars, mandatory
  - `expectedVersion`: Long, mandatory
- **Response DTO:** `ApiResponse<HiringDecisionDto>` (HTTP 201 Created)
- **Validation Rules:** All required interview rounds must be completed with scorecards submitted; must trigger state engine without direct entity mutation.
- **Traceability:** `REQ-FUNC-017`, `REC-003`
- **Frontend Consumer:** Hiring Manager Decision Screen (`/app/hiring-manager/applications/`)

### OP-DEC-02: Approve Hiring Decision (Two-Person Rule)
- **Method & Path:** `POST /api/v1/recruitment/decisions/{id}/approve`
- **Domain Ownership:** Hiring Collaboration Subsystem
- **RBAC Roles:** `ROLE_COMPANY_ADMIN`, `ROLE_COMPANY_OWNER`, `ROLE_SUPER_ADMIN`
- **Request DTO:** `HiringApprovalRequest`
  - `approvalComments`: String, max 1000 chars
  - `proposedCompensationBandId`: Long, optional
- **Response DTO:** `ApiResponse<HiringDecisionDto>` (HTTP 200 OK)
- **Traceability:** `REQ-FUNC-018`
- **Frontend Consumer:** Company Admin Approvals Queue (`/app/admin/decisions/`)

---

## 7. Subsystem 6: Job Offers & Approvals (`/api/v1/offers`)

### OP-OFF-01: Generate Draft Offer Letter
- **Method & Path:** `POST /api/v1/offers`
- **Domain Ownership:** Offer Management Subsystem
- **RBAC Roles:** `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`
- **Idempotency Required:** YES
- **Request DTO:** `OfferCreateRequest`
  - `applicationId`: Long, mandatory
  - `baseSalary`: BigDecimal, mandatory (2 decimal places)
  - `currency`: String, ISO-4217 3-letter code (`USD`, `INR`, `EUR`, etc.)
  - `bonusAmount`: BigDecimal, optional
  - `equityUnits`: Integer, optional
  - `startDate`: ISO-8601 Date (`YYYY-MM-DD`), mandatory
  - `expiryDate`: ISO-8601 Date (`YYYY-MM-DD`), mandatory
  - `templateId`: Long, mandatory
- **Response DTO:** `ApiResponse<OfferDetailsResponse>` (HTTP 201 Created)
- **Validation Rules:** Application must have an `APPROVED` hiring decision; salary must fall within company requisition compensation boundaries.
- **Traceability:** `REQ-FUNC-019`, `REQ-FUNC-020`
- **Frontend Consumer:** Recruiter Offers Workspace (`/app/recruiter/offers/`)

### OP-OFF-02: Extend Offer to Candidate
- **Method & Path:** `POST /api/v1/offers/{id}/extend`
- **Domain Ownership:** Offer Management Subsystem
- **RBAC Roles:** `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`
- **Request DTO:** `OfferExtendRequest`
  - `candidateMessage`: String, optional
  - `ccEmails`: List of String, optional
- **Response DTO:** `ApiResponse<OfferDetailsResponse>` (HTTP 200 OK)
- **Validation Rules:** Offer must be in `APPROVED` status; triggers notification event.
- **Traceability:** `REQ-FUNC-021`
- **Frontend Consumer:** Recruiter Offer Extension Modal (`/app/recruiter/offer-details/`)

### OP-OFF-03: Candidate Accept or Decline Offer
- **Method & Path:** `POST /api/v1/candidate/offers/{id}/respond`
- **Domain Ownership:** Offer Management Subsystem
- **RBAC Roles:** `ROLE_CANDIDATE`
- **Request DTO:** `CandidateOfferResponseRequest`
  - `decision`: Enum (`ACCEPT`, `DECLINE`), mandatory
  - `candidateSignature`: String, mandatory if ACCEPT
  - `declineReason`: String, optional if DECLINE
- **Response DTO:** `ApiResponse<OfferDetailsResponse>` (HTTP 200 OK)
- **Traceability:** `REQ-FUNC-022`
- **Frontend Consumer:** Candidate Portal Offer Viewer (`/app/user/offers/`)

---

## 8. Subsystem 7: Pre-Hire Verification (`/api/v1/prehire`)

### OP-PRE-01: Initiate Pre-Hire Verification
- **Method & Path:** `POST /api/v1/prehire/cases`
- **Domain Ownership:** Pre-Hire & Verification Subsystem
- **RBAC Roles:** `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`
- **Request DTO:** `PreHireCaseCreateRequest`
  - `offerId`: Long, mandatory
  - `checksRequired`: List of Enum (`IDENTITY`, `CRIMINAL_BACKGROUND`, `EMPLOYMENT_HISTORY`, `EDUCATION_DEGREE`)
  - `vendorCode`: String (`INTERNAL`, `CHECKR`, `FIRST_ADVANTAGE`)
- **Response DTO:** `ApiResponse<PreHireCaseResponse>` (HTTP 201 Created)
- **Traceability:** `REQ-FUNC-023`
- **Frontend Consumer:** Recruiter Pre-Hire Manager (`/app/recruiter/prehire/`)

### OP-PRE-02: Complete Pre-Hire Check & Clear Candidate
- **Method & Path:** `POST /api/v1/prehire/cases/{id}/clear`
- **Domain Ownership:** Pre-Hire Subsystem
- **RBAC Roles:** `ROLE_COMPANY_ADMIN`
- **Request DTO:** `PreHireClearRequest`
  - `verificationNotes`: String, mandatory
  - `adverseActionNoticeSent`: Boolean
- **Response DTO:** `ApiResponse<PreHireCaseResponse>` (HTTP 200 OK)
- **Traceability:** `REQ-FUNC-024`
- **Frontend Consumer:** Recruiter Verification Screen (`/app/recruiter/prehire/`)

---

## 9. Subsystem 8: Recruitment Tasks & SLA (`/api/v1/recruitment/tasks`)

### OP-TSK-01: Dispatch Recruitment Task
- **Method & Path:** `POST /api/v1/recruitment/tasks/assign`
- **Domain Ownership:** Recruitment Tasks & SLA Subsystem
- **RBAC Roles:** `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_COMPANY_ADMIN`
- **Request DTO:** `RecruitmentTaskAssignmentDto`
  - `assignedToUserId`: Long, mandatory
  - `applicationId`: Long, optional
  - `taskType`: Enum (`RESUME_SCREENING`, `SCORECARD_COMPLETION`, `OFFER_DRAFTING`, `BACKGROUND_CHECK_REVIEW`), mandatory
  - `dueAt`: ISO-8601 UTC Instant, mandatory
- **Response DTO:** `ApiResponse<RecruitmentTaskAssignmentDto>` (HTTP 201 Created)
- **Traceability:** `REQ-FUNC-025`
- **Frontend Consumer:** Recruiter Tasks Dashboard (`/app/recruiter/tasks/`)

### OP-TSK-02: Complete Task
- **Method & Path:** `PATCH /api/v1/recruitment/tasks/{id}/status`
- **Domain Ownership:** Recruitment Tasks Subsystem
- **RBAC Roles:** `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_INTERVIEWER`
- **Request DTO:** `TaskStatusUpdateRequest`
  - `status`: Enum `TaskAssignmentStatus` (`IN_PROGRESS`, `COMPLETED`, `CANCELLED`), mandatory
  - `completionNotes`: String, optional
- **Response DTO:** `ApiResponse<RecruitmentTaskAssignmentDto>` (HTTP 200 OK)
- **Traceability:** `REQ-FUNC-026`
- **Frontend Consumer:** Interviewer & Recruiter Topbar Task Widget (`/app/recruiter/topbar/`)

---

## 10. Subsystem 9: Recruitment Analytics & Pipeline Metrics (`/api/v1/analytics/recruitment`)

### OP-ANL-01: Retrieve Recruitment Pipeline Funnel Metrics
- **Method & Path:** `GET /api/v1/analytics/recruitment/funnel`
- **Domain Ownership:** Recruitment Analytics Subsystem
- **RBAC Roles:** `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_COMPANY_ADMIN`
- **Query Parameters:** `jobId` (optional), `dateFrom` (ISO-8601 Date), `dateTo` (ISO-8601 Date)
- **Response DTO:** `ApiResponse<RecruitmentFunnelMetricsDto>` (HTTP 200 OK)
- **Traceability:** `REQ-FUNC-027`
- **Frontend Consumer:** Recruiter Analytics Page (`/app/recruiter/analytics/`)

### OP-ANL-02: Retrieve Time-to-Hire and SLA Bottlenecks
- **Method & Path:** `GET /api/v1/analytics/recruitment/sla-bottlenecks`
- **Domain Ownership:** Recruitment Analytics Subsystem
- **RBAC Roles:** `ROLE_COMPANY_ADMIN`, `ROLE_HIRING_MANAGER`
- **Query Parameters:** `dateFrom`, `dateTo`
- **Response DTO:** `ApiResponse<RecruitmentSlaBottleneckDto>` (HTTP 200 OK)
- **Traceability:** `REQ-FUNC-028`
- **Frontend Consumer:** Hiring Manager Dashboard (`/app/hiring-manager/dashboard/`)

---

## 11. Subsystem 10: Sanitized Candidate Portal (`/api/v1/candidate/applications`)

### OP-CND-01: Get My Application History (Candidate Sanitized View)
- **Method & Path:** `GET /api/v1/candidate/applications`
- **Domain Ownership:** Candidate Portal Subsystem
- **RBAC Roles:** `ROLE_CANDIDATE`, `ROLE_USER`
- **Query Parameters:** `page` (default 0), `size` (default 10)
- **Response DTO:** `ApiResponse<PageResponse<CandidateApplicationSummaryDto>>` (HTTP 200 OK)
- **Sanitization Guarantee:** Omits internal recruiter notes, interviewer identities, individual scorecard scores, and rejection categories. Shows user-facing stage (`Applied`, `In Review`, `Interviews in Progress`, `Offer`, `Archived`).
- **Traceability:** `REQ-FUNC-029`, `REC-008`
- **Frontend Consumer:** Candidate Application Portal (`/app/user/my-applications.html`)

### OP-CND-02: Get Detailed Application Status & Next Steps
- **Method & Path:** `GET /api/v1/candidate/applications/{id}`
- **Domain Ownership:** Candidate Portal Subsystem
- **RBAC Roles:** `ROLE_CANDIDATE` (owner only)
- **Response DTO:** `ApiResponse<CandidateApplicationDetailDto>` (HTTP 200 OK)
- **Traceability:** `REQ-FUNC-030`
- **Frontend Consumer:** Candidate Application Tracker (`/app/user/application-status.html`)

---

**Next Artifact:** `module-08-api-request-response-and-error-contracts.md`

