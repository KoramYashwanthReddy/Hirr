# Module 129 — Reliable Event Processing, Background Job Recovery & Duplicate Prevention
## Technical Implementation Map & Architecture Audit

**Phase:** Phase 26 — Continuous Compliance, Automated Auditing & Enterprise Governance  
**Module ID:** 129  
**Module Code:** `MODULE-129`  
**Status:** In Progress / Active

---

## 1. System Context & Workload Classification

HirrApp's processing workloads are classified into explicit reliability tiers:

| Workload Category | Examples | Execution Mode | Durability & Idempotency Strategy |
| :--- | :--- | :--- | :--- |
| **1. Synchronous Request** | User authentication, ticket detail retrieval, profile queries | Blocking HTTP | Immediate response; transactional rollback on error |
| **2. In-Process Asynchronous** | Cache warming, non-critical metrics emission | Bounded ThreadPool | Fire-and-forget; graceful shutdown drain |
| **3. Transactional Outbox** | Subscription activated, payment captured, refund approved | Atomic DB commit + Outbox relay | At-least-once delivery; consumer deduplication |
| **4. Persistent Background Jobs** | Resume PDF parsing, billing invoice generation, compliance report export | Database Queue (`app_processing_background_jobs`) | Lease-claimed worker; bounded retries; dead-letter triage |
| **5. Idempotent Consumer** | Payment webhook receiver, event bus inbox handler | Consumer Inbox (`app_processing_consumer_inbox`) | Effectively-once business effects via unique event/consumer keys |
| **6. Scheduled Tasks** | SLA breach monitor, nightly audit rollups, credential rotation check | `@Scheduled` + Lock (`app_processing_scheduled_locks`) | Mutex execution across instances; missed execution catch-up |

---

## 2. Invariant Traceability Matrix

| Invariant Code | Invariant Name | Implementation Point | Test Coverage |
| :--- | :--- | :--- | :--- |
| `INV-REL-PROC-01` | Transactional Outbox Atomic Commit | `ReliableProcessingServiceImpl.publishOutboxEvent()` | `AC-06`, `AC-07`, Scenario 03 |
| `INV-REL-PROC-02` | Idempotent Consumer & Duplicate Prevention Ledger | `ConsumerInboxDeduplicationManager`, `app_processing_consumer_inbox` | `AC-16` to `AC-20`, Scenario 05 |
| `INV-REL-PROC-03` | Explicit Job Lifecycle State Machine | `ProcessingStateMachineValidator`, `VALID_TRANSITIONS` | `AC-11` to `AC-15`, Scenario 08 |
| `INV-REL-PROC-04` | Concurrency-Safe Job Claiming & Fencing Protection | `ReliableProcessingServiceImpl.claimNextJob()`, `claimToken` | `AC-18`, Scenario 06 |
| `INV-REL-PROC-05` | Classified Failures & Exponential Backoff with Jitter | `FailureClassifier`, `computeNextAttempt()` | `AC-21` to `AC-25`, Scenario 11 |
| `INV-REL-PROC-06` | Scheduled Task Overlap Protection & Catch-Up Recovery | `app_processing_scheduled_locks`, `acquireScheduleLock()` | `AC-26` to `AC-30`, Scenario 14 |
| `INV-REL-PROC-07` | Bounded Resource Backpressure & Sensitive Payload Sanitization | `JobPayloadSanitizer`, Bounded Queue | `AC-31`, `AC-32`, Scenario 15 |
| `INV-REL-PROC-08` | Administrative Dead-Letter Replay & Auditor Zero-Mutation Guard | `SupportSecurityEvaluator`, `replayDeadLetter()` | `AC-33` to `AC-35`, Scenario 16 |

---

## 3. Background Job Lifecycle State Machine

```mermaid
stateDiagram-v2
    [*] --> QUEUED: enqueueJob()
    QUEUED --> CLAIMED: claimJob() [Lease granted]
    QUEUED --> CANCELLED: cancelJob() [Admin before start]

    CLAIMED --> RUNNING: workerStarts()
    CLAIMED --> QUEUED: leaseExpired() [Reclaimed]

    RUNNING --> SUCCEEDED: executionSuccess()
    RUNNING --> RETRY_WAIT: transientFailure() [attempt < max]
    RUNNING --> FAILED_PERMANENTLY: permanentFailure()
    RUNNING --> DEAD_LETTERED: attemptsExhausted()
    RUNNING --> QUEUED: workerCrashOrTimeout()

    RETRY_WAIT --> QUEUED: backoffExpired()
    RETRY_WAIT --> CANCELLED: adminCancel()

    DEAD_LETTERED --> QUEUED: replayDeadLetter() [Authorized admin]
    DEAD_LETTERED --> CANCELLED: discardDeadLetter()

    SUCCEEDED --> [*]
    FAILED_PERMANENTLY --> [*]
    CANCELLED --> [*]
```

