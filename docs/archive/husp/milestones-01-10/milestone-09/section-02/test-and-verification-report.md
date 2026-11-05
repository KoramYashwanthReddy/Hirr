# MODULE 09: TEST AND VERIFICATION REPORT

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 09 — Company and Organization Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This report documents the automated testing, verification, and regression results for Module 09. A comprehensive suite of 24 dedicated automated tests was authored and executed using Maven and JUnit 5, validating index definitions, schema constraints, provisioning lifecycle, document mapping, and security invariants.

The entire `hyrrapp-search-service` test suite now executes **112 tests with 100% pass rate (0 failures, 0 errors, 0 skipped)**.

---

## 2. Test Execution Summary

* **Build Tool**: Apache Maven (via `.\mvnw.cmd`)
* **JDK Version**: Java 21 (`21.0.12`)
* **Test Framework**: JUnit 5, AssertJ, Mockito, Spring Boot Test
* **Total Module Tests**: 24
* **Total Service Tests**: 112
* **Total Execution Time**: 26.25 s
* **Final Status**: `BUILD SUCCESS`

---

## 3. Test Suites & Assertions Breakdown

### 1. `CompanyIndexDefinitionTest` (3 Tests)
* `testIndexConstants`: Verifies `hirrapp_companies_v1`, `hirrapp_companies_read`, `hirrapp_companies_write`, and `SCHEMA_VERSION=1`.
* `testMappingJsonLoads`: Asserts that `companies-index-v1.json` loads from the classpath with `company_name_analyzer`, `company_text_analyzer`, `company_keyword_normalizer`, and `"dynamic": "strict"`.
* `testMappingJsonCaching`: Validates in-memory caching so repeated reads avoid redundant I/O.

### 2. `CompanyIndexMappingValidatorTest` (9 Tests)
* `testValidateMappingJson_success`: Confirms valid canonical JSON schema passes validation.
* `testValidateMappingJson_rejectsNonStrictDynamic`: Asserts rejection if dynamic mapping is altered to `true`.
* `testValidateMappingJson_rejectsMissingProperty`: Confirms schema validation fails when required root properties are absent.
* `testValidateMappingJson_rejectsProhibitedField`: Validates detection and rejection of prohibited fields in mappings (e.g. `gstin`).
* `testValidateDocument_success`: Verifies compliant company document envelopes pass validation.
* `testValidateDocument_rejectsEntityTypeMismatch`: Rejects envelopes with mismatched `SearchEntityType` (e.g. `CANDIDATE`).
* `testValidateDocument_rejectsInvalidId`: Rejects non-deterministic document IDs (e.g. `comp_3001` vs `company:3001`).
* `testValidateDocument_rejectsBlankTitle`: Rejects envelopes with whitespace or blank company titles.
* `testValidateDocument_rejectsSensitiveAttribute`: Asserts that injecting sensitive fields (`gstin`) throws `SecurityException`.

### 3. `CompanyIndexProvisionerTest` (5 Tests)
* `testProvisionIndex_disabled_skipsGracefully`: Verifies graceful skip with status `SKIPPED_DISABLED` when OpenSearch is disabled.
* `testProvisionIndex_clientMissing_returnsError`: Validates error reporting when client bean is missing while enabled.
* `testProvisionIndex_alreadyExists_preservesIndex`: Validates non-destructive preservation when index already exists.
* `testProvisionIndex_doesNotExist_createsIndexAndAliases`: Verifies index creation and alias binding when index does not exist.
* `testProvisionIndex_clusterException_returnsError`: Asserts safe diagnostic handling when cluster communication fails.

### 4. `CompanyDocumentMappingTest` (7 Tests)
* `testCompleteMapping`: End-to-end mapping from `CompanySearchProjection` to canonical `SearchDocumentEnvelope`.
* `testStatusAndVisibility_unverifiedActive_mapsToCompanyInternal`: Validates unverified active companies map to `COMPANY_INTERNAL`.
* `testStatusAndVisibility_verifiedInactive_mapsToCompanyInternal`: Validates non-active companies map to `COMPANY_INTERNAL`.
* `testStatusAndVisibility_deletedOrArchived_mapsToDeleted`: Asserts `DELETED` and `ARCHIVED` status map to `SearchVisibility.DELETED`.
* `testNullAttributeSafety`: Asserts null strings default to empty strings, count to `0`, verified to `false`, status to `"ACTIVE"`.
* `testDataMinimization_excludesSensitiveFields`: Validates absence of tax IDs, bank details, and verification notes.
* `testNullValidation`: Validates non-null enforcement on projections and entity IDs.

---

## 4. Verification Evidence

```text
[INFO] Results:
[INFO] 
[INFO] Tests run: 112, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  26.254 s
[INFO] Finished at: 2026-11-01T21:10:46+05:30
[INFO] ------------------------------------------------------------------------
```

