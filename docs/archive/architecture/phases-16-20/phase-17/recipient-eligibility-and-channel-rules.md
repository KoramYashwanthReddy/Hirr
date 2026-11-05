# Module 17: Recipient Eligibility, Consent Precedence & Channel Rules

## 1. Recipient Categories & Role Mapping
[`RecipientCategory`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/entity/RecipientCategory.java) normalizes platform roles into canonical eligibility categories:
- `CANDIDATE` (`CANDIDATE`, `JOB_SEEKER`)
- `RECRUITER` (`RECRUITER`, `TALENT_ACQUISITION`)
- `HIRING_MANAGER` (`HIRING_MANAGER`, `INTERVIEWER`)
- `COMPANY_ADMIN` (`COMPANY_ADMIN`, `EMPLOYER_ADMIN`, `ORG_ADMIN`)
- `VERIFICATION_REVIEWER` (`VERIFICATION_REVIEWER`, `COMPLIANCE_OFFICER`, `TRUST_REVIEWER`)
- `SUPER_ADMIN` (`SUPER_ADMIN`, `SUPERADMIN`, `ADMIN`)
- `END_USER` (general authenticated user fallback)
- `ANY` (wildcard policy rule allowing all eligible roles)

## 2. Authoritative Recipient Eligibility Checks
During evaluation (`NotificationPolicyService.evaluate`), checks execute in strict order:
1. **Identity & Contract Validation**: `userId > 0`, `notificationType != null`, `eventVersion == 1`.
2. **Cross-Tenant Protection**: Compares `callerTenantId` (from `InternalTenantContext` or verified JWT) against `tenantId`. Any mismatch immediately returns `REJECT` (`CROSS_TENANT_VIOLATION`).
3. **Account Status Guard**: If `recipientAccountActive == false`, returns `REJECT` (`RECIPIENT_ACCOUNT_RESTRICTED`).
4. **Built-In Workflow Role Guard**:
   - `VERIFICATION_REVIEWER_ACTION_REQUIRED`, `VERIFICATION_CASE_ASSIGNED`, `VERIFICATION_REVIEWER_REASSIGNED` require `VERIFICATION_REVIEWER`, `COMPANY_ADMIN`, or `SUPER_ADMIN`. A `CANDIDATE` role is rejected with `RECIPIENT_NOT_ELIGIBLE`.
   - `COMPANY_SUSPENDED`, `COMPANY_APPROVED`, `COMPANY_VERIFICATION_REJECTED` require `COMPANY_ADMIN`, `RECRUITER`, `VERIFICATION_REVIEWER`, or `SUPER_ADMIN`.
5. **Policy-Configured Recipient Category Guard**: If the winning `NotificationPolicy` specifies `eligibleRecipientCategories` other than `ANY`, the recipient's resolved `RecipientCategory` must be in the policy's allowlist.

## 3. Consent & Preference Precedence (Module 15 Integration)
- Module 15's [`NotificationConsentPolicyEvaluator`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/service/NotificationConsentPolicyEvaluator.java) is invoked before applying custom policy `ALLOW` actions.
- An `ALLOW` policy **never overrides** a user's global or category opt-out (`PREFERENCE_DISABLED`) or a fail-closed consent store outage (`CONSENT_NOT_GRANTED`) for optional/transactional notifications.
- Conversely, for `ESSENTIAL_SECURITY_AND_COMPLIANCE` notifications (`COMPANY_SUSPENDED`, `VERIFICATION_ACTION_REQUIRED`, `VERIFICATION_SLA_BREACHED`, `EMAIL_VERIFICATION_COMPLETED`), neither user opt-out nor administrative policy configuration can suppress delivery (`MANDATORY_SECURITY_BYPASS_GUARD`).

## 4. Delivery-Channel Selection & Capability Validation
- **Operational Channels**: `IN_APP`, `EMAIL`, `WEBSOCKET`, `WEBHOOK` (`NotificationChannel.isOperational() == true`).
- **Planned / Unsupported Channels**: `SMS`, `PUSH` (`NotificationChannel.isOperational() == false`).
- Any attempt to configure `SMS` or `PUSH` in a policy's `allowedChannels` is rejected at validation time with `400 Bad Request` (`UNSUPPORTED_CHANNEL_REJECTED`).
- Final permitted channels are computed as:
  $$\text{PermittedChannels} = \text{RequestedChannels} \cap \text{PolicyAllowedChannels} \cap \text{ConsentAllowedChannels}$$
- If the intersection is empty, the evaluator returns `SUPPRESS` with `PolicyReasonCode.CHANNEL_NOT_ALLOWED`.

