# Module 37: Frontend-to-Backend API Contract Matrix

## 1. Contract Alignment Overview

This matrix establishes the comprehensive mapping between all frontend JavaScript feature adapters and their corresponding Spring Boot REST endpoints. Every entry records the HTTP method, URL pattern, authentication/authorization requirements, payload expectations, and returned response structures.

---

## 2. API Contract Specification Table

| Frontend Feature Client | JavaScript Method | HTTP Method | Endpoint URL | Required Roles / Auth | Request Payload / Params | Response Structure | Status Code |
|-------------------------|-------------------|-------------|--------------|-----------------------|--------------------------|-------------------|-------------|
| **Analytics** (`analytics.api.js`) | `getSummary(period)` | `GET` | `/api/recruiter/analytics` | `RECRUITER`, `COMPANY_ADMIN`, `COMPANY_OWNER` | Query: `period` (e.g. 30d, 90d), `companyId` | `RecruitmentAnalyticsSummaryDto` | `200 OK` |
| | `getFunnel(filters)` | `GET` | `/api/v1/recruitment/analytics/funnel` | Recruiter/Admin | Query: `jobId`, `startDate`, `endDate` | `ApiResponse<RecruitmentFunnelAnalyticsDto>` | `200 OK` |
| | `getOffers(filters)` | `GET` | `/api/v1/recruitment/analytics/offers` | Recruiter/Admin | Query: `startDate`, `endDate` | `ApiResponse<RecruitmentOfferAnalyticsDto>` | `200 OK` |
| | `getInterviews(filters)`| `GET` | `/api/v1/recruitment/analytics/interviews` | Recruiter/Admin | Query: `jobId`, `startDate`, `endDate` | `ApiResponse<RecruitmentInterviewAnalyticsDto>` | `200 OK` |
| | `exportCsv(type)` | `GET` | `/api/v1/recruitment/analytics/export` | Recruiter/Admin | Query: `reportType`, `startDate`, `endDate` | `byte[]` (`text/csv` attachment) | `200 OK` |
| **Screening** (`screening.api.js`) | `getScreeningQueue(params)`| `GET` | `/api/recruitment/screening/queue` | Recruiter/Admin/HM | Query: `jobId`, `status`, `page`, `size` | `ApiResponse<Page<ScreeningAssessmentDto>>` | `200 OK` |
| | `getCriteria(jobId)` | `GET` | `/api/recruitment/screening/jobs/{jobId}/criteria` | Recruiter/Admin/HM | Path: `jobId` | `ApiResponse<List<ScreeningCriteriaDto>>` | `200 OK` |
| | `submitAssessment(body)` | `POST` | `/api/recruitment/screening/submit` | Recruiter/Admin/HM | JSON: `ApplicationScreeningRequest` | `ApiResponse<ScreeningAssessmentDto>` | `200 OK` / `201 Created` |
| **Hiring Decisions** (`hiring-decisions.api.js`)| `evaluateEligibility(appId)` | `GET` | `/api/v1/recruitment/decisions/eligibility` | Recruiter/Admin/HM | Query: `applicationId`, `companyId` | `ApiResponse<DecisionEligibilityDto>` | `200 OK` |
| | `submitDecision(body)` | `POST` | `/api/v1/recruitment/decisions` | Recruiter/Admin/HM | JSON: `HiringDecisionCreateRequest` | `ApiResponse<HiringDecisionResponse>` | `201 Created` |
| | `approveDecision(id, note)` | `POST` | `/api/v1/recruitment/decisions/{id}/approve` | `COMPANY_OWNER`, `COMPANY_ADMIN` | Path: `id`, JSON: `{ notes }` | `ApiResponse<HiringDecisionResponse>` | `200 OK` |
| | `rejectDecision(id, reason)` | `POST` | `/api/v1/recruitment/decisions/{id}/reject` | `COMPANY_OWNER`, `COMPANY_ADMIN` | Path: `id`, JSON: `{ reason }` | `ApiResponse<HiringDecisionResponse>` | `200 OK` |
| | `overrideDecision(id, body)` | `POST` | `/api/v1/recruitment/decisions/{id}/override` | `COMPANY_OWNER`, `COMPANY_ADMIN` | Path: `id`, JSON: `DecisionOverrideRequest` | `ApiResponse<HiringDecisionResponse>` | `200 OK` |
| **Job Offers** (`job-offers.api.js`) | `createDraftOffer(body)` | `POST` | `/api/v1/recruitment/offers/draft` | Recruiter/Admin/HM | JSON: `JobOfferCreateRequest` | `ApiResponse<JobOfferResponse>` | `201 Created` |
| | `submitOfferForApproval(id)` | `POST` | `/api/v1/recruitment/offers/{id}/approve` | Recruiter/Admin | Path: `id`, JSON: `{ comments }` | `ApiResponse<JobOfferResponse>` | `200 OK` |
| | `getOfferDetail(id)` | `GET` | `/api/v1/recruitment/offers/{id}` | Recruiter/Admin/HM | Path: `id` | `ApiResponse<JobOfferResponse>` | `200 OK` |
| | `generateDocument(id)` | `POST` | `/api/v1/recruitment/offers/{id}/document` | Recruiter/Admin | Path: `id`, JSON: `{ templateId }` | `ApiResponse<OfferDocumentDto>` | `200 OK` |
| **Offer Delivery** (`offer-delivery.api.js`) | `deliverOffer(id, body)` | `POST` | `/api/v1/recruitment/offers/{id}/deliver` | Recruiter/Admin | Path: `id`, JSON: `OfferDeliveryRequest` | `ApiResponse<JobOfferResponse>` | `200 OK` |
| | `extendDeadline(id, days)` | `POST` | `/api/v1/recruitment/offers/{id}/extend-deadline` | Recruiter/Admin | Path: `id`, JSON: `{ additionalDays }` | `ApiResponse<JobOfferResponse>` | `200 OK` |
| | `respondNegotiation(propId, res)`| `POST` | `/api/v1/recruitment/offers/negotiations/{propId}/respond` | Recruiter/Admin | Path: `propId`, JSON: `NegotiationResponse` | `ApiResponse<JobOfferResponse>` | `200 OK` |
| **Candidate Offers** (`candidate-offers.api.js`) | `getMyOffers()` | `GET` | `/api/v1/candidate/offers` | `CANDIDATE` (Authenticated user) | Query: `page`, `size` | `ApiResponse<Page<CandidateOfferSummaryDto>>` | `200 OK` |
| | `getOfferDetail(id)` | `GET` | `/api/v1/candidate/offers/{id}` | Candidate (Owner) | Path: `id` | `ApiResponse<CandidateOfferDetailDto>` | `200 OK` |
| | `recordView(id)` | `POST` | `/api/v1/candidate/offers/{id}/viewed` | Candidate (Owner) | Path: `id` | `ApiResponse<Void>` | `200 OK` |
| | `acceptOffer(id, body)` | `POST` | `/api/v1/candidate/offers/{id}/accept` | Candidate (Owner) | Path: `id`, JSON: `OfferAcceptanceRequest` | `ApiResponse<JobOfferResponse>` | `200 OK` |
| | `declineOffer(id, reason)` | `POST` | `/api/v1/candidate/offers/{id}/decline` | Candidate (Owner) | Path: `id`, JSON: `{ declineReason }` | `ApiResponse<JobOfferResponse>` | `200 OK` |
| | `counterproposal(id, body)` | `POST` | `/api/v1/candidate/offers/{id}/counterproposal` | Candidate (Owner) | Path: `id`, JSON: `CounterProposalRequest` | `ApiResponse<JobOfferResponse>` | `200 OK` |
| **Pre-Hire Verification** (`pre-hire-verification.api.js`) | `initiateWorkflow(appId)` | `POST` | `/api/v1/recruitment/pre-hire/workflows` | Recruiter/Admin | JSON: `{ applicationId }` | `ApiResponse<PreHireWorkflowDto>` | `201 Created` |
| | `getWorkflow(id)` | `GET` | `/api/v1/recruitment/pre-hire/workflows/{id}` | Recruiter/Admin | Path: `id` | `ApiResponse<PreHireWorkflowDto>` | `200 OK` |
| | `reviewCase(caseId, body)` | `POST` | `/api/v1/recruitment/pre-hire/cases/{caseId}/review` | Recruiter/Admin | Path: `caseId`, JSON: `CaseReviewRequest` | `ApiResponse<PreHireCaseDto>` | `200 OK` |
| | `confirmHiring(wfId)` | `POST` | `/api/v1/recruitment/pre-hire/workflows/{wfId}/confirm-hiring` | `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER` | Path: `wfId` | `ApiResponse<PreHireWorkflowDto>` | `200 OK` |
| **Candidate Pre-Hire** (`candidate-pre-hire.api.js`)| `getMyWorkflow()` | `GET` | `/api/v1/candidate/pre-hire/my-workflow` | Candidate (Authenticated user) | None | `ApiResponse<CandidatePreHireDto>` | `200 OK` |
| | `submitEvidence(caseId, form)` | `POST` | `/api/v1/candidate/pre-hire/cases/{caseId}/submit-evidence` | Candidate (Owner) | Path: `caseId`, Form/JSON | `ApiResponse<PreHireEvidenceDto>` | `200 OK` |
| **Recruitment Documents** (`recruitment-documents.api.js`) | `getApplicationDocuments(appId)` | `GET` | `/api/recruitment/documents/applications/{appId}` | Recruiter/Admin/HM | Path: `appId`, Query: `companyId` | `ApiResponse<List<DocumentDto>>` | `200 OK` |
| | `verifyDocument(docId, note)` | `POST` | `/api/recruitment/documents/{docId}/verify` | Recruiter/Admin | Path: `docId`, JSON: `{ notes }` | `ApiResponse<DocumentDto>` | `200 OK` |
| | `rejectDocument(docId, reason)` | `POST` | `/api/recruitment/documents/{docId}/reject` | Recruiter/Admin | Path: `docId`, JSON: `{ reason }` | `ApiResponse<DocumentDto>` | `200 OK` |
| **Interview Planning** (`interview-planning.api.js`)| `createPlan(body)` | `POST` | `/api/v1/recruitment/interviews/plans` | Recruiter/Admin | JSON: `InterviewPlanCreateRequest` | `ApiResponse<InterviewPlanDto>` | `201 Created` |
| | `getPlans(jobId)` | `GET` | `/api/v1/recruitment/interviews/plans?jobId={jobId}` | Recruiter/Admin | Query: `jobId` | `ApiResponse<List<InterviewPlanDto>>` | `200 OK` |
| | `assignInterviewer(intId, body)`| `POST` | `/api/v1/recruitment/interviews/{intId}/assign` | Recruiter/Admin | Path: `intId`, JSON: `InterviewerAssignmentRequest` | `ApiResponse<AssignmentDto>` | `201 Created` |
| **Interview Scheduling** (`interview-scheduling.api.js`)| `checkConflicts(body)` | `POST` | `/api/v1/recruitment/interviews/scheduling/conflicts/check` | Recruiter/Admin | JSON: `ConflictCheckRequest` | `ApiResponse<ConflictReportDto>` | `200 OK` |
| | `scheduleInterview(intId, body)`| `POST` | `/api/v1/recruitment/interviews/scheduling/{intId}/schedule` | Recruiter/Admin | Path: `intId`, JSON: `ScheduleInterviewRequest` | `ApiResponse<InterviewResponse>` | `200 OK` |
| | `getAvailableSlots(intId, body)`| `POST` | `/api/v1/recruitment/interviews/scheduling/{intId}/available-slots` | Recruiter/Admin | Path: `intId`, JSON: `SlotQueryRequest` | `ApiResponse<List<TimeSlotDto>>` | `200 OK` |
| **Interview Evaluation** (`interview-evaluation.api.js`)| `getScorecard(intId)` | `GET` | `/api/v1/interviews/{intId}/evaluations/scorecard` | Interviewer/Recruiter | Path: `intId` | `ApiResponse<ScorecardDefinitionDto>` | `200 OK` |
| | `saveDraft(intId, body)` | `POST` | `/api/v1/interviews/{intId}/evaluations/draft` | Assigned Interviewer | Path: `intId`, JSON: `EvaluationDraftRequest` | `ApiResponse<EvaluationDto>` | `200 OK` |
| | `submitEvaluation(intId, body)` | `POST` | `/api/v1/interviews/{intId}/evaluations/submit` | Assigned Interviewer | Path: `intId`, JSON: `EvaluationSubmitRequest` | `ApiResponse<EvaluationDto>` | `200 OK` |
| **Communications** (`communications.api.js`)| `sendRecruiterMessage(body)` | `POST` | `/api/v1/recruitment/communications/send` | Recruiter/Admin | JSON: `CommunicationSendRequest` | `ApiResponse<CommunicationDto>` | `201 Created` |
| | `getApplicationThread(appId)` | `GET` | `/api/v1/recruitment/communications/application/{appId}` | Recruiter/Admin | Path: `appId` | `ApiResponse<List<CommunicationDto>>` | `200 OK` |
| **Candidate Communications** (`candidate-communications.api.js`)| `getMyMessages()` | `GET` | `/api/v1/candidate/communications/my` | Candidate (Authenticated user) | None | `ApiResponse<List<CommunicationDto>>` | `200 OK` |
| | `replyMessage(id, body)` | `POST` | `/api/v1/candidate/communications/{id}/reply` | Candidate (Owner) | Path: `id`, JSON: `{ content }` | `ApiResponse<CommunicationDto>` | `201 Created` |

