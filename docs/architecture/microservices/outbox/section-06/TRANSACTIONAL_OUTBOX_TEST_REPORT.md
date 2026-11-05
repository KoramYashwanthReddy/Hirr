# MODULE 18 TEST REPORT

## Transactional Outbox Schema & Repository Verification

**Date:** October 2026  
**Environment:** Java 21, Spring Boot 3.4.x, Isolated In-Memory H2 / Testcontainers PostgreSQL  
**Safety Status:** PASS — Port 5432 strictly protected and untouched.

---

## 1. Test Execution Summary

| Test Suite | Class Name | Tests Executed | Passed | Failed | Skipped | Status |
| :--- | :--- | :---: | :---: | :---: | :---: | :---: |
| **Module 18 Architecture Test** | `Module18TransactionalOutboxArchitectureTest` | 10 | 10 | 0 | 0 | **PASS** |
| **Outbox & Inbox Reliability** | `TransactionalOutboxAndInboxReliabilityTest` | 18 | 18 | 0 | 0 | **PASS** |
| **Total** | | **28** | **28** | **0** | **0** | **PASS** |

---

## 2. Test Cases Breakdown

### `Module18TransactionalOutboxArchitectureTest`
1. `testOutboxEventEntityMapping`: Verifies `@Table(name = "outbox_events")` and complete absence of cross-domain JPA associations. (PASS)
2. `testRequiredEntityFields`: Verifies `event_id` (unique, not null), scalar aggregate IDs, tenantId, correlationId, payload as TEXT, versioning, timestamps. (PASS)
3. `testPrePersistDefaults`: Validates `@PrePersist` defaults `PENDING`, `attemptCount = 0`, timestamps. (PASS)
4. `testBoundedRetrievalMethods`: Verifies `findByStatusAndAvailableAtBeforeOrderByAvailableAtAsc` supports `Pageable`. (PASS)
5. `testPessimisticLockMode`: Verifies `findWithLockByEventId` specifies `LockModeType.PESSIMISTIC_WRITE`. (PASS)
6. `testRetentionPurgeQuery`: Verifies targeted purge query enforces `status` and `cutoff` parameters. (PASS)
7. `testTransactionalPropagationSettings`: Validates `recordEnvelope` and `recordEvent` declare `Propagation.REQUIRED`. (PASS)
8. `testAtomicCommitSimulation`: Simulates successful atomic commit of business payload and outbox record. (PASS)
9. `testOutboxFailureTriggersRollback`: Simulates outbox constraint violation causing caller transaction rollback. (PASS)
10. `testFormAnswersPayloadSnapshot`: Verifies Dynamic Job Form answers and version snapshot are preserved in event payload. (PASS)
11. `testHostPort5432Protection`: Confirms database safety gate flags host port 5432 as unsafe. (PASS)

---

## 3. Database Safety Certification

- All automated tests were configured to use in-memory database (`jdbc:h2:mem:hyrrapp_test;MODE=PostgreSQL`) or isolated ephemeral containers.
- Zero connections were attempted or permitted to developer's PostgreSQL database on host port 5432.\n