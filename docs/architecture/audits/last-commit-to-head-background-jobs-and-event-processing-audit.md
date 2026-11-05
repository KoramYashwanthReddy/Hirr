# Report 5 — Background Jobs and Event Processing Audit

**Document ID:** HIRR-AUDIT-NOTIF-05  
**Target Ecosystem:** HirrApp Notification & Email Microservices Ecosystem  
**Audit Scope:** Schedulers, Background Workers, Event Consumer Inbox, Outbox & Dead-Letter Handling  
**Date of Audit:** October 31, 2026  
**Auditor Lead:** Distributed Systems Architect & Lead Engineer  

---

## 1. Background Schedulers and Job Orchestration (Module 24)

The notification microservice coordinates asynchronous workloads through `BackgroundJobSchedulerService` and `BackgroundJobExecutionService`.

### 1.1 Scheduled Workflows Inventory

| Job Name | Frequency / Cron | Target Service Method | Idempotency Key / Lock | Purpose |
| :--- | :--- | :--- | :--- | :--- |
| **Digest Dispatcher** | Every 15 minutes (`*/15 * * * *`) | `NotificationDigestService.processPendingDigests()` | `lock:job:digest_dispatch` | Aggregates and sends accumulated daily/weekly digests |
| **Delivery Retry Sweeper** | Every 2 minutes (`0 */2 * * * *`) | `EmailDeliveryService.retryFailedDeliveries()` | `lock:job:email_retry` | Retries transient delivery failures with exponential backoff |
| **Stale Lock / Job Reclaimer** | Every 5 minutes (`0 */5 * * * *`) | `BackgroundJobExecutionService.reclaimStaleJobs()` | `lock:job:stale_reclaim` | Reclaims jobs stuck in `IN_PROGRESS` beyond timeout (10 min) |
| **Data Retention Purge** | Daily at 02:00 (`0 0 2 * * *`) | `NotificationRetentionService.purgeExpiredNotifications()` | `lock:job:retention_purge` | Purges read notifications exceeding configured retention policy |
| **Dead-Letter Monitor** | Every 10 minutes (`0 */10 * * * *`) | `BackgroundJobExecutionService.evaluateDeadLetters()` | `lock:job:dlq_monitor` | Alerts operations when unrecoverable job count exceeds threshold |

### 1.2 Concurrency & Distributed Locking
In a multi-instance microservice deployment (e.g. 3 replicas behind a load balancer), concurrent execution of schedulers risks duplicate email dispatches.
- **Lock Implementation:** Uses Redis-backed distributed locks (`StringRedisTemplate` with atomic `SET NX EX`).
- **Lock Expiration:** Locks acquire a 60-second TTL to prevent permanent deadlock if an instance crashes during job execution.
- **Audit Assessment:** Functional and resilient; recommended to standardize on ShedLock abstraction for declarative `@SchedulerLock` annotations during Phase 2.

---

## 2. Event Ingestion & Consumer Inbox Pattern (Module 13)

### 2.1 Consumer Inbox Architecture
To achieve exactly-once event processing semantics from upstream publishers (Application Service, Billing Service, Identity Service), the service implements the **Transactional Consumer Inbox Pattern**:
1. When a domain event arrives (e.g. `UserRegisteredEvent`, `ApplicationStatusChangedEvent`), it is received by `NotificationDomainEventConsumer`.
2. The consumer queries `NotificationInboxEventRepository` by `eventId` (idempotency key).
3. If an entry exists with status `PROCESSED`, the incoming event is acknowledged and discarded immediately.
4. If new, an entry is persisted with status `RECEIVED` within the local database transaction.
5. Following successful business logic execution, status is updated to `PROCESSED`.

```
[Broker / Kafka / Redis PubSub]
           │
           ▼
[NotificationDomainEventConsumer]
           │
           ├──▶ [Query inbox_events by event_id]
           │       ├──▶ Found PROCESSED? ──▶ Acknowledge & Skip (Deduplicated)
           │       └──▶ Not Found? ──▶ Insert RECEIVED
           ▼
[Process Notification & Template]
           ▼
[Update inbox_events -> PROCESSED]
```

### 2.2 Transactional Outbox Pattern
For events published by the notification microservice (e.g. `NotificationDeliveredEvent`, `EmailBouncedEvent`), messages are written to an `outbox_events` table within the primary database transaction before being dispatched asynchronously by `NotificationOutboxDispatcherService`.

---

## 3. Dead-Letter Handling & Poison Pill Protection

### 3.1 Retry Limits & Exponential Backoff
- Maximum automatic retry attempts: **3**.
- Backoff progression: Attempt 1 (+30s), Attempt 2 (+120s), Attempt 3 (+600s), with randomized jitter (0–20%).
- If the 3rd attempt fails, the job/delivery record transitions to `FAILED_DEAD_LETTER`.

### 3.2 Operational DLQ Management API
`AdminBackgroundJobController` exposes secure operational endpoints for SREs:
- `GET /api/admin/background-jobs/dead-letter` — Lists all quarantined dead-letter records with stack traces and payload inspection.
- `POST /api/admin/background-jobs/dead-letter/{id}/replay` — Resets attempt counter and re-queues the job for execution.
- `DELETE /api/admin/background-jobs/dead-letter/{id}` — Permanently dismisses a poison-pill job with mandatory audit logging.
