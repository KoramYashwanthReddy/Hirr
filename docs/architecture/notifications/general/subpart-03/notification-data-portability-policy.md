# Notification Data Portability and Rehydration Policy

## 1. Portability Classification and Privacy Boundaries

Data is classified into four distinct privacy and operational tiers to protect personal privacy, infrastructure security, and multi-tenant isolation:

```
+-----------------------------------------------------------------------------------+
| 1. User-Portable Data (GDPR Art. 15 / 20 Data Portability)                        |
| - Notifications delivered to user, personal notification preferences, feedback    |
| - Recipient: Authenticated User (self) or Platform Data Protection Officer        |
+-----------------------------------------------------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
| 2. Tenant-Portable Data (B2B Configuration Portability & Tenant Rehydration)      |
| - Tenant notification settings (branding, locales, quiet hours, channel defaults)  |
| - Tenant automation workflows & tenant-scoped notification policies               |
| - Recipient: Authorized Company Admin or SuperAdmin                               |
+-----------------------------------------------------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
| 3. Operational Data (Strictly Non-Portable)                                       |
| - Delivery attempts, provider socket logs, job leases, deduplication tokens       |
| - Handled strictly by internal microservice processes and retention workers       |
+-----------------------------------------------------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
| 4. Restricted Security Data (Strictly Prohibited from Export)                     |
| - SMTP passwords, SendGrid API keys, JWT secrets, database connection strings     |
| - Suppression lists, global kill switches, cross-tenant audit trails              |
+-----------------------------------------------------------------------------------+
```

---

## 2. Portability Package Specification

### Package Format & Integrity

All portability exports are emitted in standard JSON format containing envelope metadata:

```json
{
  "packageType": "TENANT_NOTIFICATION_CONFIGURATION",
  "formatVersion": "1.0",
  "exportedAt": "2026-11-01T02:00:00Z",
  "tenantId": 10,
  "checksum": "a591a6d40bf420404a011733cfb7b190d62c65bf0bcda32b57b277d9ad9f146e",
  "recordCounts": {
    "configurations": 1,
    "automationRules": 3
  },
  "data": { ... }
}
```

* **`checksum`**: Hex-encoded SHA-256 hash computed over canonical serialized data payload to guarantee tamper evidence.
* **`formatVersion`**: SemVer compatible version string (starting at `"1.0"`). Unsupported versions are rejected on import.

---

## 3. Safe Rehydration and Import Rules

Import operations are permitted exclusively for **Tenant-Portable Data** (e.g. disaster recovery restoration or tenant staging-to-prod promotion):

1. **Tenant Identity Validation:**
   * The `tenantId` in the import payload must match the caller's verified `companyId` context.
   * Cross-tenant injection (attempting to import into Tenant 20 while authenticated as Tenant 10) is rejected with `403 Forbidden`.
   * SuperAdmin can specify an explicit target tenant via privileged administrative endpoints.
2. **Schema & Customization Catalog Validation:**
   * All settings within the imported payload are validated against `TenantCustomizationCatalog`.
   * Unsafe URLs, header injections, and invalid locales are rejected with `400 Bad Request`.
3. **Conflict Resolution:**
   * Imports execute using idempotent upsert semantics: if a configuration already exists, it is safely updated, incrementing `@Version revision` and writing a `RESTORE_IMPORT` audit entry.
4. **Non-Persistence of Restricted Fields:**
   * If an import payload attempts to supply prohibited attributes (e.g., credentials, provider keys, system flags), the parser drops or rejects them immediately.

