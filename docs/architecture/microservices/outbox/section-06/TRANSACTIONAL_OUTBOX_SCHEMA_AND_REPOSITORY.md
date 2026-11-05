# MODULE 18 — TRANSACTIONAL OUTBOX SCHEMA & REPOSITORY

## Production-Grade Microservices Migration | Phase D: Data Ownership & Reliable Event Infrastructure

**Module:** 18 of 50  
**Phase:** Phase D — Data Ownership & Reliable Event Infrastructure  
**Status:** PASS  
**Implementation Owner:** HirrApp Automation / Core Persistence Layer (`outbox_events` table owned by the primary monolithic / modular domain database and propagated locally per service)  
**Primary Objective:** Implement a production-grade transactional outbox persistence foundation so domain changes and event records are stored atomically within the same owning service's database transaction.

---

## 1. Executive Summary

In a distributed microservices architecture, dual-write anomalies (where a database transaction commits but an asynchronous message to Kafka fails, or vice versa) lead to fatal data inconsistency. Module 18 establishes the **Transactional Outbox Foundation** for HirrApp.

By persisting CloudEvents-compliant domain event records directly into an `outbox_events` table within the **exact same local ACID database transaction** as the business aggregate state changes, HirrApp guarantees that:
1. **Atomicity:** Domain state updates and event records commit or roll back together.
2. **Durability:** Event payloads are safely stored in PostgreSQL as `TEXT` before any network transmission occurs.
3. **Zero Cross-Domain Entity Coupling:** `OutboxEvent` uses scalar IDs (`aggregateId`, `userId`, `tenantId`, `correlationId`) and explicit JSON payloads, strictly avoiding JPA associations with business entities.
4. **Relay Readiness (Module 19 Prep):** Includes deterministic leasing, claim tokens (`claim_token`, `claim_until`), exponential backoff tracking (`attempt_count`), and bounded pageable query contracts.

---

## 2. Architecture & Ownership Boundary

### 2.1 Single-Writer Persistence Ownership
* **Owner:** The owning service's local database transaction manager (`PlatformTransactionManager`).
* **Table:** `outbox_events`.
* **Propagation:** `Propagation.REQUIRED` (enlists in the caller's active database transaction).
* **Isolation:** The outbox record commits to the exact same transactional database as the business change it represents.

### 2.2 Sequence Diagram: Atomic Execution

```
Candidate / Recruiter / API
         |
         v
JobApplicationServiceImpl (or Domain Service)
         |
         |---> [BEGIN Local DB Transaction (@Transactional)]
         |
         |---> 1. Persist Domain Aggregate (job_applications table)
         |---> 2. Persist Status History & Counters
         |---> 3. TransactionalOutboxService.recordEnvelope()
         |        └─ Insert into outbox_events table (status: PENDING)
         |
         |---> [COMMIT Local DB Transaction]
         |        ├─ Application state committed
         |        └─ Outbox event committed
         v
Return Response to Client (No Kafka dependency on critical path)
```

If any failure occurs (e.g. database error, constraint violation, or outbox failure), Hibernate issues a rollback:
* `job_applications` change is rolled back.
* `outbox_events` insert is rolled back.
* The system remains completely consistent.

---

## 3. Core Components

1. **Entity:** `com.hyrrapp.modules.automation.entity.OutboxEvent`
   - Table: `outbox_events`
   - Stable UUID: `eventId` (NOT NULL, UNIQUE)
   - Scalar references: `aggregateType`, `aggregateId`, `userId`, `tenantId`
   - Tracing: `correlationId`, `causationId`
   - Schema & Aggregate Versioning: `eventVersion`, `aggregateVersion`
   - Payload: TEXT (deterministic JSON serialization)
   - Lifecycle: `OutboxStatus` (`PENDING`, `PROCESSING`, `PUBLISHED`, `FAILED`, `DLQ`)
   - Worker Leasing: `claim_token`, `claim_until`

2. **Repository:** `com.hyrrapp.modules.automation.repository.OutboxEventRepository`
   - Bounded queries: `findByStatusAndAvailableAtBeforeOrderByAvailableAtAsc(status, availableAt, Pageable)`
   - Pessimistic write locking: `findWithLockByEventId(eventId)`
   - Purge management: `deleteByStatusAndProcessedAtBefore(status, cutoff)`

3. **Service:** `com.hyrrapp.modules.automation.service.TransactionalOutboxService`
   - `@Transactional(propagation = Propagation.REQUIRED)`
   - `recordEnvelope(EventEnvelope<T>)`
   - `recordEvent(DomainEvent)`

---

## 4. Verification Evidence Summary

- **Module 18 Architecture Test:** `com.hyrrapp.modules.persistence.Module18TransactionalOutboxArchitectureTest` (10/10 tests PASS)
- **Reliability Test Suite:** `com.hyrrapp.common.event.TransactionalOutboxAndInboxReliabilityTest` (18/18 tests PASS)
- **Database Safety Gate:** Verified zero connections to host PostgreSQL port 5432. All tests execute via isolated in-memory or disposable test environments.\n