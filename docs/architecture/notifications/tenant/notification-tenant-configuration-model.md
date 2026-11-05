# Notification Tenant Configuration Model and Schema Specification

## 1. Domain Ownership

The `hyrrapp-notification-service` is the sole authoritative owner of tenant notification configuration data. Other services consume effective configuration via secure REST APIs or internal context propagation.

---

## 2. Entity Schema and Constraints

### Primary Configuration Entity: `notification_tenant_configurations`

Each tenant possesses at most one authoritative configuration record (`tenant_id BIGINT NOT NULL UNIQUE`). Missing tenant records implicitly inherit all platform defaults.

```sql
CREATE TABLE IF NOT EXISTS notification_tenant_configurations (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT NOT NULL UNIQUE,
    revision BIGINT NOT NULL DEFAULT 1,
    schema_version VARCHAR(20) NOT NULL DEFAULT '1.0',
    default_locale VARCHAR(10),
    reminder_lead_time_minutes INT,
    sender_display_name VARCHAR(100),
    reply_to_email VARCHAR(255),
    logo_url VARCHAR(500),
    primary_brand_color_hex VARCHAR(10),
    email_channel_enabled BOOLEAN,
    in_app_channel_enabled BOOLEAN,
    sms_channel_enabled BOOLEAN,
    webhook_channel_enabled BOOLEAN,
    quiet_hours_enabled BOOLEAN,
    quiet_hours_start VARCHAR(10),
    quiet_hours_end VARCHAR(10),
    timezone VARCHAR(60),
    digest_frequency VARCHAR(20),
    permitted_categories VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(100),
    change_reason VARCHAR(500)
);

CREATE INDEX IF NOT EXISTS idx_notif_tenant_cfg_tenant ON notification_tenant_configurations (tenant_id);
```

### Audit Entity: `notification_tenant_configuration_audits`

Maintains an append-only, tamper-evident log of all modifications, resets, and administrative overrides.

```sql
CREATE TABLE IF NOT EXISTS notification_tenant_configuration_audits (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    action VARCHAR(50) NOT NULL,
    actor VARCHAR(100) NOT NULL,
    previous_state_json TEXT,
    new_state_json TEXT,
    reason VARCHAR(500),
    revision BIGINT,
    correlation_id VARCHAR(120),
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_notif_tca_tenant ON notification_tenant_configuration_audits (tenant_id);
CREATE INDEX IF NOT EXISTS idx_notif_tca_timestamp ON notification_tenant_configuration_audits (timestamp);
```

---

## 3. Java Model Definitions

### `NotificationTenantConfigurationEntity`

* **`tenantId`**: Foreign key to tenant/company identity. Enforces single record per tenant.
* **`revision`**: Managed via JPA `@Version` to implement optimistic concurrency control and eliminate lost updates.
* **`schemaVersion`**: Tracks structural contract version (starts at `"1.0"`).
* **Nullable Fields**: When a column is `null`, the tenant has not overridden that setting; the resolution engine seamlessly inherits the platform default.

---

## 4. Separation from User Preferences

Tenant configurations govern company-wide defaults:
* If a recipient has **never configured** individual preferences in `notification_preferences`, the tenant's configuration applies (e.g., default channels, default quiet hours, default digest).
* If a recipient **explicitly configured** individual preferences, the recipient's preference takes precedence over the tenant default, subject to mandatory platform security constraints (e.g., password reset emails cannot be opted out of).

