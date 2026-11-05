# Module 15 — Consent & Communication Policy

## 1. Authoritative Preference & Consent Model

The authoritative source of user notification preferences in `hyrrapp-notification-service` is the `notification_preferences` table (`NotificationPreference` entity, `NotificationPreferenceRepository`), enforced centrally by `NotificationConsentPolicyEvaluator`.

---

## 2. Purpose Classification (`CommunicationPurpose`)

`NotificationConsentPolicyEvaluator.classifyPurpose(NotificationType)` classifies every notification into one of five distinct communication purposes:

| Purpose Category | Mapped `NotificationType` Values | Consent & Policy Rule |
|---|---|---|
| **`ESSENTIAL_SECURITY_AND_COMPLIANCE`** | `COMPANY_SUSPENDED`, `VERIFICATION_ACTION_REQUIRED`, `VERIFICATION_SLA_BREACHED`, `EMAIL_VERIFICATION_COMPLETED` | **Mandatory Operational/Security Policy**: Delivered regardless of optional preference opt-outs (`MANDATORY_SECURITY_POLICY`). |
| **`RECRUITMENT_TRANSACTIONAL`** | `APPLICATION_CREATED`, `APPLICATION_STATUS_CHANGED`, `INTERVIEW_CREATED`, `INTERVIEW_RESCHEDULED`, `INTERVIEW_CANCELLED`, `INTERVIEW_COMPLETED`, `INTERVIEW_NO_SHOW` | Requires `enabled = true` and the corresponding category toggle (`applicationNotificationsEnabled`, `applicationStatusNotificationsEnabled`, `interviewNotificationsEnabled`). |
| **`SCHEDULE_AND_REMINDER`** | `INTERVIEW_REMINDER`, `CALENDAR_EVENT_CREATED`, `CALENDAR_EVENT_UPDATED`, `CALENDAR_EVENT_RESCHEDULED`, `CALENDAR_EVENT_CANCELLED`, `CALENDAR_EVENT_REMINDER`, `VERIFICATION_SLA_WARNING`, `VERIFICATION_ESCALATED` | Requires `enabled = true` and the corresponding reminder/calendar toggle (`interviewReminderNotificationsEnabled`, `calendarEventNotificationsEnabled`, `calendarReminderNotificationsEnabled`, `deadlineReminderNotificationsEnabled`). |
| **`VERIFICATION_WORKFLOW`** | `COMPANY_APPROVED`, `COMPANY_VERIFICATION_REJECTED`, `VERIFICATION_CASE_CREATED`, `VERIFICATION_COMPLETED`, etc. | Requires `enabled = true` and `verificationNotificationsEnabled = true`. |
| **`OPTIONAL_GENERAL_AND_SOCIAL`** | `GENERAL`, `COMPANY_INVITATION`, `NETWORK_NEW_FOLLOWER`, `NETWORK_COMPANY_FOLLOWER`, etc. | Requires `enabled = true` and `generalNotificationsEnabled = true`. |

---

## 3. Fail-Closed Behavior on Consent Store Outage

When `NotificationPreferenceRepository.findByUserId(userId)` throws an exception (e.g., database timeout or connection pool exhaustion):
- **Optional & Configurable Notifications** (`RECRUITMENT_TRANSACTIONAL`, `SCHEDULE_AND_REMINDER`, `VERIFICATION_WORKFLOW`, `OPTIONAL_GENERAL_AND_SOCIAL`): **Fail Closed** (`allowed = false`, `policySource = "FAIL_CLOSED_CONSENT_UNAVAILABLE"`, `suppressionReason = "CONSENT_SOURCE_UNAVAILABLE_FAIL_CLOSED"`). An unavailable consent store is never treated as implicit permission for optional communications.
- **Essential Security & Compliance Alerts** (`ESSENTIAL_SECURITY_AND_COMPLIANCE`): Permitted under `MANDATORY_SECURITY_POLICY_FALLBACK` so critical account security/suspension notices are not dropped during transient preference queries.

---

## 4. TOCTOU Protection & Consent Withdrawal Before Queued Retry

A classic Time-of-Check / Time-of-Use (TOCTOU) race occurs when:
1. A notification is created while `emailNotificationsEnabled = true`, and the initial email send fails transiently (`NotificationDeliveryRecord.status = FAILED`).
2. Before `NotificationReminderScheduler.retryFailedDeliveries()` runs, the user withdraws email consent (`emailNotificationsEnabled = false` or `enabled = false`) or the notification passes its `expiresAt` deadline.

### Implemented Control
- `NotificationReminderScheduler.retryFailedDeliveries()` calls `consentPolicyEvaluator.evaluateForRetry(targetUserId, notif)` immediately before invoking `emailNotificationService.retryDeliveryRecord(...)`.
- If consent was withdrawn or the notification expired, the delivery record is transitioned to `DeliveryStatus.SUPPRESSED` with `failureReason = "EMAIL_CONSENT_WITHDRAWN_BEFORE_RETRY"` (or `"NOTIFICATION_EXPIRED_BEFORE_RETRY"`), persisted, and skipped.
- Suppressed records are never falsely reported as `DELIVERED`.
- **Residual Race Window**: Once an external SMTP provider (`JavaMailSender.send`) has accepted a message over the network, it cannot be recalled; re-evaluation occurs immediately prior to the provider call outside any long-held database lock.

