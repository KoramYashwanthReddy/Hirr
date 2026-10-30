# Business Rule Traceability Matrix

## 1. Overview

This document maps all business rules, preconditions, invariants, and policies governing recruitment lifecycle workflows to their concrete implementation classes, methods, and verifying automated test methods in `RecruitmentLifecycleAndStateTransitionVerificationTest`.

---

## 2. Requirement Traceability Matrix

| Req ID | Business Rule Requirement | Implementation Location | Enforcement Method | Verifying Test Method |
| :--- | :--- | :--- | :--- | :--- |
| **BR-JP-01** | Job Posting allowed transitions: DRAFT -> ACTIVE/PUBLISHED -> PAUSED -> CLOSED -> ARCHIVED. | `JobPostingStatus.canTransitionTo` | State transition graph validation | `testJobPostingValidLifecycleTransitions` |
| **BR-JP-02** | Job Posting illegal transitions must be rejected (e.g. DRAFT -> CLOSED, PAUSED -> ARCHIVED). | `JobPostingStatus.canTransitionTo` | Enum transition check returning false | `testJobPostingInvalidTransitionsThrowException` |
| **BR-JP-03** | Terminal state ARCHIVED is immutable and can only transition back to DRAFT (restoration rule). Direct transition from ARCHIVED to ACTIVE or PUBLISHED is forbidden. | `JobPostingStatus.canTransitionTo` | ARCHIVED target validation | `testJobPostingArchivedCannotTransitionToActiveOrPublished` |
| **BR-JP-04** | Optimistic concurrency control prevents lost updates during concurrent edits. | `JobPosting.version` | JPA `@Version` concurrency check | `testJobPostingOptimisticConcurrencyControl` |
| **BR-APP-01** | Application progression through standard stages (SUBMITTED -> UNDER_REVIEW -> SHORTLISTED -> SCREENING -> INTERVIEW_SCHEDULED -> INTERVIEW_COMPLETED -> OFFER_PENDING). | `ApplicationLifecycleEngineImpl` | `transition(...)` with valid target check | `testApplicationValidLifecycleProgression` |
| **BR-APP-02** | Rejection requires a mandatory reason of at least 3 characters. Empty or blank rejection reason is rejected. | `ApplicationLifecycleEngineImpl` | `StringUtils.hasText(reason)` & length check | `testApplicationRejectionRequiresValidReason` |
| **BR-APP-03** | Application withdrawal can only be performed by the candidate owner. Recruiters/companies cannot forge withdrawal. | `ApplicationLifecycleEngineImpl` | Actor ownership verification (`isCandidateOwner`) | `testApplicationWithdrawalAllowedOnlyForCandidate` |
| **BR-APP-04** | Confirming an application as HIRED requires elevated administrator privileges (`COMPANY_ADMIN`, `COMPANY_OWNER`, or `SUPER_ADMIN`). | `ApplicationLifecycleEngineImpl` | `hasElevatedPrivilege(actorRoles)` | `testApplicationHireRequiresAdminRole` |
| **BR-APP-05** | Terminal states (HIRED, REJECTED, WITHDRAWN) are strictly immutable. Further transitions are rejected. | `ApplicationLifecycleEngineImpl` | `isTerminal(currentStatus)` guard check | `testApplicationTerminalStatesAreImmutable` |
| **BR-APP-06** | Out-of-order or illegal stage skipping (e.g. SUBMITTED directly to HIRED) is rejected. | `ApplicationLifecycleEngineImpl` | `isValidTransition(from, to)` adjacency check | `testApplicationInvalidTransitionThrowsException` |
| **BR-APP-07** | Concurrent state updates trigger Optimistic Locking failures. | `Application.version` | JPA `@Version` concurrency check | `testApplicationOptimisticConcurrencyControl` |
| **BR-INT-01** | Interview scheduling must assign candidate, job, scheduled time, and interviewer. | `InterviewSchedulingServiceImpl` | `scheduleInterview(...)` | `testInterviewLifecycleSchedulingAndCompletion` |
| **BR-INT-02** | Interviews in terminal states (COMPLETED, CANCELLED) cannot be rescheduled. | `InterviewSchedulingServiceImpl` | `rescheduleInterview(...)` status check | `testInterviewCannotRescheduleCompletedOrCancelled` |
| **BR-DEC-01** | Hiring decisions must be recorded before an offer can be drafted. Decisions can be APPROVED or REJECTED. | `HiringDecisionServiceImpl` | `recordDecision(...)` | `testHiringDecisionApprovalAndRejection` |
| **BR-OFF-01** | Candidate is ineligible for an offer if no approved Hiring Decision exists. | `JobOfferLifecycleServiceImpl` | `checkOfferEligibility(...)` | `testOfferEligibilityFailsWithoutApprovedHiringDecision` |
| **BR-OFF-02** | Job offer drafting, multi-level approval workflow, and status advancement. | `JobOfferLifecycleServiceImpl` | `createOfferDraft(...)`, `recordApproval(...)` | `testOfferDraftingAndApprovalLifecycle` |
| **BR-OFF-03** | Offer delivery requires an APPROVED offer and enforces idempotency key on delivery attempts. | `JobOfferLifecycleServiceImpl` | `deliverOffer(...)` | `testOfferDeliveryIdempotencyAndTransition` |
| **BR-OFF-04** | Candidate acceptance or rejection is only permissible when offer is in DELIVERED state. | `JobOfferLifecycleServiceImpl` | `respondToOffer(...)` | `testOfferCandidateCannotAcceptDraftOrPendingOrExpired` |
| **BR-OFF-05** | Expired offers cannot be accepted by candidate. Expiration scheduler marks past-deadline offers as EXPIRED. | `JobOfferLifecycleServiceImpl` | Expiration timestamp vs `LocalDateTime.now()` | `testOfferCandidateCannotAcceptDraftOrPendingOrExpired` |
| **BR-PRE-01** | Pre-hire verification workflow initialization and tracking of individual verification cases. | `PreHireVerificationAndConfirmationServiceImpl` | `initiateWorkflow(...)` | `testPreHireVerificationAndFinalHiringConfirmation` |
| **BR-PRE-02** | Final hiring confirmation requires readiness status `READY_FOR_FINAL_CONFIRMATION` and accepted offer. | `PreHireVerificationAndConfirmationServiceImpl` | `confirmFinalHiring(...)` | `testPreHireVerificationAndFinalHiringConfirmation` |
| **BR-SEC-01** | Strict tenant isolation prevents users from one tenant modifying or reading lifecycle records of another tenant. | Service Layer & Repositories | `companyId` / tenant isolation filters | `testTenantIsolationAcrossLifecycleOperations` |

