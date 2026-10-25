# MODULE 11 — SECURITY TEST REPORT

**Project:** HirrApp Microservices Platform  
**Module:** 11 of 50 — Internal Service Authentication  
**Date of Execution:** 2026-10-24  
**Operating System:** Windows 11  
**Java Version:** OpenJDK 21  
**Maven:** Apache Maven 3.9+ (`.\mvnw.cmd`)  
**Test Framework:** JUnit 5, AssertJ, Spring MockMvc, Mockito  

---

## 1. Test Execution Commands & Verification Summary

### 1.1 Full Reactor Test Execution
* **Command:** `.\mvnw.cmd -f services/pom.xml test`
* **Working Directory:** `d:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend`
* **Exit Code:** `0` (BUILD SUCCESS)
* **Execution Duration:** `1 min 02 sec`
* **Overall Results:**
  - Modules: 5 (Aggregator, Common, Gateway, Notification, Billing)
  - Total Tests Run: **116**
  - Failures: **0**
  - Errors: **0**
  - Skipped: **0**

### 1.2 Targeted Submodule Test Execution
* **Command:** `.\mvnw.cmd -f services/hyrrapp-common/pom.xml test`
* **Working Directory:** `d:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend`
* **Exit Code:** `0` (BUILD SUCCESS)
* **Execution Duration:** `9.249 sec`
* **Total Tests in Module:** **81**
* **Failures:** `0`, **Errors:** `0`, **Skipped:** `0`

---

## 2. Module 11 Test Suite Breakdown

**Suite:** [`Module11InternalServiceAuthenticationTest.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/test/java/com/hyrrapp/common/communication/Module11InternalServiceAuthenticationTest.java)  
**Tests Run:** 11 | **Passed:** 11 | **Failed:** 0 | **Skipped:** 0  

| Test Name | Acceptance Criteria Verified | Result | Duration |
| :--- | :--- | :--- | :--- |
| `testValidHmacAuthenticationAndAuthorityAssignment` | AC-04, AC-05, AC-07 | **PASSED** | 8 ms |
| `testUnknownCallerServiceRejectedEvenWithValidKey` | AC-06 | **PASSED** | 4 ms |
| `testMissingCredentialsRejected` | AC-05, AC-06 | **PASSED** | 2 ms |
| `testExpiredHmacSignatureRejected` | AC-04, AC-05 | **PASSED** | 3 ms |
| `testReplayAttackRejected` | AC-04, AC-12 | **PASSED** | 5 ms |
| `testFallbackPresharedKeyAuthentication` | AC-05 | **PASSED** | 2 ms |
| `testSeparationOfServiceIdentityAndDelegatedUserIdentity` | AC-08, AC-09, AC-10 | **PASSED** | 6 ms |
| `testServiceAuthorizerMatrixRules` | AC-07 | **PASSED** | 3 ms |
| `testAuthenticatedCallerUnauthorizedOperationRejected` | AC-07 | **PASSED** | 4 ms |
| `testQueryParameterTamperingFailsHmac` | AC-04 | **PASSED** | 3 ms |
| `testSensitiveDataRedactorMasking` | AC-11 | **PASSED** | 2 ms |

---

## 3. Downstream Service Regression Verification

1. **`hyrrapp-notification-service`:**
   - 3 tests run, 0 failures, 0 errors.
   - Internal dispatch (`/internal/notifications/dispatch`) and webhooks (`/internal/notifications/webhook`) tested with authenticated caller identities (`hirrapp-gateway`, `hirrapp-interview`).
   - Unauthenticated requests rejected with HTTP 403.
2. **`hyrrapp-billing-service`:**
   - 7 tests run, 0 failures, 0 errors.
   - Internal entitlement resolution (`/internal/billing/entitlements/303`) verified using HMAC signature from `hirrapp-jobs`.
   - Direct unauthenticated access rejected with HTTP 403.
3. **`hyrrapp-gateway`:**
   - 25 tests run, 0 failures, 0 errors.
   - Route inventory, JWT validation, header sanitization, circuit breakers, and internal route blocking (`/internal/**`) fully verified.

---

## 4. Protected Database & Infrastructure Isolation Evidence

* **PostgreSQL Port 5432 Status:** **100% UNTOUCHED**.
* All tests in `hyrrapp-billing-service` and `hyrrapp-notification-service` use in-memory H2 databases (`jdbc:h2:mem:billing_db` and `jdbc:h2:mem:notification_db`).
* Zero network connections were made to host port `5432`.
* No live database migrations, table drops, or resets were performed.
