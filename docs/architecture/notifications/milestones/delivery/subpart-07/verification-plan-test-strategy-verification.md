# Notification Module 46 — Verification Plan & Test Strategy

## 1. Overview
This document specifies the verification requirements, automated test matrix, and security validations for Module 46: **Notification Data Portability, Schema Evolution & Migration Coordination** in `hyrrapp-notification-service`.

## 2. Verification Objectives
1. **User Data Portability:**
   - Verify that authenticated users can export their personal notification history, notification preferences, delivery feedback, and active push subscription registrations.
   - Verify that no sensitive credentials, webhook tokens, tenant configurations, or cross-tenant data are leaked into the user export package.
2. **Tenant Configuration Portability:**
   - Verify that authorized tenant administrators (`COMPANY_ADMIN`, `ADMIN`, `SUPERADMIN`) can export their tenant's notification configurations, automated rules, and policy thresholds.
   - Verify that the export package is signed with an immutable SHA-256 checksum over canonical payload content.
   - Verify that credentials (SMTP passwords, SendGrid API keys) are strictly redacted/excluded.
3. **Tenant Configuration Import & Rehydration:**
   - Verify that an imported package's checksum is validated before parsing.
   - Verify that tampered packages (modified payload vs checksum) are rejected with a clear validation error.
   - Verify cross-tenant isolation: Tenant A cannot import a configuration package into Tenant B's namespace unless explicitly authorized as a system administrator.
   - Verify that rehydration is idempotent and preserves backward-compatible settings.
4. **Schema Evolution & Integrity Governance:**
   - Verify Flyway migration checkpoint recording in `notification_migration_checkpoints`.
   - Verify schema integrity verification service inspecting core table structures and constraint presence.
   - Verify audit log recording in `notification_data_portability_audits` for all export and import events.
5. **Role-Based Access Control (RBAC):**
   - Unauthenticated requests must receive HTTP 401 Unauthorized.
   - Non-admin tenant members attempting to export/import tenant configs must receive HTTP 403 Forbidden.
   - Regular users can only export their own personal data (`userId` matching authenticated principal).

---

## 3. Test Cases in `Module46DataPortabilityAndSchemaEvolutionTest`

| Test ID | Test Name | Target Behavior | Expected Result |
|---------|-----------|-----------------|-----------------|
| TC-46-01 | `testExportUserData_Success` | Export personal notifications & preferences for authenticated user | 200 OK, payload contains preferences, notifications; no credentials or other users' data |
| TC-46-02 | `testExportUserData_Unauthenticated_Denied` | Attempt export without JWT token | 401 Unauthorized |
| TC-46-03 | `testExportTenantConfiguration_Success` | Export tenant notification config as `COMPANY_ADMIN` | 200 OK, valid SHA-256 checksum, correct tenantId, no secrets leaked |
| TC-46-04 | `testExportTenantConfiguration_ForbiddenForRegularUser` | Attempt tenant export as `CANDIDATE` | 403 Forbidden |
| TC-46-05 | `testValidateTenantPackage_ValidChecksum` | Pre-flight validation of an export package | 200 OK, `valid = true` |
| TC-46-06 | `testValidateTenantPackage_TamperedChecksum_Rejected` | Pre-flight validation with tampered payload / checksum mismatch | 400 Bad Request or `valid = false`, reason logged |
| TC-46-07 | `testImportTenantConfiguration_Success` | Import valid configuration into target tenant | 200 OK, configuration rehydrated idempotently, audit log created |
| TC-46-08 | `testImportTenantConfiguration_CrossTenantMismatch_Denied` | Tenant A admin attempts import of package destined for Tenant B | 403 Forbidden / rejected by tenant boundary validation |
| TC-46-09 | `testSchemaIntegrityVerification_Success` | Execute database schema integrity verification | 200 OK, `integrityPassed = true`, required tables verified |
| TC-46-10 | `testMigrationCheckpoints_Retrieval` | Query recorded migration checkpoints | 200 OK, list of checkpoints including V13 returned |

---

## 4. Security & Audit Verification
- All export operations log to `notification_data_portability_audits` with action `EXPORT`, actor username, tenantId, packageType, and checksum.
- All import operations log to `notification_data_portability_audits` with action `IMPORT`, status `SUCCESS` or `FAILED`, and error details if rejected.

