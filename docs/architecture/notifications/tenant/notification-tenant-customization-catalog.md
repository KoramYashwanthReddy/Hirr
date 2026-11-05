# Notification Tenant Customization Catalog and Validation Rules

## 1. Explicit Allowlist of Customizable Settings

Tenant configurations must be strictly typed and validated against an explicit allowlist. Arbitrary key-value injection is prohibited.

| Setting Key | Type | Allowed Values / Constraints | Default Value | Description |
| :--- | :--- | :--- | :--- | :--- |
| `DEFAULT_LOCALE` | String | `en`, `es`, `fr`, `de` | `"en"` | Standard language for outgoing templates if unspecified. |
| `REMINDER_LEAD_TIME_MINUTES` | Integer | Min: `5`, Max: `10080` (7 days) | `15` | Default lead time for scheduled interview/event reminders. |
| `SENDER_DISPLAY_NAME` | String | 1-100 chars, no CRLF / control chars | `"HirrApp"` | Branded sender name shown in email headers. |
| `REPLY_TO_EMAIL` | String | Valid RFC 5322 email syntax | `null` | Optional customer support/recruiting mailbox for replies. |
| `LOGO_URL` | String | Valid HTTPS URL or absolute CDN path, max 500 chars | `null` | URL of tenant company logo for email rendering. |
| `PRIMARY_BRAND_COLOR_HEX` | String | Hex regex `^#([A-Fa-f0-9]{6}\|[A-Fa-f0-9]{3})$` | `"#1D4ED8"` | Accent color used in email buttons and headers. |
| `EMAIL_CHANNEL_ENABLED` | Boolean | `true`, `false` | `true` | Default email dispatch state for tenant's users. |
| `IN_APP_CHANNEL_ENABLED` | Boolean | `true`, `false` | `true` | Default in-app notification state for tenant's users. |
| `SMS_CHANNEL_ENABLED` | Boolean | `true`, `false` | `false` | Entitlement-gated SMS notification channel. |
| `WEBHOOK_CHANNEL_ENABLED` | Boolean | `true`, `false` | `false` | Entitlement-gated Webhook notification channel. |
| `QUIET_HOURS_ENABLED` | Boolean | `true`, `false` | `false` | Enables default quiet hours window for company users. |
| `QUIET_HOURS_START` | String | Format `HH:mm` (24h) | `"22:00"` | Start time of default quiet hours. |
| `QUIET_HOURS_END` | String | Format `HH:mm` (24h) | `"08:00"` | End time of default quiet hours. |
| `TIMEZONE` | String | Valid IANA Zone ID (e.g., `UTC`, `America/New_York`) | `"UTC"` | Company base timezone. |
| `DIGEST_FREQUENCY` | String | `DAILY`, `WEEKLY`, `NONE` | `"DAILY"` | Default digest schedule. |
| `PERMITTED_CATEGORIES` | String | Comma-delimited valid `NotificationType` names | (All standard types) | List of notification categories permitted for tenant. |

---

## 2. Explicitly Prohibited Customizations

The following properties **cannot** be customized, overridden, or influenced by tenant settings under any circumstance:

1. **Authentication & Authorization:**
   * JWT signing keys, token lifetimes, issuer URLs, or claim verification rules.
   * Spring Security filter chains or RBAC mappings.
2. **Infrastructure Secrets & Endpoints:**
   * SMTP hosts, ports, usernames, or passwords.
   * SendGrid API keys or webhook signing secrets.
   * Database credentials, connection pools, or schema locations.
   * Redis passwords or host definitions.
3. **Delivery Safety & Compliance:**
   * Mandatory recipient consent rules (Module 15).
   * Unsubscribe links, unsubscribe processing, or suppression list bypass (Module 22).
   * Rate limiting thresholds and anti-abuse safeguards (Module 28).
   * Emergency kill switches (Module 43).
4. **Subscription Entitlement Bypassing:**
   * Tenants cannot self-authorize access to higher-tier features (e.g., SMS, custom webhooks) without a validated subscription entitlement.

