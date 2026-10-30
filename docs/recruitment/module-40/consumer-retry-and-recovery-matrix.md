# Consumer Retry and Recovery Matrix

## 1. Overview

HirrApp event consumers leverage the **Consumer Inbox Pattern** (`DefaultConsumerInboxService`) to guarantee effectively-once processing, transient fault recovery, poison pill isolation, and deterministic aggregate ordering.

---

## 2. Consumer Failure Mode & Recovery Matrix

| Consumer Class | Failure Mode | Error Classification | Immediate Action | Inbox State Transition | Retry Policy | Recovery Mechanism |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **`RecruitmentApplicationLifecycleProjectionConsumer`** | Database deadlock / lock timeout | **Transient** | Abort local transaction, release lease | `PROCESSING` $\to$ `RETRY_PENDING` | Bounded exponential backoff (up to 3 attempts) | Subsequent background worker re-claims from `RETRY_PENDING` |
| **`RecruitmentApplicationLifecycleProjectionConsumer`** | Malformed JSON / missing mandatory fields | **Permanent** | Log error, avoid infinite loop | `PROCESSING` $\to$ `QUARANTINED` | None (immediate quarantine) | Operator inspection via `/api/v1/recruiter/consumer-inbox` |
| **`RecruitmentOnboardingPrerequisiteConsumer`** | Downstream service timeout | **Transient** | Release worker lease | `PROCESSING` $\to$ `RETRY_PENDING` | Exponential backoff (initial 2s, factor 2) | Automated worker retry |
| **`RecruitmentOnboardingPrerequisiteConsumer`** | Pre-hire package already initialized | **Idempotent** | Skip duplicate creation | `PROCESSING` $\to$ `PROCESSED` | None | Returned existing workflow ID |
| **`RecruitmentCommunicationTriggerConsumer`** | SMTP / Email provider connection refusal | **Transient** | Enqueue notification retry record | `PROCESSING` $\to$ `PROCESSED` (Inbox) / `FAILED` (Delivery) | 3 retries via `RecruitmentRetryJobHandler` | Decoupled background job retry; canonical state unimpacted |
| **`RecruitmentAuditProjectionConsumer`** | Concurrent delivery race | **Concurrency** | Unique constraint catches collision | Return `CONCURRENT_ACTIVE` | Second worker safely yields | Active lease completes first delivery |
| **`DefaultSagaCoordinator`** | Participant step failure | **Workflow** | Reverse-order compensation | `RUNNING` $\to$ `COMPENSATING` $\to$ `COMPENSATED` | Per-step retry (max 3) | Reverse compensation executed on previous steps |

---

## 3. Transient vs Permanent Error Classification

The consumer inbox distinguishes errors via `isTransientError(Throwable)`:

* **Transient Errors**:
  - `java.net.SocketTimeoutException`
  - `java.io.IOException` (Connection reset / connection refused)
  - `org.springframework.dao.TransientDataAccessException`
  - `org.springframework.dao.DeadlockLoserDataAccessException`
  - `jakarta.persistence.OptimisticLockException`
  $\implies$ Rescheduled to `RETRY_PENDING` with exponential backoff.

* **Permanent Errors**:
  - `com.fasterxml.jackson.core.JsonParseException`
  - `java.lang.IllegalArgumentException`
  - `org.springframework.dao.DataIntegrityViolationException`
  - Schema incompatibility / missing required fields
  $\implies$ Immediately moved to `QUARANTINED` (poison-pill isolation).

