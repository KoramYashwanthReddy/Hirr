# Module 14 — Requirements Traceability Matrix

## 1. Traceability Overview

This document maps all business and architectural requirements for Module 14 (Application Lifecycle & State Transition Management Engine) to concrete repository components, entity structures, lifecycle methods, and verification test cases.

---

## 2. Requirements Traceability Matrix

| Req ID | Requirement Description | Implementation Component & Class | Specific Method / Entity Field | Verification Test Case |
| :--- | :--- | :--- | :--- | :--- |
| **R14-01** | Canonical State Model (8 states only) | `com.hyrrapp.modules.application.entity.ApplicationStatus` | Enum constants: `APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`, `WITHDRAWN` | `testCanonicalStateModelEnums` |
| **R14-02** | Authoritative Lifecycle Engine | `com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine` & `ApplicationLifecycleEngineImpl` | `executeTransition(ApplicationTransitionCommand)` | `testForwardProgressionFullLifecycle`, `testAllowedTransitionsMap` |
| **R14-03** | Transition Matrix & Boundary Enforcement | `com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngineImpl` | `ALLOWED_TRANSITIONS`, `isTransitionAllowed(...)`, `validateTransition(...)` | `testIllegalJumpAppliedToInterview`, `testRollbackFromInterviewToShortlisted` |
| **R14-04** | Role-Based Transition Permissions | `com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngineImpl` | `isTransitionAllowedForRole(...)`, `validateTransitionAuthorization(...)` | `testCandidateCannotAdvanceApplication`, `testRecruiterCannotConfirmHired`, `testCompanyAdminCanConfirmHired` |
| **R14-05** | Candidate Self-Service Withdrawal | `ApplicationLifecycleEngineImpl` & `ApplicationPipelineServiceImpl` | `withdrawApplication(...)`, `ApplicationTransitionCommand.candidateInitiated` | `testCandidateCanWithdrawOwnApplication`, `testCandidateCannotWithdrawTerminalApplication` |
| **R14-06** | Terminal State Immutability | `ApplicationLifecycleEngineImpl` & `ApplicationStatus.isTerminal()` | `fromStatus.isTerminal() -> Set.of()` | `testTerminalStateImmutabilityHired`, `testTerminalStateImmutabilityRejected`, `testTerminalStateImmutabilityWithdrawn` |
| **R14-07** | Mandatory Rejection Rationale | `ApplicationLifecycleEngineImpl` | Check for non-blank `reason` when `targetStatus == REJECTED` | `testRejectFromAnyActiveStateWithReason`, `testRejectWithoutReasonFails` |
| **R14-08** | Durable Status History Audit | `com.hyrrapp.modules.application.entity.ApplicationStatusHistory` & `ApplicationLifecycleEngineImpl` | `applicationStatusHistoryRepository.save(...)` | `testStatusHistoryRecordedOnTransition`, `testRejectRecordsReasonInHistory` |
| **R14-09** | Concurrency Safety & Optimistic Locking | `JobApplication` entity & `ApplicationLifecycleEngineImpl` | `@Version private Long version;`, `command.getExpectedVersion()` verification | `testOptimisticLockingMismatchFails`, `testOptimisticLockingMatchSucceeds` |
| **R14-10** | Elimination of Direct Status Mutations | `JobApplicationServiceImpl`, `ApplicationPipelineServiceImpl`, `RecruitmentPipelineServiceImpl` | Delegated to `applicationLifecycleEngine.executeTransition(...)` | `ApplicationPipelineServiceTest.testUpdateStatus_Success`, `testRejectApplicationDelegation` |
| **R14-11** | Transactional Outbox Integration | `ApplicationLifecycleEngineImpl` | `outboxService.recordEnvelope(...)` | `testOutboxEventEmittedOnStatusChanged`, `testOutboxEventEmittedOnWithdrawal` |
| **R14-12** | Frontend API Contract Integration | `application-details.api.js`, `applications.api.js` | `updateStatus(id, status, reason, notes, expectedVersion)` | Verified contract payloads & error handling |

