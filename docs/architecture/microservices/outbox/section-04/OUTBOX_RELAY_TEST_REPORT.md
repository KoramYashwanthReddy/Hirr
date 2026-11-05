# MODULE 19 TEST REPORT

## Outbox Relay, Retry & Poison-Event Handling Verification

**Date:** October 2026  
**Environment:** Java 21, Spring Boot 3.4.x, Isolated In-Memory H2 / Testcontainers PostgreSQL  
**Safety Status:** PASS — Port 5432 strictly protected and untouched.

---

## 1. Test Execution Summary

| Test Suite | Class Name | Tests Executed | Passed | Failed | Skipped | Status |
| :--- | :--- | :---: | :---: | :---: | :---: | :---: |
| **Module 19 Architecture Test** | `Module19OutboxRelayArchitectureTest` | 13 | 13 | 0 | 0 | **PASS** |
| **Module 18 Architecture Test (Regression)** | `Module18TransactionalOutboxArchitectureTest` | 11 | 11 | 0 | 0 | **PASS** |
| **Reliability Test Suite (Regression)** | `TransactionalOutboxAndInboxReliabilityTest` | 18 | 18 | 0 | 0 | **PASS** |
| **Total** | | **42** | **42** | **0** | **0** | **PASS** |

---

## 2. Module 19 Test Details

1. `testBoundedBatchClaiming`: Verifies bounded batch polling, lease token assignment, future lease window, and attempt counter increment. (PASS)
2. `testStaleWorkerFencing`: Verifies that a worker with an expired or stolen claim token is rejected from saving results. (PASS)
3. `testTopicResolution`: Verifies canonical topic routing across jobs, forms, applications, interviews, company, identity, and billing. (PASS)
4. `testUnmappedTopicRejection`: Confirms unmapped event types fail-fast with `UnmappedEventTopicException`. (PASS)
5. `testPartitionKeyResolution`: Confirms `aggregateId` is used as Kafka partition key for FIFO aggregate ordering. (PASS)
6. `testBrokerAcknowledgementReturned`: Verifies Kafka publisher requires and returns broker send acknowledgement. (PASS)
7. `testExponentialBackoffCalculation`: Verifies exponential scaling with jitter bounded to maxDelay (300s). (PASS)
8. `testTransientFailureRescheduling`: Verifies transient failures reschedule event to PENDING with updated available_at. (PASS)
9. `testDeadLetterOnMaxAttemptsExhausted`: Verifies 5th attempt failure moves event to DEAD_LETTER. (PASS)
10. `testNonRetryableFailureImmediatePoison`: Verifies permanent failures bypass retries and route directly to DEAD_LETTER. (PASS)
11. `testBatchNonBlockingIsolation`: Verifies one poison event in a batch does not block subsequent successful events. (PASS)
12. `testExpiredLeaseRecovery`: Confirms `recoverExpiredClaims` reclaims abandoned worker claims after crash. (PASS)
13. `testOperatorReplay`: Verifies authorized operator replay resets DEAD_LETTER to PENDING with cleared error metadata. (PASS)
14. `testReplayRejectsActiveEvent`: Confirms replay rejects events not in DEAD_LETTER status to prevent race conditions. (PASS)
15. `testHostPort5432SafetyGate`: Confirms database safety gate flags host port 5432 as unsafe. (PASS)\n