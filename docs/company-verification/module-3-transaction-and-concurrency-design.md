# Module 3 — Transaction and Concurrency Design

## Transaction Boundaries and ACID Guarantees
All state modifications across cases, stages, reviews, and audit events execute within atomic Spring `@Transactional` boundaries. Partial or inconsistent states are prevented through database transaction rollbacks.

---

## Concurrency and Locking Strategy

### 1. Optimistic Locking on Root Case Entities
`CompanyVerificationCase` defines an optimistic locking column:
```java
@Version
@Column(name = "version", nullable = false)
@Builder.Default
private Long version = 0L;
```
- **Scenario**: When two compliance officers attempt to review the same case simultaneously, or when an applicant submits additional documentation while a reviewer is rendering an adjudication, Hibernate verifies that `version` matches.
- **Outcome**: The second concurrent update detects the version increment and throws an `OptimisticLockException`, preventing race conditions and lost updates without holding long-lived database row locks.

### 2. Transactional Atomicity on Stage Review
When a compliance officer submits a stage decision via `reviewStage`:
```
+-------------------------------------------------------------+
|               TRANSACTION BOUNDARY BEGIN                    |
|                                                             |
|  1. Validate reviewer permissions & anti-self-approval      |
|  2. Load CompanyVerificationCase and VerificationStage      |
|  3. Transition stage.status -> COMPLETED / ACTION_REQUIRED  |
|  4. Persist VerificationReview (internal + applicant note)  |
|  5. Append VerificationAuditEvent (previous -> new status)  |
|  6. If all mandatory stages complete:                       |
|     - Transition case.status -> APPROVED                   |
|     - Transition company.status -> ACTIVE                   |
|     - Unlock enterprise recruitment features               |
|                                                             |
|               TRANSACTION COMMIT / ROLLBACK                 |
+-------------------------------------------------------------+
```
If any step fails (e.g. audit event persistence error, foreign key constraint violation, notification dispatch issue), the entire transaction rolls back. A company never enters an approved state without its stage, review, and audit records being safely committed.

### 3. Read-Only Transaction Optimizations
Query methods (such as `getStageDetails`, `getWorkflowHistory`, `getArchitectureOverview`) are marked with `@Transactional(readOnly = true)`. This eliminates dirty checking overhead in Hibernate and enables database read-replica routing where configured.
