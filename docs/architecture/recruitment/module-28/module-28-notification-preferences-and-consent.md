# Module 28: Candidate, Recruiter & Interview Communication Management
## Notification Preferences & Consent Management

### 1. Overview
HirrApp balances candidate communication consent with corporate hiring compliance. Candidates have full control over optional correspondence, marketing messages, and promotional notifications. However, critical legal documents and schedule alterations require mandatory delivery to satisfy employment audit standards.

---

### 2. Candidate Preference Schema
Module 28 integrates with `NotificationPreference` (`notification_preferences` table):
- `enabled`: Global switch enabling or disabling optional notifications.
- `inAppNotificationsEnabled`: Toggles interactive in-app notifications.
- `emailNotificationsEnabled`: Toggles delivery to user's registered email.
- `interviewNotificationsEnabled`: Specific toggle for interview events.
- `applicationNotificationsEnabled`: Specific toggle for application progress.

---

### 3. Mandatory Safeguards & Bypass Rules

To prevent legal risks (such as a candidate missing a formal job offer expiration, interview cancellation, or compliance background check deadline), the following communication categories **CANNOT** be opted out of:

| Category | Reason for Mandatory Bypass |
|---|---|
| `OFFER_NOTIFICATION` | Legally binding employment contract with legal acceptance timeline. |
| `OFFER_REMINDER` | Prevents forfeiture of job offer due to impending deadline. |
| `FINAL_HIRING_CONFIRMATION` | Required proof of completed hiring authorization and employment confirmation. |
| `INTERVIEW_SCHEDULE_CHANGE` | Prevents wasted recruiter and candidate time caused by missed reschedules. |
| `INTERVIEW_CANCELLATION` | Immediate notice that an interview is no longer taking place. |
| `PRE_HIRE_VERIFICATION` | Regulatory prerequisite for background checks and identity verification. |
| `PRE_HIRE_ADDITIONAL_INFO` | Essential compliance information required to complete hiring. |

---

### 4. Opt-Out Evaluation Logic
For all non-essential categories (such as `GENERAL_CORRESPONDENCE` and standard `APPLICATION_STATUS` queries):
1. If `pref.isEnabled() == false`, or both email and in-app channels are disabled:
   - Delivery is suppressed.
   - The communication entity is saved with `deliveryStatus = CANCELLED`.
   - `failureReason = "Candidate opted out of non-essential recruitment notifications"`.
2. If only one channel is disabled (e.g. `emailNotificationsEnabled == false` while `inAppNotificationsEnabled == true`), delivery gracefully falls back to the permitted channel without cancelling the message.

