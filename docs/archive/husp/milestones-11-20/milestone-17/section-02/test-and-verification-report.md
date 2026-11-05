# Module 17 — Test and Verification Report

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 17 — Search Data Validation and Source-to-Index Consistency  
**Phase:** 3 — Data Ingestion and Index Synchronization  
**Execution Timestamp:** 2026-11-01  
**Build Status:** BUILD SUCCESS  

---

## 1. Test Execution Summary

Automated testing was conducted across schema validation, privacy protection, tenant isolation, source-to-index comparison, and workspace-wide regression boundaries.

### Summary Table

| Test Suite | Total Tests | Passed | Failures | Errors | Skipped | Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **`hyrrapp-common`** | 91 | 91 | 0 | 0 | 0 | **PASS** |
| **`hyrrapp-jobs-service`** | 43 | 43 | 0 | 0 | 0 | **PASS** |
| **`hyrrapp-search-service`** | 220 | 220 | 0 | 0 | 0 | **PASS** |
| **Total Workspace Tests** | **354** | **354** | **0** | **0** | **0** | **ALL PASS** |

---

## 2. Module 17 Test Suite Breakdown (17 New Tests)

### 1. `CanonicalSchemaValidatorTest` (4 tests)
- `testValidateDocument_ValidJob`: Confirms valid envelope produces zero findings.
- `testValidateDocument_MissingTitle`: Confirms missing title produces `RULE_SCHEMA_MISSING_TITLE` (`HIGH`).
- `testValidateDocument_IdMismatch`: Confirms non-deterministic ID produces `RULE_IDENTITY_DETERMINISTIC_ID_MISMATCH` (`HIGH`).
- `testValidateDocument_MissingRequiredField`: Confirms missing mandatory domain attribute produces `RULE_SCHEMA_REQUIRED_FIELD_MISSING`.

### 2. `PrivacyAndAllowlistValidatorTest` (4 tests)
- `testValidatePrivacy_CleanAttributes`: Confirms clean document attributes produce zero privacy findings.
- `testValidatePrivacy_ProhibitedFieldDetected`: Confirms prohibited secret attributes (e.g. `password`, `api_key`) produce `CRITICAL` findings without leaking values.
- `testValidatePrivacy_IndexedJsonContainsSecret`: Confirms prohibited terms in OpenSearch indexed JSON produce `CRITICAL` findings.
- `testValidatePrivacy_VisibilityOverexposure`: Confirms private candidate profile marked `PUBLIC` produces `HIGH` finding.

### 3. `TenantIsolationValidatorTest` (4 tests)
- `testValidateTenant_ValidTenant`: Confirms matching tenant scope produces zero isolation findings.
- `testValidateTenant_MissingCompanyId`: Confirms missing `companyId` on tenant-scoped entity produces `CRITICAL` finding.
- `testValidateTenant_TenantMismatch`: Confirms cross-tenant companyId mismatch produces `CRITICAL` finding.
- `testValidateTenant_UnapprovedIndexRouting`: Confirms unapproved index alias target produces `CRITICAL` finding.

### 4. `SearchDataValidationOrchestratorTest` (5 tests)
- `testRunValidation_ValidDocument`: Confirms matching PostgreSQL and OpenSearch document produces `VALID` status.
- `testRunValidation_MissingDocumentDetected`: Confirms missing eligible document in OpenSearch produces `INVALID` status with `RULE_CONSISTENCY_MISSING_DOCUMENT`.
- `testRunValidation_IneligibleDocumentIndexed`: Confirms retained ineligible document produces `INVALID` status with `RULE_ELIGIBILITY_INELIGIBLE_DOCUMENT_INDEXED`.
- `testRunValidation_FieldMismatch`: Confirms divergent title produces `INVALID` status with `RULE_CONSISTENCY_TITLE_MISMATCH`.
- `testRunValidation_MaxRecordsBounded`: Confirms bounded extraction strictly respects `maxRecords`.

