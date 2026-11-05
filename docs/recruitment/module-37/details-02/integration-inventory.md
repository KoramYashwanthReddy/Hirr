# Module 37: Integration Inventory

## 1. Scope and Inventory Matrix

This inventory captures all verified components across the frontend UI, backend API controllers, persistence entities, event brokers, and caching layers that comprise the HirrApp recruitment lifecycle.

### 1.1 Frontend Feature Adapters (`*.api.js`)

| Frontend Adapter Path | Feature Area | Primary Endpoints Invoked | Authentication Mode |
|-----------------------|--------------|---------------------------|---------------------|
| `/app/recruiter/analytics/analytics.api.js` | Recruiter Dashboard & Analytics | `/api/recruiter/analytics`, `/api/v1/recruitment/analytics/*` | Bearer JWT + X-Company-Id |
| `/app/recruiter/screening/screening.api.js` | Candidate Screening Engine | `/api/recruitment/screening/queue`, `/jobs/{id}/criteria` | Bearer JWT + X-Company-Id |
| `/app/recruiter/hiring-decisions.api.js` | Collaborative Hiring Decisions | `/api/v1/recruitment/decisions/*` | Bearer JWT + X-Company-Id |
| `/app/recruiter/job-offers.api.js` | Offer Authoring & Approvals | `/api/v1/recruitment/offers/*` | Bearer JWT + X-Company-Id |
| `/app/recruiter/offer-delivery.api.js` | Offer Dispatch & Negotiations | `/api/v1/recruitment/offers/{id}/deliver`, `/negotiations/*` | Bearer JWT + X-Company-Id |
| `/app/recruiter/pre-hire-verification.api.js` | Pre-Hire Background Checks | `/api/v1/recruitment/pre-hire/*` | Bearer JWT + X-Company-Id |
| `/app/recruiter/recruitment-documents.api.js` | Document Verification | `/api/recruitment/documents/*` | Bearer JWT + X-Company-Id |
| `/app/recruiter/interview-planning.api.js` | Interview Round Planning | `/api/v1/recruitment/interviews/plans/*` | Bearer JWT + X-Company-Id |
| `/app/recruiter/interview-scheduling.api.js` | Slot Booking & Rescheduling | `/api/v1/recruitment/interviews/scheduling/*` | Bearer JWT + X-Company-Id |
| `/app/recruiter/calendar-sync.api.js` | Calendar Integrations | `/api/calendar/connections`, `/{provider}/connect` | Bearer JWT + X-Company-Id |
| `/app/recruiter/communications.api.js` | Recruiter-Candidate Messages | `/api/v1/recruitment/communications/*` | Bearer JWT + X-Company-Id |
| `/app/user/candidate-offers.api.js` | Candidate Offer Review/Accept | `/api/v1/candidate/offers/*` | Bearer JWT |
| `/app/user/candidate-pre-hire.api.js` | Candidate Evidence Submission | `/api/v1/candidate/pre-hire/*` | Bearer JWT |
| `/app/user/candidate-communications.api.js` | Candidate Communication Inbox | `/api/v1/candidate/communications/*` | Bearer JWT |
| `/app/user/candidate-profile.api.js` | Candidate Profile & Resume | `/api/v1/candidate/profile/*` | Bearer JWT |

---

### 1.2 Backend REST Controllers

