# Module 24 — Reminders and Notification Integration Architecture

## 1. Executive Summary & Purpose

Module 24 connects background job scheduling to the HirrApp notification pipeline. When jobs mature (e.g. `INTERVIEW_REMINDER`, `CANDIDATE_ACTION_REMINDER`, `DIGEST_DISPATCH`, `QUIET_HOURS_RELEASE`), they must not blindly fire notifications. In real-world enterprise recruiting platforms, hours or days may elapse between when a reminder is initially scheduled and when it is due for execution. During that gap:
- A candidate or recruiter might update their notification preferences or revoke communication consent (Module 15 / Module 23).
- An email address could have bounced, received a spam complaint, or been added to a tenant suppression list (Module 22).
- The user's timezone may currently be within quiet hours (Module 23).
- The interview or application event could have already been cancelled or completed.

The integration implemented in `BackgroundJobExecutionService` executes a strict, multi-stage pre-dispatch evaluation pipeline before generating any persistent notification records.

---

## 2. Integrated Pre-Dispatch Pipeline

The diagram below details the sequential checks executed prior to notification dispatch:

```mermaid
flowchart TD
    Start(["Job Execution Started\n(Status: RUNNING)"]) --> CheckSuppression{"1. Suppression Check\n(Module 22)"}
    
    CheckSuppression -- "Suppressed / Bounced" --> TerminateSuppressed["Mark Job TERMINAL_SUPPRESSED\nRecord Failure in Execution Audit\nDo NOT Dispatch"]
    CheckSuppression -- "Clean" --> CheckConsent{"2. Consent & Policy Check\n(Module 15 / 17)"}
    
    CheckConsent -- "Opted-out / Revoked" --> TerminateConsent["Mark Job TERMINAL_UNCONSENTED\nRecord Reason in Audit Log\nDo NOT Dispatch"]
    CheckConsent -- "Consented" --> CheckQuietHours{"3. Quiet Hours Check\n(Module 23)"}
    
    CheckQuietHours -- "Active Quiet Window" --> DeferJob["Throw QuietHoursDeferralException\nCompute Resume Time in Target TZ\nReschedule Job to Quiet Window End"]
    CheckQuietHours -- "Outside Quiet Window" --> Dispatch["4. Idempotent Notification Dispatch\n(NotificationService / Outbox)\nKey: job.idempotencyKey"]
    
    Dispatch --> MarkSuccess["Mark Job COMPLETED\nRecord Execution Audit Log\nCommit Transaction"]
```

---

## 3. Pre-Flight Verification Components

### 3.1 Suppression Enforcement (Module 22)
Before dispatching any email-backed reminder, `BackgroundJobExecutionService` queries `EmailSuppressionAndRecoveryService`:
```java
SuppressionEvaluationResult suppression = suppressionService.evaluateSuppression(
    recipientEmail, 
    job.getTenantId(), 
    "SCHEDULE_AND_REMINDER"
);
if (suppression.isSuppressed()) {
    log.warn("Job {} recipient {} is suppressed: {}", job.getId(), recipientEmail, suppression.getDiagnosticMessage());
    throw new TerminalJobException(FailureClassification.SUPPRESSED_OR_UNCONSENTED, 
        "Recipient suppressed: " + suppression.getDiagnosticMessage());
}
```
If a recipient is suppressed due to hard bounces, spam complaints, or administrative blocks, the job immediately enters a terminal failed state with `FailureClassification.SUPPRESSED_OR_UNCONSENTED`. No retries are scheduled, preserving sender reputation and downstream email quota.

### 3.2 Consent and Privacy Policy Verification (Module 15)
Consent cannot be assumed from the time of scheduling. `BackgroundJobExecutionService` verifies candidate consent via `NotificationConsentPolicyEvaluator`:
```java
NotificationType notificationType = mapJobTypeToNotificationType(job.getJobType());
NotificationConsentPolicyEvaluator.ConsentEvaluation consent = consentPolicyEvaluator.evaluate(
    job.getRecipientUserId(),
    job.getTenantId(),
    notificationType,
    ChannelType.EMAIL
);
if (!consent.allowed()) {
    throw new TerminalJobException(FailureClassification.SUPPRESSED_OR_UNCONSENTED,
        "Recipient consent revoked or disallowed: " + consent.reason());
}
```
If the candidate has revoked consent for recruitment or interview reminders, dispatch is halted and permanently recorded without error retries.

