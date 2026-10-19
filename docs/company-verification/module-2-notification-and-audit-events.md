# Module 2 — Notification and Audit Events Integration

## 1. Overview
The verification engine integrates seamlessly with existing HirrApp audit and event mechanisms:
- [VerificationAuditLog](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/entity/VerificationAuditLog.java)
- [VerificationAuditLogRepository](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/repository/VerificationAuditLogRepository.java)
- [SuperAdminAuditLogService](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/service/SuperAdminAuditLogService.java)
- [NotificationService](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/notification/service/NotificationService.java)

## 2. Audited Workflow Events

| Action Event | Actor | Details Logged |
| :--- | :--- | :--- |
| `STAGE_STARTED` | Company User | `stageKey`, `stageName`, previous state (`NOT_STARTED`), new state (`IN_PROGRESS`). |
| `STAGE_DATA_SAVED` | Company User | `stageKey`, field count, draft timestamp. |
| `STAGE_SUBMITTED` | Company User | `stageKey`, declared payload, new state (`SUBMITTED`), case state (`UNDER_REVIEW`). |
| `STAGE_REVIEWED` | Reviewer | `stageKey`, decision (`APPROVED`), compliance remarks, reviewer ID. |
| `CORRECTIONS_REQUESTED` | Reviewer | `stageKey`, decision (`ACTION_REQUIRED`), action items, compliance remarks. |
| `STAGE_REJECTED` | Reviewer | `stageKey`, decision (`REJECTED`), formal rejection reason. |
| `STAGE_REOPENED` | Super Admin | `stageKey`, authorization justification, previous state (`COMPLETED`), new state (`IN_PROGRESS`). |
| `WORKFLOW_PUBLISHED` | Super Admin | Workflow `code`, `versionNumber`, `changeSummary`, stage count. |

## 3. Dispatched Notifications

| Trigger Event | Recipient | Delivery Channel | Notification Template / Content |
| :--- | :--- | :--- | :--- |
| Stage Submitted | Hirr Compliance Review Queue | In-App / Review Dashboard | "New verification submission: Stage {stageName} submitted by Company {companyName}." |
| Corrections Requested | Company Owner | In-App + Email | "Action Required on Verification: Hirr compliance team requested corrections for stage {stageName}. Remarks: {remarks}" |
| Stage Approved | Company Owner | In-App + Email | "Stage Verified: {stageName} has been approved." |
| Verification Complete (Final Activation) | Company Owner & Team | In-App + Email | "Congratulations! Your company verification is complete. Corporate recruitment features are now active." |
| Stage / Case Rejected | Company Owner | In-App + Email | "Company verification decision: Verification rejected. Reason: {reason}" |

## 4. Reliability & Idempotency
- Notifications are non-blocking; failures in email transport or notification providers do not roll back the database transaction or corrupt workflow state.
- Duplicate event firing is suppressed by idempotent status checks before event dispatch.
