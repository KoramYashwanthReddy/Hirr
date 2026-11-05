# Audit & Notification Integration

## 1. Audit Trail Logging

Every critical security and moderation transition is audited through `SuperAdminAuditLogService`:

| Action Name | Target Type | Severity | Description |
| :--- | :--- | :--- | :--- |
| `EMPLOYER_VERIFICATION_SUBMITTED` | `COMPANY` / `USER` | `MEDIUM` | Verification request submitted with registration number and evidence |
| `EMPLOYER_VERIFICATION_REVIEWED` | `COMPANY` / `USER` | `HIGH` | Decision recorded (`VERIFIED`, `REJECTED`, `SUSPENDED`) with auditor notes |
| `JOB_FRAUD_REPORT_SUBMITTED` | `JOB` | `MEDIUM` | Candidate filed fraud report with classified category and reference code |
| `JOB_MODERATION_ALLOW_PUBLICATION`| `JOB` | `HIGH` | Moderator approved listing and cleared risk override |
| `JOB_MODERATION_PAUSE_LISTING` | `JOB` | `HIGH` | Listing paused due to policy investigation |
| `JOB_MODERATION_REJECT_LISTING` | `JOB` | `CRITICAL` | Listing rejected permanently |

---

## 2. Real-Time Notification Delivery

Notifications are dispatched asynchronously via `NotificationService`:
1. **To Employer**:
   - `VERIFICATION_STATUS_CHANGED`: Dispatched when company verification is approved, rejected, or suspended.
   - `JOB_MODERATION_ACTION`: Dispatched when a posting is paused or cleared by the trust and safety team.
2. **Idempotency**:
   Notification commands include deterministic idempotency keys:
   `"verif-decision-" + requestId + "-" + decision.name()`
   `"mod-action-" + jobId + "-" + action.name() + "-" + timeBucket`

