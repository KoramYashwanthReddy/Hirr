# Notification Policy Dependency Matrix

## 1. Overview

Each notification feature within HirrApp depends on an explicit set of platform policies and configuration artifacts:
1. **Template Dependency:** Required HTML/text template registered in `EmailTemplateStudioService` or local template registry.
2. **Consent Purpose Dependency:** Purpose classification under `NotificationConsentPolicyEvaluator.CommunicationPurpose`.
3. **Quiet Hours Dependency:** Whether the feature can be held during quiet hours or must bypass quiet hours.
4. **Rate Limit Policy Dependency:** Rate limiter tier key assigned to the feature to prevent spamming.
5. **Subscription Entitlement Dependency:** Linkage to billing entitlements for premium notification capabilities.

---

## 2. Policy Dependency Matrix

| Feature Identifier | Category | Purpose Classification | Template ID | Mandatory Security | Quiet Hours | Rate Limit Policy Key | Entitlement ID |
|---|---|---|---|---|---|---|---|
| `AUTH_ACCOUNT_SECURITY` | `SECURITY` | `ESSENTIAL_SECURITY_AND_COMPLIANCE` | `tpl-auth-security-alert-v1` | **Yes** | No | `RATE_LIMIT_CRITICAL_SECURITY` | None |
| `AUTH_PASSWORD_RESET` | `SECURITY` | `ESSENTIAL_SECURITY_AND_COMPLIANCE` | `tpl-auth-verification-v1` | **Yes** | No | `RATE_LIMIT_CRITICAL_SECURITY` | None |
| `RECRUITMENT_APPLICATION_UPDATE` | `RECRUITMENT` | `RECRUITMENT_TRANSACTIONAL` | `tpl-recruitment-application-v1` | No | **Yes** | `RATE_LIMIT_STANDARD_TRANSACTIONAL` | None |
| `INTERVIEW_SCHEDULING` | `RECRUITMENT` | `RECRUITMENT_TRANSACTIONAL` | `tpl-interview-lifecycle-v1` | No | **Yes** | `RATE_LIMIT_STANDARD_TRANSACTIONAL` | None |
| `INTERVIEW_REMINDER` | `RECRUITMENT` | `SCHEDULE_AND_REMINDER` | `tpl-interview-reminder-v1` | No | **Yes** | `RATE_LIMIT_TIMELY_REMINDER` | `ENT_NOTIFICATION_SMS_REMINDERS` |
| `VERIFICATION_GOVERNANCE` | `GOVERNANCE` | `VERIFICATION_WORKFLOW` | `tpl-verification-case-v1` | No | **Yes** | `RATE_LIMIT_GOVERNANCE` | None |
| `SUBSCRIPTION_LIFECYCLE` | `BILLING_SUBSCRIPTION` | `RECRUITMENT_TRANSACTIONAL` | `tpl-subscription-status-v1` | No | **Yes** | `RATE_LIMIT_STANDARD_TRANSACTIONAL` | `ENT_NOTIFICATION_BILLING_ALERTS` |
| `CALENDAR_EVENT` | `CALENDAR` | `SCHEDULE_AND_REMINDER` | `tpl-calendar-event-v1` | No | **Yes** | `RATE_LIMIT_TIMELY_REMINDER` | None |
| `COMMUNICATION_DIGEST` | `COMMUNICATION` | `OPTIONAL_GENERAL_AND_SOCIAL` | `tpl-notification-digest-v1` | No | **Yes** | `RATE_LIMIT_LOW_PRIORITY_BATCH` | `ENT_NOTIFICATION_CUSTOM_DIGEST` |
| `MESSAGING_REALTIME` | `COMMUNICATION` | `RECRUITMENT_TRANSACTIONAL` | `tpl-realtime-message-v1` | No | No | `RATE_LIMIT_REALTIME` | None |
| `ENTERPRISE_WEBHOOK` | `INTEGRATION` | `RECRUITMENT_TRANSACTIONAL` | `tpl-enterprise-webhook-v1` | No | No | `RATE_LIMIT_WEBHOOK_DISPATCH` | `ENT_NOTIFICATION_OUTBOUND_WEBHOOK` |
| `GENERAL_ANNOUNCEMENT` | `SYSTEM` | `OPTIONAL_GENERAL_AND_SOCIAL` | `tpl-general-notice-v1` | No | **Yes** | `RATE_LIMIT_LOW_PRIORITY_BATCH` | None |

---

## 3. Dependency Validation Rules

The `PolicyDependencyValidationEngine` enforces 6 strict invariants:

1. **Template Naming Invariant:**
   - Every template identifier must start with `tpl-` and end with a version suffix (e.g. `-v1`).
2. **Security & Purpose Coherence Invariant:**
   - If `mandatorySecurity == true`, `communicationPurpose` MUST equal `ESSENTIAL_SECURITY_AND_COMPLIANCE`.
   - `quietHoursApplicable` MUST equal `false`.
3. **Channel Set Coherence Invariant:**
   - Every feature must define at least one supported channel.
   - `defaultChannel` must exist in `supportedChannels`.
4. **Entitlement Identifier Invariant:**
   - If an entitlement dependency is defined, it must start with the prefix `ENT_`.
5. **Notification Type Association Invariant:**
   - Every feature must map to at least one concrete `NotificationType` enum.
6. **Non-Dangling References:**
   - No features are orphaned without category, template, or rate limiter assignment.

---

## 4. Inspection REST Endpoint

To audit the policy dependency report for any feature:
`GET /api/v1/notification-catalog/features/{featureId}/policy-dependencies`