| Controller Class | Base Mappings | Key Capabilities |
|------------------|---------------|------------------|
| `JobApplicationController` | `/api/applications`, `/api/v1/applications` | Candidate apply, eligibility check, status tracking, withdrawal |
| `RecruiterJobApplicationController` | `/api/recruiter/applications`, `/api/v1/recruiter/applications` | Recruiter application listing, stage movement, recruiter assignment |
| `ScreeningWorkflowController` | `/api/recruitment/screening`, `/api/v1/recruitment/screening`, `/api/recruiter/screening` | Criteria CRUD, automated scoring, manual reviews |
| `InterviewPlanningController` | `/api/recruitment/interviews`, `/api/v1/recruitment/interviews` | Round definitions, interviewer assignment, plan activation |
| `InterviewSchedulingController` | `/api/recruitment/interviews/scheduling`, `/api/v1/recruitment/interviews/scheduling` | Conflict detection, slot generation, scheduling/rescheduling |
| `InterviewEvaluationController` | `/api/v1/interviews/{id}/evaluations` | Scorecard retrieval, draft saving, submission, completeness check |
| `HiringCollaborationController` | `/api/recruitment/decisions`, `/api/v1/recruitment/decisions` | Collaborative decision recording, executive approvals, override audit |
| `JobOfferController` | `/api/recruitment/offers`, `/api/v1/recruitment/offers` | Offer authoring, compensation rules validation, approval routing |
| `RecruiterOfferDeliveryController` | `/api/recruitment/offers`, `/api/v1/recruitment/offers` | Delivery dispatch, negotiation response, deadline extension |
| `CandidateOfferController` | `/api/candidate/offers`, `/api/v1/candidate/offers` | Candidate offer viewing, PDF download, counterproposal, accept/decline |
| `RecruiterPreHireVerificationController`| `/api/recruitment/pre-hire`, `/api/v1/recruitment/pre-hire` | Workflow initiation, case review, waivers, hiring confirmation |
| `CandidatePreHireController` | `/api/candidate/pre-hire`, `/api/v1/candidate/pre-hire` | Evidence submission, requirement tracking |
| `RecruiterCommunicationController` | `/api/recruitment/communications`, `/api/recruiter/communications` | Recruiter messaging, delivery attempts, email templating |
| `CandidateCommunicationController` | `/api/candidate/communications`, `/api/v1/candidate/communications` | Candidate message reading, reply dispatch |
| `RecruitmentAnalyticsController` | `/api/v1/recruitment/analytics`, `/api/recruiter/analytics` | Funnel, offer, interview metrics, CSV export, recruiter dashboard summary |
| `RecruitmentDocumentController` | `/api/recruitment/documents`, `/api/v1/recruitment/documents` | Multipart document upload, verification, rejection, inline preview |

---

### 1.3 Event Outbox & Consumer Topology

| Topic / Event Type | Source Service | Consumer Handler | Target Impact |
|--------------------|----------------|------------------|---------------|
| `APPLICATION_SUBMITTED` | `JobApplicationServiceImpl` | `RecruitmentAnalyticsProjectionConsumer` | Daily metric funnel increment |
| `APPLICATION_STATUS_CHANGED` | `ApplicationLifecycleEngineImpl` | `RecruitmentAnalyticsProjectionConsumer`, `RecruitmentCacheInvalidationConsumer` | Funnel stage update, cache eviction |
| `INTERVIEW_SCHEDULED` | `InterviewSchedulingServiceImpl` | `CalendarSyncConsumer`, `RecruitmentNotificationConsumer` | Calendar external sync, notification delivery |
| `INTERVIEW_EVALUATION_SUBMITTED` | `InterviewEvaluationServiceImpl` | `RecruitmentAnalyticsProjectionConsumer` | Interview turnaround calculation |
| `HIRING_DECISION_APPROVED` | `HiringCollaborationServiceImpl` | `RecruitmentTaskConsumer` | Offer generation task creation |
| `OFFER_DELIVERED` | `OfferDeliveryAndNegotiationServiceImpl` | `RecruitmentNotificationConsumer` | Candidate email/in-app alert |
| `OFFER_ACCEPTED` | `CandidateOfferServiceImpl` | `ApplicationLifecycleEngineImpl`, `PreHireWorkflowService` | Transition to HIRED, Pre-hire workflow kickoff |
| `PRE_HIRE_VERIFIED` | `PreHireVerificationServiceImpl` | `RecruitmentNotificationConsumer`, `HiringConfirmationConsumer` | Final onboarding confirmation |

