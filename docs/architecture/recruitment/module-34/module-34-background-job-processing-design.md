# Module 34 — Background Job Processing Design

## 1. Background Processing Engine
The background execution system is designed to provide high throughput, multi-instance concurrency safety, and guaranteed at-least-once execution for long-running or retryable recruitment operations.

### 2. Registered Recruitment Job Handlers
All background job types are registered in `JobHandlerRegistry`:

| JobType | Handler Class | Description |
|---|---|---|
| `RECRUITMENT_NOTIFICATION_DISPATCH` | `RecruitmentNotificationDispatchJobHandler` | Asynchronous email and SMS dispatch with fallback |
| `INTERVIEW_REMINDER_DISPATCH` | `InterviewReminderJobHandler` | Revalidates upcoming interviews and issues reminders |
| `OFFER_EXPIRATION_SCAN` | `OfferExpirationJobHandler` | Inspects pending offers past deadline and updates status |
| `RECRUITMENT_RETRY_PROCESSOR` | `RecruitmentRetryJobHandler` | Sweeps failed deliveries eligible for retry |
| `RECRUITMENT_DEAD_LETTER_RECOVERY` | `RecruitmentDeadLetterRecoveryJobHandler` | Inspects and audits permanently failed jobs |

### 3. Execution Lifecycle Phases
1. **Phase 1: Atomic Claim (Short Transaction):** Worker claims a batch of jobs by setting `status = RUNNING`, assigning a unique `claimToken`, and setting a lease expiration (`claimUntil = now + 60s`).
2. **Phase 2: Handler Execution (Out of Transaction):** `JobHandler.execute(JobExecutionContext)` is invoked outside of database locks. Network I/O and external service calls take place here.
3. **Phase 3: Outcome Persistence (Short Transaction):** Status is updated to `SUCCEEDED`, `RETRY_WAIT`, or `DEAD_LETTER` with fencing token validation.

