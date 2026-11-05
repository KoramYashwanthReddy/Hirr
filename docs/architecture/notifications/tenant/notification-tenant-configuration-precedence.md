# Notification Tenant Configuration Precedence and Resolution Engine

## 1. Precedence Hierarchy

The configuration resolution engine evaluates effective notification behaviors according to a strict, deterministic 6-tier hierarchy:

```
[Tier 1] Mandatory Platform Security & Compliance Policies
         (Password resets, security alerts, suppression list, consent enforcement)
         -> CANNOT be overridden by any flag, tenant, or user preference.
                               |
                               v
[Tier 2] Global Operational Emergency Kill Switches (Module 43)
         (e.g., notification.channel.email.enabled = false)
         -> CANNOT be overridden by tenant or user.
                               |
                               v
[Tier 3] Subscription Entitlements (Module 26-28)
         (e.g., RECRUITMENT_SMS_NOTIFICATIONS, RECRUITMENT_WEBHOOK_DELIVERY)
         -> If tenant subscription lacks entitlement, feature is DENIED.
                               |
                               v
[Tier 4] Individual Recipient Preferences (Module 23)
         (Explicit user choices in notification_preferences)
         -> Overrides tenant defaults for non-mandatory notifications.
                               |
                               v
[Tier 5] Authorized Tenant Overrides (Module 45)
         (Explicit non-null settings in notification_tenant_configurations)
         -> Overrides platform defaults for the tenant's users/workflows.
                               |
                               v
[Tier 6] Platform Default Configuration
         (Canonical defaults defined in TenantCustomizationCatalog)
         -> Fallback when neither tenant nor user has overridden the setting.
```

---

## 2. Setting-by-Setting Precedence Rules

| Setting Category | Platform Default | Tenant Override Behavior | Recipient Preference Interaction | Mandatory Constraint |
| :--- | :--- | :--- | :--- | :--- |
| **Notification Channel (Email, In-App)** | Enabled (`true`) | Tenant can disable default channel for candidates/employees. | If user explicitly enabled/disabled channel, user preference wins. | Mandatory security notices (e.g. 2FA) bypass opt-outs on essential channels. |
| **Restricted Channel (SMS, Webhook)** | Disabled (`false`) | Tenant can enable IF subscription holds active entitlement. | User opt-in required where applicable. | Blocked if subscription tier lacks entitlement. |
| **Reminder Lead Time** | `15` minutes | Tenant can set company-wide lead time (e.g., `1440` for 24h). | If user customized reminder lead time, user value applies. | Value must fall within `[5, 10080]` minutes. |
| **Default Locale** | `"en"` | Tenant sets company default (e.g., `"es"`). | Recipient language/locale preference takes precedence if present. | Permitted locales restricted to allowlist (`en`, `es`, `fr`, `de`). |
| **Sender Display Name** | `"HirrApp"` | Branded name (e.g., `"Acme Careers"`). | Not customizable by user. | Max 100 chars, header-injection sanitized. |
| **Primary Brand Color** | `"#1D4ED8"` | Tenant hex code (e.g., `"#059669"`). | Not customizable by user. | Must match hex regex `#RGB` or `#RRGGBB`. |
| **Quiet Hours** | Disabled (`false`), 22:00-08:00 UTC | Tenant can configure company default quiet hours. | User personal quiet hours override tenant defaults. | Urgent / High priority security alerts bypass quiet hours. |
| **Digest Frequency** | `"DAILY"` | Tenant sets company default (`"DAILY"`, `"WEEKLY"`, `"NONE"`). | User personal digest preference overrides tenant default. | User choice is sovereign. |

---

## 3. Explainability Model

Authorized administrators can inspect effective settings through an explainability endpoint returning:
* `settingName`: The setting identifier.
* `effectiveValue`: Resolved typed value.
* `source`: `PLATFORM_DEFAULT`, `TENANT_OVERRIDE`, `USER_PREFERENCE`, `MANDATORY_EMERGENCY_KILL_SWITCH`, or `SUBSCRIPTION_ENTITLEMENT_DENIED`.
* `isOverridden`: Boolean indicating whether a tenant override is actively in effect.
* `revision`: Revision number of the tenant configuration.

