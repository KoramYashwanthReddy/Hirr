# Module 45 — Tenant-Specific Notification Configuration, Policy Isolation & Safe Customization: Baseline Audit

## 1. Overview and Architectural Scope

HirrApp is an enterprise multi-tenant recruitment management SaaS platform. The notification subsystem processes communications across multiple channels (Email, In-App Bell, Browser Push, WebSockets, Webhooks, SMS).
Prior to Module 45, notification policies and operational switches operated primarily at two levels:
1. **Global Platform Defaults & Policies** (Module 17 `notification_policies`, Module 43 `notification_feature_flags`).
2. **Individual User Preferences** (Module 23 `notification_preferences`).

While Module 43 provided tenant-specific boolean overrides for progressive feature flag rollouts, the platform lacked a dedicated, strongly-typed, auditable, and isolated **Tenant Notification Configuration Domain**. Without this capability, multi-tenant recruitment organizations (tenants/companies) could not customize branding, default reminder intervals, default locales, or notification channel defaults without risking cross-tenant pollution or attempting to bypass platform-wide compliance and security policies.

---

## 2. Configuration Domains and Ownership Separation

To prevent privilege escalation and configuration contamination, settings are strictly classified into four distinct, non-overlapping ownership domains:

```
+---------------------------------------------------------------------------------------+
| A. Platform-Wide Mandatory Controls (Non-overridable)                                 |
| - Authentication & JWT integrity, Service-to-service auth, Database & SMTP secrets    |
| - Pre-send recipient suppression (bounces/complaints), Mandatory consent verification |
| - Operational emergency kill switches (Module 43), System rate limits                 |
+---------------------------------------------------------------------------------------+
                                           |
                                           v
+---------------------------------------------------------------------------------------+
| B. Subscription Entitlements (Module 26-28, Non-overridable by Tenant)               |
| - Channel eligibility (e.g., Webhook delivery, SMS notifications)                     |
| - Tier-based notification volume quotas and concurrency limits                        |
+---------------------------------------------------------------------------------------+
                                           |
                                           v
+---------------------------------------------------------------------------------------+
| C. Tenant-Specific Configuration (Module 45 - Authoritative Domain)                   |
| - Default locale (en, es, fr, de)                                                     |
| - Supported interview reminder lead time (e.g., 15m, 60m, 1440m / 24h)                |
| - Sender branding display name, validated reply-to email, primary brand color         |
| - Tenant-level default channel preferences (email, in-app, webhook, sms)              |
| - Tenant-level default quiet hours and digest frequencies                             |
+---------------------------------------------------------------------------------------+
                                           |
                                           v
+---------------------------------------------------------------------------------------+
| D. Individual Recipient Preferences (Module 23 - User-Owned)                          |
| - Personal channel opt-ins/opt-outs (except for mandatory security notifications)     |
| - Personal quiet hours schedule & personal timezone                                   |
| - Personal digest frequency (DAILY, WEEKLY)                                           |
+---------------------------------------------------------------------------------------+
```

---

## 3. Existing Repository State and Gap Analysis

| Subsystem / Area | Existing State | Identified Gap | Module 45 Resolution |
| :--- | :--- | :--- | :--- |
| **Tenant Model & Identity** | `InternalTenantContext` & `NotificationPrincipal.getCompanyId()` extract `companyId` (Long) from verified JWT / internal headers. | No tenant configuration entity exists in database. | Introduce `notification_tenant_configurations` keyed strictly on `tenant_id BIGINT UNIQUE`. |
| **Tenant Isolation** | Evaluated via Spring Security and SQL predicates in queries. | APIs did not have dedicated endpoints for tenant admins to view/update notification defaults. | Create `/api/tenant/notification-configuration` ensuring tenant context is bound to principal's `companyId`. |
| **Branding & Sender** | Hardcoded or read from static `NotificationEmailProperties` (`email.from`, `email.fromName`). | Tenants could not set branded sender display names or custom brand colors. | Add allowlisted fields: `senderDisplayName`, `replyToEmail`, `primaryBrandColorHex`, `logoUrl`. |
| **Reminder Scheduling** | Fixed lead time (e.g. 15 min or user pref) in `NotificationPreference`. | If user has no preference, default is hardcoded; tenants cannot configure company-wide 24h interview reminders. | Introduce tenant `reminderLeadTimeMinutes` falling back gracefully. |
| **Channel Defaults** | `NotificationChannelSelector` checks recipient's `NotificationPreference`; if null, defaults all operational channels to active. | Tenants could not set default channel policies for their staff/candidates. | Tenant default channels applied when recipient has not configured individual preferences. |
| **Entitlement Bypassing** | `SubscriptionEntitlementClient` enforces quotas and channel access. | Risk that tenant configuration allows enabling SMS/Webhooks without subscription. | Entitlement check strictly verified during configuration resolution and update. |
| **Concurrency & Audit** | Module 43 has audit logs; policies have optimistic locking. | No audit trail or optimistic locking for tenant configuration. | Add `@Version Long revision` and `notification_tenant_configuration_audits`. |
| **Caching & Invalidation**| Redis cache-aside in `NotificationCacheService`. | Tenant configuration was not cached; could cause high DB query load on dispatch. | Add `hirr:notification:tenant-config:{tenantId}` with eviction on update/reset. |

---

## 4. Key Security and Isolation Invariants

1. **Zero Caller-Supplied Tenant Trust:** A tenant administrator cannot supply `tenantId` in request parameters to access or update another tenant's settings. Tenant identity is resolved strictly from the authenticated principal's verified claims.
2. **Super Admin Cross-Tenant Scoping:** Cross-tenant administration (`/api/admin/tenant-notification-configurations/{tenantId}`) is restricted to `ROLE_SUPERADMIN` and `ROLE_SUPER_ADMIN` and recorded in immutable audit logs.
3. **Fail-Safe Inheritance:** If a tenant has not configured overrides, the system deterministically inherits platform defaults without creating phantom database rows.
4. **Emergency Kill-Switch Precedence:** Global emergency disablement flags from Module 43 (e.g., `notification.channel.email.enabled`) unconditionally override tenant configurations.

