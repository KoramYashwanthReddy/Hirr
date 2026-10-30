# Module 27 — Requirements Traceability Matrix

## 1. Traceability Table

| Section & Requirement | Implementation Component | Verification Test Case | Status |
| :--- | :--- | :--- | :--- |
| **Offer Acceptance Precondition** | `PreHireVerificationAndConfirmationServiceImpl.createPreHireWorkflow` | `rejectsCreationWithoutAcceptedOffer` | VERIFIED |
| **Multi-Tenant Access Isolation** | `CompanyAccessPolicyService.enforceRecruitmentAccess` | `rejectsCrossTenantApplication` | VERIFIED |
| **Prerequisite Requirement Templates** | `PreHireRequirementTemplate`, `PreHireRequirementTemplateRepository` | `successfullyCreatesWorkflow` | VERIFIED |
| **Candidate-Specific Workflow Creation** | `PreHireWorkflow`, `PreHireWorkflowRepository` | `successfullyCreatesWorkflow` | VERIFIED |
| **Duplicate Workflow Prevention** | `preHireWorkflowRepository.existsByApplicationId` | `rejectsDuplicateWorkflow` | VERIFIED |
| **Verification Case Lifecycle Management** | `PreHireVerificationCase`, `PreHireVerificationCaseRepository` | `recruiterVerifiesCase`, `reviewerRequestsAdditionalInfo` | VERIFIED |
| **Candidate Evidence Upload Integration** | `PreHireEvidenceSubmission`, `ApplicationDocumentRepository` | `successfullySubmitsEvidence` | VERIFIED |
| **Finalized Case Submission Guard** | `PreHireVerificationAndConfirmationServiceImpl.submitEvidence` | `rejectsSubmissionForFinalizedCase` | VERIFIED |
| **Reviewer Outcome Management** | `PreHireVerificationAndConfirmationServiceImpl.reviewVerificationCase` | `recruiterVerifiesCase`, `reviewerFailsCaseWithoutReasonThrows` | VERIFIED |
| **Authorized Exceptions & Waivers** | `PreHireVerificationAndConfirmationServiceImpl.waiveVerificationCase` | `successfullyWaivesCase` | VERIFIED |
| **Server-Side Readiness Calculation** | `calculateAndPersistReadiness`, `evaluateReadiness` | `readinessBlocksWhenMandatoryFailed`, `readinessSucceedsWhenMandatorySatisfied` | VERIFIED |
| **Optional Checks Non-Blocking** | `PreHireVerificationAndConfirmationServiceImpl.calculateAndPersistReadiness` | `readinessSucceedsWhenMandatorySatisfied` | VERIFIED |
| **Final Hiring Confirmation Execution** | `PreHireVerificationAndConfirmationServiceImpl.confirmFinalHiring` | `successfullyConfirmsFinalHiring` | VERIFIED |
| **Module 14 Lifecycle Transition to HIRED** | `ApplicationLifecycleEngine.executeTransition` | `successfullyConfirmsFinalHiring` | VERIFIED |
| **Idempotent Confirmation Replay** | `FinalHiringConfirmationRepository.findByIdempotencyKey` | `idempotentReplayReturnsExisting` | VERIFIED |
| **Communication & Notifications** | `NotificationService`, `EmailCommunicationService` | `successfullyCreatesWorkflow`, `successfullyConfirmsFinalHiring` | VERIFIED |
| **Frontend Recruiter UI Adapter** | `pre-hire-verification.api.js` | Syntax & contract validated | VERIFIED |
| **Frontend Candidate UI Adapter** | `candidate-pre-hire.api.js` | Syntax & contract validated | VERIFIED |
| **Database Migrations & Schema DDL** | `V101_1__pre_hire_verification_and_hiring_confirmation.sql`, `schema.sql` | PostgreSQL port 5432 verified | VERIFIED |

