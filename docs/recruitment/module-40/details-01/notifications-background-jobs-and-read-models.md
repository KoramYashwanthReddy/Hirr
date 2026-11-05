# Notifications, Background Jobs and Read-Model Recovery

## 1. Overview

A fundamental architectural guarantee verified in Module 40 is that **downstream notifications, background schedulers, and read-model projections must not mutate or reverse authoritative recruitment state**.

Authoritative recruitment entities (`JobApplication`, `JobOffer`, `Interview`, `HiringDecision`) are committed in core transactional boundaries. Secondary systems (e.g. email dispatches, reporting tables, materialized views) are asynchronously updated.

---

## 2. Decoupled Notification Resilience

- **Guaranteed Isolation**:
  - As verified in `test16_17_DownstreamNotificationAndAnalyticsFailurePreservesAuthoritativeState()`, if an email server is down or returns a connection timeout when an application is shortlisted or an offer is delivered, the `JobApplication` or `JobOffer` status remains committed.
  - The notification delivery attempt is recorded with status `FAILED` in `notification_delivery_attempts`.
- **Automated Retry Processing**:
  - `RecruitmentRetryJobHandler` periodically scans for eligible failed notification attempts (`status = 'FAILED'`, `attempt_count < 3`).
  - Exponential backoff delays re-attempts, preventing mail server swamping.
  - If retries are exhausted, the notification is flagged for operator inspection without impacting candidate pipeline progression.

---

## 3. Analytics & Read-Model Projection Failure Isolation

- **Non-Blocking Projections**:
  - The recruitment analytics read models (`recruitment_analytics_daily`, `recruiter_performance_metrics`) consume events published to Kafka or the internal event bus.
  - A projection failure (e.g. database query timeout or deadlock on read tables) does not trigger a rollback of the originating application state transition.
- **Consumer Inbox Tracking**:
  - The projection consumer uses `DefaultConsumerInboxService` to record its progress.
  - Failures are recorded as `RETRY_PENDING`, allowing asynchronous replay without generating inconsistent counts.

---

## 4. Background Job Crash Recovery & Lease Management

- **Lease Fencing Tokens**:
  - Long-running background jobs (e.g., `OFFER_EXPIRATION_SCAN`, `RECRUITMENT_DEAD_LETTER_RECOVERY`) obtain time-bounded leases.
  - If a worker node abruptly crashes during execution, `BackgroundJobOrchestrationEngine` recovers abandoned claims upon lease expiration (`claimUntil < now()`).
  - Stale worker execution is fenced by version checking, preventing dual execution.

