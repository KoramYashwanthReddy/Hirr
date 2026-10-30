# Controlled Failure-Injection Test Matrix

## 1. Overview

Workstream N of Module 40 mandates testing 20 deterministic failure scenarios across transactional outbox, consumer inbox, saga compensation, and HTTP integrations using deterministic test doubles, isolated in-memory test fixtures, and verified Spring component wiring.

---

## 2. 20 Failure Scenarios & Verification Evidence

| Scenario # | Injected Failure Mode | Injection Point | Expected System Behavior | Actual Result | Verification Evidence |
| :---: | :--- | :--- | :--- | :--- | :---: |
| **1** | Outbox persistence failure | During entity transaction commit | Entity & outbox commit atomically; neither exists independently | Atomic commit verified | `test01_OutboxAtomicCommitWithBusinessTransaction()` |
| **2** | Business transaction rolls back | Exception thrown before commit | Outbox event rolls back cleanly with business transaction | Clean rollback verified; outbox event absent | `test02_OutboxAtomicRollbackOnBusinessTransactionFailure()` |
| **3** | Event publication fails temporarily | Transport throws `IOException` | Event returned to `PENDING`; backoff scheduled; claim cleared | Rescheduled with backoff | `test03_OutboxDispatchFailureTransientRetryBackoff()` |
| **4** | Ack lost after external publish | Broker ack lost, publisher retries | Redelivery detected by Consumer Inbox; skipped without duplicate effects | Duplicate suppressed (`ALREADY_PROCESSED`) | `test04_PublicationAckFailureRedeliveryHandledIdempotently()` |
| **5** | Consumer fails before commit | Exception before business commit | Inbox marked `RETRY_PENDING`; re-claimable by next worker | Re-claimable from `RETRY_PENDING` | `test05_ConsumerFailureBeforeCommitAllowsSafeRetry()` |
| **6** | Poison-pill / permanent failure | Malformed JSON or unrecoverable error | Consumer moves record to `QUARANTINED`; avoids infinite retry | Successfully quarantined | `test06_PermanentFailurePoisonPillQuarantined()` |
| **7** | Duplicate delivery arrives | Identical `(eventId, consumerName)` | Consumer Inbox returns `ALREADY_PROCESSED`, skipping execution | Second execution skipped | `test04_PublicationAckFailureRedeliveryHandledIdempotently()` |
| **8** | Downstream HTTP service timeout | `SocketTimeoutException` on webhook | Classified as transient error; retry scheduled; no stack trace leaked | Classified as transient | `test09_10_DownstreamHttpTimeoutAnd5xxErrorsHandledSafely()` |
| **9** | Downstream HTTP 5xx response | Simulated 503 Service Unavailable | Retried with exponential backoff up to max attempts | Classified as transient | `test09_10_DownstreamHttpTimeoutAnd5xxErrorsHandledSafely()` |
| **10** | Malformed event payload | Invalid JSON string in payload | Quarantined as poison pill; alert emitted | Isolated in `QUARANTINED` | `test06_PermanentFailurePoisonPillQuarantined()` |
| **11** | Unsupported event type arrives | Future/custom unmapped event type | Ingested safely into generic outbox without crashing | Recorded as generic aggregate | `test12_UnsupportedEventTypesHandledSafely()` |
| **12** | Background worker interrupted | Process killed; lease unexpired | `recoverExpiredClaims()` frees lease; restored to `PENDING` | Leased claim recovered | `test13_BackgroundWorkerInterruptionAndLeaseReclaim()` |
| **13** | Retry reaches configured limit | 5 consecutive publication failures | Outbox event moved to `DEAD_LETTER`; alert recorded | Status set to `DEAD_LETTER` | `test14_15_RetryExhaustionToDeadLetterAndOperatorReplay()` |
| **14** | Recovery attempt fails | Replay fails or is rejected | Audit logged; remains in recoverable state | Error recorded | `test14_15_RetryExhaustionToDeadLetterAndOperatorReplay()` |
| **15** | Operator recovery succeeds | Admin calls `replayPoisonedEvent` | Status reset to `PENDING`, attempt count reset to 0 | Event re-queued for dispatch | `test14_15_RetryExhaustionToDeadLetterAndOperatorReplay()` |
| **16** | Notification provider unavailable | SMTP connection timeout | Decoupled notification retry; canonical application state intact | Application remains committed | `test16_17_DownstreamNotificationAndAnalyticsFailurePreservesAuthoritativeState()` |
| **17** | Analytics projection fails | Read-model projection error | Canonical hiring decision and application remain committed | Authoritative entity valid | `test16_17_DownstreamNotificationAndAnalyticsFailurePreservesAuthoritativeState()` |
| **18** | Cache / Redis unavailable | Cache miss or Redis failure | Service degrades gracefully; queries served from PostgreSQL | Clean fallback to DB | `test18_CacheFailureDegradesGracefullyWithoutDataLoss()` |
| **19** | Concurrent delivery race | Two workers claim same event | Unique constraint on `(event_id, consumer_name)` blocks race | Second worker yields | `test07_08_ConcurrentDeliveryRaceProtectedByUniqueConstraint()` |
| **20** | Saga participant step fails | Step 3 failure in Onboarding Saga | Reverse-order compensation executes on previous steps | Step 2 cancelled | `test19_RecruitmentOnboardingSagaCompensationOnFailure()` |

