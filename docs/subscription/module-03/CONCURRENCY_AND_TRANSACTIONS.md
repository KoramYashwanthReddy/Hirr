# HirrApp Subscription Platform — Module 03: Concurrency & Transaction Management

## 1. Concurrency Model

Subscription state transitions handle critical customer account and billing status changes. Concurrent operations—such as an automated renewal callback colliding with a user cancellation request, or two administrators executing concurrent actions—must not corrupt the subscription state.

---

## 2. Concurrency Controls Implemented

### A. Optimistic Locking
The [`Subscription`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/entity/Subscription.java) entity utilizes JPA `@Version private Long version;`.
* Any concurrent write detects a stale entity version, resulting in an `OptimisticLockException` / `ObjectOptimisticLockingFailureException`.
* [`SubscriptionLifecycleService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/service/SubscriptionLifecycleService.java) translates conflicting transitions into [`SubscriptionLifecycleConflictException`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/domain/exception/SubscriptionLifecycleConflictException.java) which maps cleanly to HTTP `409 Conflict`.

### B. Pessimistic Locking on Critical Paths
For batch processes (such as automated renewals in `SuperAdminBillingService.processRenewalBatch`), subscriptions eligible for renewal are locked using pessimistic read/write locks or re-queried by primary key immediately prior to executing the lifecycle transition to prevent racing with user-initiated cancellation.

### C. Idempotency Support
When an operation requests a transition where `currentStatus == targetStatus`, the transition policy treats it as a successful no-op rather than an error. This prevents transient network retries from failing or triggering duplicate event emissions.

---

## 3. Transaction Boundaries

1. **Service-Level `@Transactional`**:
   Every lifecycle mutation in `SubscriptionLifecycleService` is annotated with `@Transactional`. If any validation fails (e.g., transition policy rejected, entity constraint violation), the transaction rolls back cleanly, ensuring that:
   * No partial timestamp updates are committed.
   * No audit log claims a failed transition succeeded.
   * No invalid domain event is published to downstream listeners.
2. **Audit Log Persistence**:
   Audit records are persisted through [`SuperAdminBillingAuditLogRepository`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/repository/SuperAdminBillingAuditLogRepository.java) within the lifecycle transaction, guaranteeing atomic consistency between state change and audit log history.
