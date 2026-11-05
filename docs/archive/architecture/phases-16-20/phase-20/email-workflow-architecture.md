# Module 20 — Email Workflow Architecture

## 1. Executive Summary

Module 20 connects HirrApp's authentication, identity, account recovery, recruitment (application and interview), and administrative governance workflows to the notification platform in `services/hyrrapp-notification-service`.

Rather than scattering direct SMTP or template-rendering calls across domain controllers, all business workflows route through a unified, event-aware orchestration layer:
- [`EmailWorkflowType`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/workflow/EmailWorkflowType.java): Canonical catalog of 16 workflows across Authentication & Identity, Account Recovery, Recruitment Applications, Recruitment Interviews, and Administrative Governance.
- [`NotificationEmailWorkflowOrchestrator`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/workflow/NotificationEmailWorkflowOrchestrator.java): Central orchestrator integrating Module 12/14 persistence, Module 13 idempotency and aggregate-version ordering, Module 15 consent & privacy sanitization, Module 17 policy evaluation, Module 19 active `PUBLISHED` template resolution, and Module 18 accessible HTML/plain-text rendering.
- [`AccountRecoveryAndVerificationWorkflowService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/workflow/AccountRecoveryAndVerificationWorkflowService.java): Cryptographic single-use, SHA-256 hashed, time-bounded verification and password-reset token lifecycle with anti-enumeration responses, replay protection, cross-account protection, and per-account rate limiting.

---

## 2. End-to-End Workflow Pipeline

```
Business Event / Internal Service Trigger
  │  (EventEnvelope / IngestedDomainEvent / InternalNotificationController)
  ▼
1. Confidential Field Sanitization & Tenant Boundary Check
  │  - Strips internalNotes, recruiterNotes, privateAssessment, interviewerNotes,
  │    internalCancellationReason, password, rawToken, etc.
  │  - Rejects cross-tenant recipient mismatches (AccessDeniedException).
  ▼
2. No-Op State Transition & Stale Aggregate Version Guard
  │  - Suppresses APPLICATION_STATUS_CHANGED where previousState == newState.
  │  - Suppresses out-of-order/superseded aggregate versions (SUPPRESSED_STALE_EVENT).
  ▼
3. Idempotency Guard
  │  - Checks notificationRepository.findByIdempotencyKey(...).
  │  - Returns DEDUPLICATED_ALREADY_PROCESSED on duplicate event replay.
  ▼
4. Module 17 Policy & Module 15 Consent Evaluation
  │  - Evaluates NotificationPolicyService + NotificationConsentPolicyEvaluator.
  │  - Essential security/account-recovery workflows (ESSENTIAL_SECURITY_AND_COMPLIANCE)
  │    cannot be disabled by optional general/marketing opt-out.
  ▼
5. Module 19 Active PUBLISHED Template Resolution
  │  - Resolves EmailTemplateStudioService.resolveActivePublishedVersion(templateKey, locale).
  │  - Strictly ignores unvalidated DRAFT, VALIDATION_FAILED, or ARCHIVED versions.
  ▼
6. Module 18 Deterministic Rendering & Truthful Delivery Status Recording
  │  - Renders accessible HTML5 + plain-text via EmailTemplateRenderingEngine.
  │  - Records truthful status: DELIVERED vs SIMULATED_DELIVERY_DISABLED vs SUPPRESSED_*.
```

---

## 3. Canonical Workflow Catalog (`EmailWorkflowType`)

| Workflow Key | Category | NotificationType | CommunicationPurpose | Canonical Template Key | Essential Non-Opt-Out |
|---|---|---|---|---|---|
| `WF_AUTH_REGISTRATION_CONFIRMED` | `AUTHENTICATION_AND_IDENTITY` | `AUTH_REGISTRATION_CONFIRMED` | `ESSENTIAL_SECURITY_AND_COMPLIANCE` | `tpl-security-alert-v1` | `true` |
| `WF_AUTH_EMAIL_VERIFICATION_REQUESTED` | `AUTHENTICATION_AND_IDENTITY` | `AUTH_EMAIL_VERIFICATION_REQUESTED` | `ESSENTIAL_SECURITY_AND_COMPLIANCE` | `tpl-security-alert-v1` | `true` |
| `WF_AUTH_EMAIL_VERIFIED` | `AUTHENTICATION_AND_IDENTITY` | `EMAIL_VERIFICATION_COMPLETED` | `ESSENTIAL_SECURITY_AND_COMPLIANCE` | `tpl-security-alert-v1` | `true` |
| `WF_AUTH_PASSWORD_RESET_REQUESTED` | `ACCOUNT_RECOVERY` | `AUTH_PASSWORD_RESET_REQUESTED` | `ESSENTIAL_SECURITY_AND_COMPLIANCE` | `tpl-security-alert-v1` | `true` |
| `WF_AUTH_PASSWORD_RESET_COMPLETED` | `ACCOUNT_RECOVERY` | `AUTH_PASSWORD_RESET_COMPLETED` | `ESSENTIAL_SECURITY_AND_COMPLIANCE` | `tpl-security-alert-v1` | `true` |
| `WF_AUTH_SECURITY_ACCOUNT_CHANGED` | `AUTHENTICATION_AND_IDENTITY` | `AUTH_SECURITY_ACCOUNT_CHANGED` | `ESSENTIAL_SECURITY_AND_COMPLIANCE` | `tpl-security-alert-v1` | `true` |
| `WF_REC_APPLICATION_SUBMITTED` | `RECRUITMENT_APPLICATIONS` | `APPLICATION_CREATED` | `RECRUITMENT_TRANSACTIONAL` | `tpl-application-update-v1` | `false` |
| `WF_REC_APPLICATION_STATUS_CHANGED` | `RECRUITMENT_APPLICATIONS` | `APPLICATION_STATUS_CHANGED` | `RECRUITMENT_TRANSACTIONAL` | `tpl-application-update-v1` | `false` |
| `WF_REC_INTERVIEW_SCHEDULED` | `RECRUITMENT_INTERVIEWS` | `INTERVIEW_CREATED` | `RECRUITMENT_TRANSACTIONAL` | `tpl-interview-schedule-v1` | `false` |
| `WF_REC_INTERVIEW_RESCHEDULED` | `RECRUITMENT_INTERVIEWS` | `INTERVIEW_RESCHEDULED` | `RECRUITMENT_TRANSACTIONAL` | `tpl-interview-schedule-v1` | `false` |
| `WF_REC_INTERVIEW_CANCELLED` | `RECRUITMENT_INTERVIEWS` | `INTERVIEW_CANCELLED` | `RECRUITMENT_TRANSACTIONAL` | `tpl-interview-schedule-v1` | `false` |
| `WF_REC_INTERVIEW_REMINDER` | `RECRUITMENT_INTERVIEWS` | `INTERVIEW_REMINDER` | `SCHEDULE_AND_REMINDER` | `tpl-calendar-reminder-v1` | `false` |
| `WF_ADMIN_ACCOUNT_SUSPENDED` | `ADMINISTRATIVE_GOVERNANCE` | `COMPANY_SUSPENDED` | `ESSENTIAL_SECURITY_AND_COMPLIANCE` | `tpl-security-alert-v1` | `true` |
| `WF_ADMIN_ACCOUNT_REACTIVATED` | `ADMINISTRATIVE_GOVERNANCE` | `COMPANY_APPROVED` | `VERIFICATION_WORKFLOW` | `tpl-verification-workflow-v1` | `false` |
| `WF_ADMIN_COMPANY_INVITATION` | `ADMINISTRATIVE_GOVERNANCE` | `COMPANY_INVITATION` | `RECRUITMENT_TRANSACTIONAL` | `tpl-company-invitation-v1` | `false` |
| `WF_ADMIN_VERIFICATION_STAGE_UPDATE` | `ADMINISTRATIVE_GOVERNANCE` | `VERIFICATION_STAGE_APPROVED` | `VERIFICATION_WORKFLOW` | `tpl-verification-workflow-v1` | `false` |

