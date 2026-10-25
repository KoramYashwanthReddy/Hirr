# Module 43: Dynamic Job Form Engine & Posting Limits Test Runbook

This document details the automated verification suites for Module 43:

## 1. Jobs Service Tests (`hyrrapp-jobs-service`)
- **Suite**: `com.hyrrapp.jobs.Module43DynamicJobFormIntegrationTest`
- **Execution Command**:
  ```powershell
  .\mvnw.cmd test -f services/pom.xml -pl hyrrapp-jobs-service
  ```
- **Scope**:
  - `testArchitectureSafety_ZeroAccessToPort5432`: Verifies zero network connections to PostgreSQL 5432.
  - `testCreateDraftForm_Success`: Dynamic draft form creation.
  - `testDraftValidation_DuplicateFieldKeys_ThrowsBadRequest`: Rejects duplicate field keys within form.
  - `testDraftValidation_ChoiceWithoutOptions_ThrowsBadRequest`: Rejects single/multiple choice fields without options.
  - `testDraftValidation_CyclicDependency_ThrowsBadRequest`: Detects cyclic conditional dependencies without script eval.
  - `testPublishForm_CreatesImmutableVersion`: Version snapshot freeze.
  - `testDraftEvolution_DoesNotAlterPublishedVersion`: Confirms published version immutability during draft edits.
  - `testValidateSubmission_ValidAnswers_Passes`: Candidate answer validation across all field types.
  - `testValidateSubmission_MissingRequired_Fails`: Enforces required fields.
  - `testValidateSubmission_ConditionalVisibility_BypassesHiddenRequiredField`: Ensures hidden required conditional fields do not block submission.
  - `testPostingQuota_FreePlanLimitEnforced`: Rejects exceeding Free posting quota (5 active jobs) with HTTP 422 `QUOTA_EXCEEDED`.
  - `testPostingQuota_UpgradeAllowsMoreJobs`: Verifies plan upgrade dynamically increases active posting limit.
  - `testPublishJob_ValidatesAssignedFormBelongsToCompanyAndPublished`: Ensures jobs can only link to published forms owned by the same company.
  - `testTenantIsolation_CannotAccessAnotherCompanyForm`: Blocks cross-company access with HTTP 403 Forbidden.
  - `testInternalS2S_GetFormSchemaAndValidate`: Verifies S2S inter-service endpoints for Applications Service (Module 44).

## 2. Monolith Regression Verification
- **Execution Command**:
  ```powershell
  .\mvnw.cmd test -Dtest=JobManagementAndDynamicFormEngineIntegrationTest,Module41EnterpriseSecurityIntegrationTest
  ```
- **Results**:
  - `Module41EnterpriseSecurityIntegrationTest`: 19/19 PASS
  - `JobManagementAndDynamicFormEngineIntegrationTest`: 18/18 PASS
  - Total: 37/37 PASS

## 3. Microservices Reactor Verification
- **Execution Command**:
  ```powershell
  .\mvnw.cmd test -f services/pom.xml
  ```
- **Results**: 15 modules, 347/347 tests PASS.
