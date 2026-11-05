# Module 41: Locking Strategies & Transaction Analysis

## 1. Concurrency Control Architecture

HirrApp uses a deliberate, tiered combination of **Optimistic Locking (`@Version`)**, **Pessimistic Locking (`SELECT ... FOR UPDATE`)**, and **PostgreSQL Unique Constraints**.

```
+-------------------------------------------------------------------------------+
|                             INCOMING CONCURRENT REQUEST                       |
+-------------------------------------------------------------------------------+
                                        |
                   +--------------------+--------------------+
                   |                                         |
         [Low Contention Path]                    [High Contention Path]
                   |                                         |
     (Application Status, Offers)               (Job Applications, Hiring)
                   |                                         |
                   v                                         v
       +-----------------------+                 +-----------------------+
       |   Optimistic Lock     |                 |   Pessimistic Lock    |
       |     (@Version)        |                 |   (FOR UPDATE)        |
       +-----------------------+                 +-----------------------+
                   |                                         |
                   v                                         v
       OptimisticLockingFailure                  Row Lock Acquired /
       triggers clean abort                      Serialized Sequence
                   |                                         |
                   +--------------------+--------------------+
                                        |
                                        v
                       +---------------------------------+
                       |    PostgreSQL Database Invariants|
                       |    (Partial Unique Indexes)     |
                       +---------------------------------+
```

---

## 2. Granular Locking Breakdown

### 2.1 Optimistic Locking (`@Version`)
Used for entities with moderate update volume where concurrent conflict probability is low to medium, and immediate rollback with optimistic error reporting is appropriate:
* **`JobApplication`**: `@Version private Long version;` prevents concurrent stage transitions (e.g., recruiter shortlisting while hiring manager rejects).
* **`JobOffer`**: `@Version private Long version;` prevents race conditions between candidate acceptance and automated expiration workers.
* **`Interview`**: `@Version private Long version;` prevents simultaneous reschedule and cancel operations.

### 2.2 Pessimistic Locking (`SELECT ... FOR UPDATE`)
Used for critical synchronization bottlenecks where concurrent attempts must queue or serialize deterministically to prevent invariant violations:
* **`JobPostingRepository.findByIdForUpdate(Long id)`**: Acquired before checking duplicate application limits and incrementing `applications_count`. Prevents race conditions on job posting counters and ensures consistent eligibility evaluation.
* **`JobApplicationRepository.findByIdForUpdate(Long id)`**: Acquired in `HiringDecisionEngineImpl.submitDecision` before querying active hiring decisions. Guarantees that only one hiring decision can be active and not superseded.

### 2.3 Non-Blocking Batch Claiming (`FOR UPDATE SKIP LOCKED`)
Used in asynchronous outbox processing:
* **`OutboxEventRepository.findBatchForProcessing(...)`**:
  ```sql
  SELECT e FROM OutboxEvent e
  WHERE e.status = 'PENDING' AND e.availableAt <= :now
  ORDER BY e.occurredAt ASC
  ```
  With PostgreSQL native `FOR UPDATE SKIP LOCKED`, multiple background workers poll the same outbox table simultaneously without waiting on locks or producing duplicate message dispatches.

---

## 3. Transaction Boundary Isolation

### 3.1 Auxiliary Services (`REQUIRES_NEW`)
* Auxiliary operations (such as queuing email communications, writing consumer audit records, or recording background metrics) must run in isolated transactional contexts (`Propagation.REQUIRES_NEW`).
* This architectural isolation guarantees that any transient notification provider failure or network glitch cannot mark the primary business transaction (such as candidate application submission or offer acceptance) as rollback-only.

