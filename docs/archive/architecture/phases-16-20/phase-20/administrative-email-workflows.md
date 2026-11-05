# Module 20 — Administrative & Company Verification Email Workflows

## 1. Administrative Governance Workflows

Implemented in [`NotificationEmailWorkflowOrchestrator`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/workflow/NotificationEmailWorkflowOrchestrator.java):

1. **Workspace / Account Suspended (`WF_ADMIN_ACCOUNT_SUSPENDED` / `COMPANY_SUSPENDED`)**:
   - Classified as `CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE` (`essentialSecurityNonOptOut = true`) using `tpl-security-alert-v1` with `DANGER` badge tone.
   - Communicates `publicSuspensionSummary` while automatically stripping internal moderation/risk fields (`internalModerationNote`, `confidentialReason`, `internalNotes`).
2. **Workspace / Account Reactivated or Approved (`WF_ADMIN_ACCOUNT_REACTIVATED` / `COMPANY_APPROVED` / `ROLE_ACTIVATED`)**:
   - Uses `tpl-verification-workflow-v1` with `SUCCESS` badge tone to notify organization administrators or activated team members that their workspace or role is active.
3. **Company Workspace Team Invitation (`WF_ADMIN_COMPANY_INVITATION` / `COMPANY_INVITATION`)**:
   - Uses `tpl-company-invitation-v1` to deliver workspace collaboration invitations with `companyName`, `invitedRole`, and `inviterName`.
   - Enforces strict tenant isolation: if `recipientTenantId` is specified and mismatches the event `tenantId`, execution is denied with `AccessDeniedException`.
4. **Company Verification Stage Decision (`WF_ADMIN_VERIFICATION_STAGE_UPDATE` / `VERIFICATION_STAGE_APPROVED` / `VERIFICATION_STAGE_REJECTED` / `VERIFICATION_ACTION_REQUIRED`)**:
   - Uses `tpl-verification-workflow-v1` to communicate trust and compliance verification stage transitions.

---

## 2. Authorization & Internal Service Boundary

- Internal workflow trigger endpoints (`/internal/v1/notifications/workflows/catalog`, `/internal/v1/notifications/workflows/trigger`, `/internal/v1/notifications/workflows/password-reset-request`) in [`InternalNotificationController`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/controller/InternalNotificationController.java) are protected by `InternalServiceAuthFilter` (`X-Internal-Service-Key` + `X-Internal-Service-Name`).
- Unauthenticated or ordinary user tokens attempting to call `/internal/v1/notifications/workflows/**` are rejected (`401 Unauthorized` / `403 Forbidden`).

