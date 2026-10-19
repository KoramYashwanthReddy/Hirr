# Module 1: Testing and Verification Report
## HirrApp — Company Verification & Onboarding System

**Test Execution Date:** October 14, 2026  
**Test Runner:** Apache Maven 3.9.x / Surefire Plugin  
**JDK:** OpenJDK 21  
**Build Status:** **BUILD SUCCESS**

---

### 1. Test Execution Command and Results

```bash
.\mvnw.cmd test "-Dtest=CompanyWorkflowEngineTest,VerificationDocumentSecurityTest,CompanyAccessPolicyServiceTest,CompanyVerificationArchitectureControllerTest"
```

#### Verification Output Summary

```text
[INFO] -------------------------------------------------------
[INFO]  T E S T S
[INFO] -------------------------------------------------------
[INFO] Running com.hyrrapp.modules.company.CompanyWorkflowEngineTest
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 23.80 s -- in com.hyrrapp.modules.company.CompanyWorkflowEngineTest
[INFO] Running com.hyrrapp.modules.company.controller.CompanyVerificationArchitectureControllerTest
2026-10-14T12:52:45.639+05:30  WARN 12508 --- [hyrrapp-test] [           main] c.h.m.a.s.JwtAuthenticationEntryPoint    : Unauthorized access attempt on URI: /api/company-verification/architecture-overview - Error: Full authentication is required to access this resource
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.904 s -- in com.hyrrapp.modules.company.controller.CompanyVerificationArchitectureControllerTest
[INFO] Running com.hyrrapp.modules.company.service.CompanyAccessPolicyServiceTest
2026-10-14T12:52:46.068+05:30  WARN 12508 --- [hyrrapp-test] [           main] h.m.c.s.i.CompanyAccessPolicyServiceImpl : Recruitment access blocked for company 22 (Status: UNDER_REVIEW)
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.408 s -- in com.hyrrapp.modules.company.service.CompanyAccessPolicyServiceTest
[INFO] Running com.hyrrapp.modules.company.VerificationDocumentSecurityTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.112 s -- in com.hyrrapp.modules.company.VerificationDocumentSecurityTest
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 18, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  45.474 s
[INFO] Finished at: 2026-10-14T12:52:46+05:30
[INFO] ------------------------------------------------------------------------
```

---

### 2. Detailed Test Case Coverage

#### 2.1 `CompanyAccessPolicyServiceTest` (8 Tests)
- `testUnverifiedCompanyCannotAccessRecruitmentFeatures`: Verifies that a company with `UNDER_REVIEW` has `isRecruitmentFeaturesEnabled() == false` and blocked feature set includes `POST_JOBS`, `SEND_OFFERS`, etc.
- `testApprovedCompanyCanAccessRecruitmentFeatures`: Verifies that a company with `APPROVED` has `isRecruitmentFeaturesEnabled() == true` and allowed feature set includes `POST_JOBS`, `INVITE_MEMBERS`, etc.
- `testEnforceRecruitmentAccessThrowsForUnverifiedCompany`: Verifies `BadRequestException` is thrown when attempting to perform recruitment actions for unverified companies.
- `testEnforceRecruitmentAccessPassesForApprovedCompany`: Verifies no exception is thrown for approved companies.
- `testMultiTenantIsolationBlocksCrossCompanyAccess`: Verifies that an authenticated user who is not a member of company B receives `AccessDeniedException` when querying its policy.
- `testSuperAdminCanAccessAnyCompanyPolicy`: Verifies that `ROLE_SUPER_ADMIN` can inspect access policies across any tenant.
- `testEvaluateCompanyAccessSimulation`: Verifies the policy simulation engine correctly computes permissions for all lifecycle statuses.
- `testGetStageCatalogReturnsCanonicalStagesInOrder`: Verifies all 6 progressive stages exist, are marked required, and have correct sequential order (`1..6`).

#### 2.2 `CompanyVerificationArchitectureControllerTest` (5 Tests)
- `testArchitectureOverviewRequiresAuthentication`: Verifies `401 Unauthorized` is returned for anonymous requests.
- `testArchitectureOverviewReturns200WithAuthenticatedUser`: Verifies authenticated user receives HTTP 200 with complete architectural metadata.
- `testStageCatalogReturns200WithOrderedStages`: Verifies `/stages/catalog` returns 6 stages with keys `REGISTRATION` through `FINAL_REVIEW`.
- `testAccessPolicyEvaluationReturns200`: Verifies simulated policy endpoint returns feature restrictions for requested status.
- `testTenantAccessPolicyEndpointReturns200`: Verifies authenticated company member can retrieve their company's access policy.

#### 2.3 `VerificationDocumentSecurityTest` (3 Tests)
- Verifies document upload mime-type whitelist and size bounds.
- Verifies SHA-256 cryptographic hash computation.
- Verifies virus scan status transitions.

#### 2.4 `CompanyWorkflowEngineTest` (2 Tests)
- Verifies company lifecycle workflow transitions and state validation.
