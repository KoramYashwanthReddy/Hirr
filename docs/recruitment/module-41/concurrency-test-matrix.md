# Module 41: Concurrency Test Matrix & Deterministic Verification

## 1. Test Suite Overview
The deterministic concurrency test suite is implemented in:
`src/test/java/com/hyrrapp/modules/recruitment/concurrency/RecruitmentConcurrencyIdempotencyAndDataIntegrityTest.java`

All 16 test scenarios utilize multi-threaded synchronization barriers (`CountDownLatch`, `CyclicBarrier`, `ExecutorService`) to produce maximum concurrent thread convergence against PostgreSQL, asserting zero data corruption and deterministic idempotency behavior.

---

## 2. Comprehensive Test Scenario Matrix

| Scenario # | Test Method Name | Concurrency Driver | Asserted Invariants | Target Result |
|---|---|---|---|---|
| **01** | `test01_concurrentDuplicateApplicationSubmission_enforcesUniqueness` | 2 concurrent threads submitting identical application simultaneously | INV-01: Exactly 1 row inserted; 1 winning thread commits, 1 losing thread receives duplicate rejection; application counter = 1. | **PASSED** |
| **02** | `test02_concurrentIdempotencyKey_returnsDeterministicReplay` | 3 concurrent threads using the same `Idempotency-Key` | INV-01, Replay Contract: Exactly 1 row in DB; all 3 callers receive identical `JobApplicationResponse` (same ID, timestamp, and status). | **PASSED** |
| **03** | `test03_retryAfterTimeout_safelyReplaysCommittedApplication` | Sequential retry simulating HTTP timeout | INV-01: No duplicate created; second request returns identical persisted application payload. | **PASSED** |
| **04** | `test04_idempotencyKeyPayloadMismatch_isRejected` | Sequential call with same key but altered payload | Invariant: Altered payload with previously committed key rejected with `BadRequestException` / `CONFLICT` without mutating original. | **PASSED** |
| **05** | `test05_concurrentStageTransitions_optimisticLockingEnforcesDeterministicWinner` | 2 concurrent threads updating application status (Shortlist vs Reject) | INV-02: `@Version` increments; winning transition succeeds; losing transition throws `OptimisticLockingFailureException`. | **PASSED** |
| **06** | `test06_concurrentInterviewBooking_conflictingSlots_oneWins` | 2 concurrent threads booking the same interviewer at identical 1-hour time window | INV-04: Exactly 1 interview created; losing thread receives conflict exception; zero double-booking in calendar. | **PASSED** |
| **07** | `test07_concurrentInterviewRescheduleVsCancellation_oneWins` | Thread A reschedules interview while Thread B cancels interview | `@Version` concurrency control on `Interview`: exactly 1 transition succeeds; loser receives optimistic lock failure. | **PASSED** |
| **08** | `test08_concurrentHiringDecisions_pessimisticLockEnforcesSerialExecution` | 2 hiring managers submitting competing decisions (HIRE vs REJECT) | INV-06: `findByIdForUpdate` serializes writes; exactly 1 active decision (`is_superseded = false`) remains. | **PASSED** |
| **09** | `test09_concurrentOfferAcceptanceVsExpiry_optimisticLockEnforcesExclusiveTerminalState` | Background worker expires offer while candidate accepts offer | INV-07: `@Version` on `JobOffer` prevents split-brain state; exactly 1 terminal state persists. | **PASSED** |
| **10** | `test10_concurrentFinalHiringConfirmation_enforcesSingleActiveHire` | 2 HR coordinators confirming final hire simultaneously | INV-01, INV-03: Exactly 1 confirmation record created; job application marked `HIRED`; job count intact. | **PASSED** |
| **11** | `test11_concurrentOutboxEventClaiming_skipLockedPreventsDuplicateProcessing` | 4 concurrent worker threads polling pending outbox events | INV-08: `SKIP LOCKED` partitions rows evenly among workers; zero duplicate event claims; zero deadlocks. | **PASSED** |
| **12** | `test12_duplicateConsumerDelivery_inboxDeduplicationPreventsDoubleExecution` | Same event envelope delivered 3 times to consumer coordinator | INV-08: Consumer inbox records initial lease; 2 duplicate deliveries detected and safely ignored without duplicate side effects. | **PASSED** |
| **13** | `test13_consumerInboxConcurrentLease_oneWinsAndExecutes` | 2 threads attempting to claim the same event lease simultaneously | Unique constraint on `(consumer_name, event_id)`: 1 thread wins lease, 1 thread receives duplicate rejection. | **PASSED** |
| **14** | `test14_redisFallback_preservesDataIntegrityWhenCacheIsUnavailable` | Application submission while Redis is disconnected / disabled | INV-01: Graceful fallback to PostgreSQL; application, ledger, and status history created without error. | **PASSED** |
| **15** | `test15_90DayCooldownConcurrentRace_rejectsReapplication` | Candidate submits application during active 90-day rejection cooldown | INV-02: Cooldown check inside transaction rejects both requests; candidate blocked from reapplying until 90 days elapse. | **PASSED** |
| **16** | `test16_crossTenantIsolation_concurrentAccessDenied` | Recruiter from Tenant A attempts to view/modify candidate in Tenant B concurrently | INV-09: PostgreSQL query filters and tenant context enforce isolation; cross-tenant access returns 404 / 403. | **PASSED** |

