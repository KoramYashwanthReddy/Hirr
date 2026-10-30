# Module 34 — Scheduled Recruitment Operations

## 1. Scheduled Operations Coordinator
The `RecruitmentBackgroundJobScheduler` orchestrates time-based recruitment activities:

```java
@Scheduled(fixedDelayString = "${hyrrapp.recruitment.jobs.dispatch-interval-ms:5000}")
public int runPendingJobDispatcher();

@Scheduled(cron = "${hyrrapp.recruitment.jobs.interview-reminder-cron:0 */30 * * * *}")
public void scheduleInterviewReminders();

@Scheduled(cron = "${hyrrapp.recruitment.jobs.offer-expiration-cron:0 */15 * * * *}")
public void scheduleOfferExpirationScan();

@Scheduled(cron = "${hyrrapp.recruitment.jobs.retry-cron:0 */10 * * * *}")
public void scheduleRetryProcessing();

@Scheduled(fixedDelayString = "${hyrrapp.recruitment.jobs.lease-recovery-interval-ms:60000}")
public int recoverStaleLeases();
```

## 2. Dynamic Operational Controls
- Schedulers run at configurable intervals without hardcoded magic numbers.
- Rather than executing heavy logic directly in the scheduler thread, the scheduler enqueues a background job (`scheduleOneTimeJob`) with idempotency keys based on time windows.
- Multiple application instances can have the cron enabled; due to the unique time-windowed idempotency key (e.g. `offer-expiration-scan-{window}`), only one instance will successfully insert the job, preventing duplicate sweeps.

