# Notification Tenant Configuration Observability and Operational Runbooks

## 1. Metrics and Telemetry

Telemetry adheres to Module 34 standards. High-cardinality labels (such as individual tenant IDs, recipient emails, or user IDs) are strictly avoided in Prometheus metrics to prevent TSDB metric explosion.

| Metric Name | Type | Labels | Description |
| :--- | :--- | :--- | :--- |
| `notification_tenant_config_reads_total` | Counter | `status` (success, failure, fallback) | Total tenant configuration resolution calls. |
| `notification_tenant_config_updates_total` | Counter | `action` (update, reset), `status` (success, conflict, error) | Total updates or resets applied. |
| `notification_tenant_config_cache_hits_total` | Counter | `cache_domain` (tenant_config) | Cache hits in Redis or local LRU. |
| `notification_tenant_config_cache_misses_total`| Counter | `cache_domain` (tenant_config) | Cache misses requiring DB lookup. |
| `notification_tenant_config_validation_failures_total` | Counter | `reason_code` | Count of rejected configuration payloads. |

---

## 2. Structured Logging Guidelines

All configuration operations emit structured SLF4J logs containing:
* `event`: e.g. `TENANT_CONFIG_RESOLVED`, `TENANT_CONFIG_UPDATED`, `TENANT_CONFIG_RESET`, `TENANT_CONFIG_VALIDATION_ERROR`.
* `tenantId`: Numeric ID of tenant.
* `revision`: Configuration revision.
* `actor`: Sanitized username/email of the actor.
* `correlationId`: Distributed trace correlation ID.

**PII and Secret Redaction:**
* No passwords, API keys, JWT tokens, or recipient email message bodies are ever logged.
* Reply-to emails are logged only in audit JSON; logs record high-level setting keys modified.

---

## 3. Operational Troubleshooting Runbook

### Scenario A: Tenant Claims Overrides Are Not Taking Effect
1. Check if the tenant's cache entry is stale: inspect `hirr:notification:tenant-config:{tenantId}` in Redis or evict it via admin API.
2. Verify if a recipient-level preference is active: personal preferences in `notification_preferences` take precedence over tenant defaults.
3. Verify if a global emergency kill switch is active (Module 43): check `notification.channel.<channel>.enabled`. Emergency kill switches override all tenant configurations.

### Scenario B: 409 Optimistic Lock Conflict on Update
* **Cause:** Another administrator updated the tenant's configuration concurrently, incrementing the revision.
* **Resolution:** Have the client re-fetch the latest configuration (`GET /api/tenant/notification-configuration/overrides`), inspect changes, and resubmit with the new revision.