### 3.3 Quiet Hours Deferral & Auto-Rescheduling (Module 23)
For non-critical notifications, user quiet hours must be respected according to the user's localized timezone:
```java
QuietHoursEvaluationService.QuietHoursDecision quietDecision = 
    quietHoursEvaluationService.evaluateQuietHours(job.getRecipientUserId(), job.getTenantId(), now);

if (quietDecision.inQuietHours()) {
    Instant nextAllowed = quietDecision.quietHoursEnd();
    throw new QuietHoursDeferralException(nextAllowed, "Quiet hours active until " + nextAllowed);
}
```
When caught by `BackgroundJobSchedulerService`:
1. The execution is marked deferred.
2. The job's `scheduledAt` timestamp is updated to the end of the quiet hours window.
3. The job status transitions back to `SCHEDULED` with its `fencingToken` incremented, ready to be dispatched as soon as the user's morning window opens.

---

## 4. Idempotent Notification Dispatch

To prevent duplicate reminders in the event of worker timeouts or network reconnects, `BackgroundJobExecutionService` derives a deterministic idempotency key:

```java
String idempotencyKey = job.getIdempotencyKey() != null 
    ? job.getIdempotencyKey() 
    : "job-dispatch-" + job.getId();

CreateNotificationRequest request = CreateNotificationRequest.builder()
    .tenantId(job.getTenantId())
    .recipientUserId(job.getRecipientUserId())
    .recipientEmail(recipientEmail)
    .type(notificationType)
    .title(job.getTitle())
    .body(job.getPayload())
    .priority(job.getPriority())
    .idempotencyKey(idempotencyKey)
    .build();

notificationService.createNotification(request);
```

Because `NotificationService` and the `notifications` table enforce unique constraints on `idempotency_key`, duplicate job triggers cannot create duplicate inboxes or duplicate outbox email dispatches.

---

## 5. Supported Job Types and Target Notification Mappings

| Scheduled Job Type | Notification Domain Type | Default Priority | Category | Handling Behavior |
|:---|:---|:---|:---|:---|
| `INTERVIEW_REMINDER` | `INTERVIEW_SCHEDULED` | `HIGH` | Recruitment | Respects quiet hours unless marked `CRITICAL`; full suppression and consent check. |
| `CANDIDATE_ACTION_REMINDER` | `APPLICATION_STATUS_CHANGED` | `NORMAL` | Candidate Workflow | Deferrable by quiet hours; requires explicit candidate marketing/reminder consent. |
| `DIGEST_DISPATCH` | `DIGEST` | `LOW` | System / Digest | Triggers batch digest compiler; delivered via outbox. |
| `QUIET_HOURS_RELEASE` | *Dynamic based on payload* | `NORMAL` | Dynamic | Flushes previously queued notifications held during nighttime. |
| `DELIVERY_RETRY` | *Dynamic based on payload* | `HIGH` | Infrastructure | Retries transiently failed email/SMS delivery tasks. |
| `ESCALATION_REMINDER` | `VERIFICATION_ESCALATED` | `CRITICAL` | Compliance / Admin | Bypasses quiet hours; alerts hiring managers or administrators of overdue actions. |

---

## 6. Verification and Test Evidence

In `Module24BackgroundJobSchedulingAndRecoveryTest.java`:
- **Scenario 3 (`testJobExecutionWithSuppressionCheck`)**: Proves that when a recipient email is registered in the suppression list, the job halts with `SUPPRESSED_OR_UNCONSENTED` and produces zero notification outbox rows.
- **Scenario 4 (`testJobExecutionWithConsentCheck`)**: Confirms that when user consent is revoked for a notification category, the job terminates without retrying.
- **Scenario 5 (`testJobExecutionWithQuietHoursDeferral`)**: Validates that a job firing within a quiet hours window is automatically deferred and rescheduled to `quietHoursEnd()`.
- **Scenario 2 (`testJobExecutionSuccessWithFencingToken`)**: Validates successful end-to-end dispatch when all pre-dispatch policies pass.

