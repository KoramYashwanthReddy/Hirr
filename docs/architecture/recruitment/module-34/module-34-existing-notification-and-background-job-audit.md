# Module 34 — Existing Notification & Background Job Audit

## 1. Overview and Executive Summary
An exhaustive audit was conducted across Modules 01 through 33 to evaluate the existing background job infrastructure, email delivery pipelines, notification preference stores, and consumer schedulers before implementing Module 34. The primary goal was to avoid architectural redundancy, reuse battle-tested distributed job claiming mechanisms, and seamlessly weave recruitment-specific background tasks and notifications into the platform.

## 2. Identified Infrastructure & Reuse Strategy

| Existing Component | Location | Capability & Status | Module 34 Integration Strategy |
|---|---|---|---|
| `BackgroundJobEntity` & `BackgroundJobRepository` | `com.hyrrapp.modules.jobs` | Durable PostgreSQL job queue with status, attempt tracking, leases, and fencing tokens | Reused as the single canonical storage engine for all recruitment jobs |
| `BackgroundJobOrchestrationEngine` | `com.hyrrapp.modules.jobs.service` | Multi-instance atomic claiming, lease renewal, exponential backoff with jitter, dead-letter routing | Reused as the core worker dispatch engine |
| `BackgroundJobSchedulerService` | `com.hyrrapp.modules.jobs.service` | One-time, delayed, and recurring job submission with idempotency protection | Reused for enqueueing recruitment jobs |
| `Notification` & `NotificationService` | `com.hyrrapp.modules.notification` | Multi-channel in-app notification creation and preference evaluation | Integrated for in-app alert delivery |
| `EmailCommunicationService` | `com.hyrrapp.modules.email` | Out-of-transaction asynchronous and template-driven email dispatch | Integrated for recruitment email communications |
| `OfferExpirationScheduler` | `com.hyrrapp.modules.recruitment.scheduler` | Time-based offer expiration cron trigger | Enhanced to coordinate with background job dispatching |
| `RecruitmentConsumerCoordinator` | `com.hyrrapp.modules.recruitment.consumer` | Canonical recruitment domain event dispatching and inbox deduplication | Reused to trigger `RecruitmentNotificationConsumer` |

## 3. Redundancy Prevention & Key Decisions
- **Zero Duplicate Schedulers:** No secondary scheduler or Quartz tables were created. All recruitment tasks (`RECRUITMENT_NOTIFICATION_DISPATCH`, `INTERVIEW_REMINDER_DISPATCH`, `OFFER_EXPIRATION_SCAN`, `RECRUITMENT_RETRY_PROCESSOR`, `RECRUITMENT_DEAD_LETTER_RECOVERY`) are registered into the canonical `JobHandlerRegistry`.
- **Durable Notification History:** A dedicated table `recruitment_notification_deliveries` was created to track the lifecycle of each delivery independently of volatile memory.
- **Preference Governance:** Integrated with `NotificationPreferenceRepository` while ensuring that legally required and contractual notices (e.g. offers, pre-hire verifications, final confirmations) bypass opt-out preferences.

