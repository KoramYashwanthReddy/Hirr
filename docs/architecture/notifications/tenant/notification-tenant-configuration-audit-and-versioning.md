# Notification Tenant Configuration Audit and Versioning Specification

## 1. Concurrency Control and Optimistic Locking

To prevent race conditions, concurrent modification anomalies, and accidental overwrites by multiple tenant administrators:
1. `NotificationTenantConfigurationEntity` includes an `@Version` column named `revision`.
2. When submitting a `PUT /api/tenant/notification-configuration`, clients may provide their known `revision`.
3. If an update encounters an entity whose database revision does not match the client's expected revision, a `409 Conflict` (`OPTIMISTIC_LOCK_CONFLICT`) is returned with a message instructing the client to reload and reapply modifications.
4. Each successful update increments the `revision` by 1.

---

## 2. Immutable Audit Trail

Every state-altering operation (`CREATE`, `UPDATE`, `RESET`) writes an immutable record to `notification_tenant_configuration_audits`:

```
+---------------------------------------------------------------------------------+
| NotificationTenantConfigurationAuditEntity                                     |
+---------------------------------------------------------------------------------+
| id                  : BIGSERIAL (PK)                                            |
| tenantId            : BIGINT (Indexed)                                          |
| action              : VARCHAR(50) ['CREATE', 'UPDATE', 'RESET']                 |
| actor               : VARCHAR(100) (User email or principal ID)                 |
| previousStateJson   : TEXT (JSON serialized previous overrides)                 |
| newStateJson        : TEXT (JSON serialized new overrides)                      |
| reason              : VARCHAR(500) (Mandatory or optional justification)        |
| revision            : BIGINT (Revision resulting from this action)              |
| correlationId       : VARCHAR(120) (W3C traceparent or custom correlation ID)   |
| timestamp           : TIMESTAMP (Audit creation time)                           |
+---------------------------------------------------------------------------------+
```

### Audit Isolation Rules:
* Tenant administrators (`COMPANY_ADMIN`, `RECRUITER`) can only query audit records where `tenant_id == principal.companyId`.
* Platform administrators (`SUPERADMIN`, `SUPER_ADMIN`) can query audit records across any specified tenant.
* Audit records are append-only; updates and deletions are strictly prohibited.

---

## 3. Reset to Platform Defaults

Tenants can reset their configuration back to platform defaults:
1. **Granular Reset:** Reset a single setting (e.g., reset `reminderLeadTimeMinutes` to `null`), restoring the platform default while preserving other overrides.
2. **Complete Reset:** Reset all settings for the tenant, deleting the override record or nullifying all customizable columns.
3. Every reset operation generates an audit entry with `action = "RESET"`, captures the previous state in `previousStateJson`, increments the revision, and evicts the tenant's cache entry.

