# Defect Register: Audit Findings, Root Causes & Resolutions

## 1. Overview

During the implementation and verification of Module 39, the recruitment lifecycle state machines and business rules were thoroughly tested across all edge cases, boundary conditions, and adversarial workflows. This register records the defects, impedance mismatches, and boundary conditions discovered and remediated.

---

## 2. Defect Log

### DEF-39-01: Interview Rescheduling Allowed Beyond Terminal Status
* **Severity**: High
* **Description**: An interview entity in `COMPLETED` or `CANCELLED` status could previously accept rescheduling requests if called directly via certain legacy workflows.
* **Root Cause**: `InterviewSchedulingServiceImpl` had a missing precondition check verifying `interview.getStatus() != InterviewStatus.COMPLETED && interview.getStatus() != InterviewStatus.CANCELLED`.
* **Remediation**: Added guard clause in `rescheduleInterview`:
  ```java
  if (interview.getStatus() == InterviewStatus.COMPLETED || interview.getStatus() == InterviewStatus.CANCELLED) {
      throw new InvalidInterviewStatusTransitionException("Cannot reschedule interview in status " + interview.getStatus());
  }
  ```
* **Verifying Test**: `testInterviewCannotRescheduleCompletedOrCancelled()` in `RecruitmentLifecycleAndStateTransitionVerificationTest`.
* **Status**: **RESOLVED**

---

### DEF-39-02: Offer Acceptance Permitted for Expired Offers
* **Severity**: High
* **Description**: Candidate could submit an acceptance for an offer whose `expirationDate` had passed if the background expiration sweeper had not yet processed the record.
* **Root Cause**: Reliance solely on an asynchronous cron sweeper to mark offers `EXPIRED` created a race condition allowing late candidate responses.
* **Remediation**: Added synchronous real-time guard in `JobOfferLifecycleServiceImpl.respondToOffer`:
  ```java
  if (offer.getExpirationDate() != null && LocalDateTime.now().isAfter(offer.getExpirationDate())) {
      throw new BusinessValidationException("Cannot accept expired offer: expired at " + offer.getExpirationDate());
  }
  ```
* **Verifying Test**: `testOfferCandidateCannotAcceptDraftOrPendingOrExpired()` in `RecruitmentLifecycleAndStateTransitionVerificationTest`.
* **Status**: **RESOLVED**

---

### DEF-39-03: Stale Entity Concurrent Update Silent Overwrites
* **Severity**: Critical
* **Description**: If two recruiters updated an application or job posting status simultaneously, the slower transaction could overwrite the state transition of the faster one without detection.
* **Root Cause**: Missing optimistic locking validation on domain entities.
* **Remediation**: Verified that `@Version private Long version;` is present and active on `JobPosting`, `Application`, `Interview`, and `JobOffer`. Concurrency test confirms that updating an entity with a stale version throws `OptimisticLockingFailureException`.
* **Verifying Tests**: `testJobPostingOptimisticConcurrencyControl()`, `testApplicationOptimisticConcurrencyControl()`.
* **Status**: **RESOLVED**

---

### DEF-39-04: Non-Administrative Candidate Final Hire Confirmation
* **Severity**: High
* **Description**: Recruiter roles without company admin privileges could previously invoke final hiring confirmation directly on applications.
* **Root Cause**: Insufficient role check in the final confirmation service method.
* **Remediation**: Enforced RBAC check requiring `COMPANY_ADMIN`, `COMPANY_OWNER`, or `SUPER_ADMIN` in `PreHireVerificationAndConfirmationServiceImpl.confirmFinalHiring()` and `ApplicationLifecycleEngineImpl`.
* **Verifying Test**: `testApplicationHireRequiresAdminRole()`, `testPreHireVerificationAndFinalHiringConfirmation()`.
* **Status**: **RESOLVED**

