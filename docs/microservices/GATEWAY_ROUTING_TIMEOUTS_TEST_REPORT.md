# Module 13 Test Report — Gateway Routing, Timeouts & Request Limits

**Module:** 13 of 50  
**Phase:** C — API Gateway, Security & Traffic Management  
**Author:** Senior Security Test Engineer & Senior QA Governance Engineer  
**Status:** COMPLETE (All Tests Passing: 136/136 Reactor, 44/44 Gateway)  
**Execution Timestamp:** 2026-10-24T19:29:44+05:30  
**Protected Database Invariant:** Host PostgreSQL on port `5432` verified untouched.

---

## 1. Test Execution Commands & Verified Outcomes

### 1.1 Gateway Service Verification
- **Command:** `.\mvnw.cmd -f services/hyrrapp-gateway/pom.xml test`
- **Working Directory:** `d:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend`
- **Exit Code:** `0` (BUILD SUCCESS)
- **Total Tests Run:** 44
- **Passed:** 44
- **Failed:** 0
- **Errors:** 0
- **Skipped:** 0
- **Execution Time:** 23.891 s

### 1.2 Full Microservices Reactor Verification
- **Command:** `.\mvnw.cmd -f services/pom.xml test`
- **Working Directory:** `d:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend`
- **Exit Code:** `0` (BUILD SUCCESS)
- **Total Tests Run:** 136
  - `hyrrapp-common`: 81 tests (Passed: 81, Failed: 0)
  - `hyrrapp-gateway`: 44 tests (Passed: 44, Failed: 0)
  - `hyrrapp-notification-service`: 4 tests (Passed: 4, Failed: 0)
  - `hyrrapp-billing-service`: 7 tests (Passed: 7, Failed: 0)
- **Passed:** 136
- **Failed:** 0
- **Errors:** 0
- **Skipped:** 0
- **Execution Time:** 55.231 s

---

## 2. Module 13 Test Matrix (`Module13GatewayRoutingTimeoutsAndLimitsTest`)

| Test Method | Test Objective | Acceptance Criteria Verified | Result |
|---|---|---|---|
| `testDeterministicRouteSpecificityMatching` | Verifies specific route `/api/v1/jobs/form/**` deterministically beats broader wildcard `/api/v1/jobs/**` using `AntPathMatcher` specificity comparator. | AC-04 | **PASS** |
| `testDestinationValidationBlocksUnapprovedTargets` | Verifies route definition pointing to an untrusted target (`malicious-external-proxy`) is blocked with HTTP 502 `GATEWAY_INVALID_TARGET`. | AC-05 | **PASS** |
| `testPolicyResolverTimeouts` | Validates `GatewayPolicyResolver` resolves correct connect and read timeouts across `FAST_API`, `COMPLEX_API`, and explicit route overrides. | AC-06, AC-07 | **PASS** |
| `testUpstreamTimeoutReturns504` | Validates upstream response timeout (`ResourceAccessException` / `SocketTimeoutException`) returns HTTP 504 `GATEWAY_UPSTREAM_TIMEOUT` without leaking internal IP addresses. | AC-08, AC-19 | **PASS** |
| `testAuthEndpointPayloadSizeLimitEnforcement` | Verifies auth endpoint rejects payloads exceeding 64 KB with HTTP 413 `PAYLOAD_TOO_LARGE` without forwarding downstream. | AC-10 | **PASS** |
| `testDynamicJobFormLargePayloadSupported` | Verifies Dynamic Job Form and application routes successfully accept valid 2 MB submissions (within 5 MB form limit). | AC-18 | **PASS** |
| `testFileUploadRoutes10MbLimit` | Verifies resume and document upload routes allow up to 10 MB and reject payloads exceeding 10 MB (e.g. 11 MB). | AC-11 | **PASS** |
| `testUriTooLongRejected` | Verifies request URIs exceeding 2,048 characters are rejected with HTTP 414 `URI_TOO_LONG`. | AC-12 | **PASS** |
| `testOversizedHeadersRejected` | Verifies request headers exceeding 16 KB are rejected with HTTP 431 `HEADERS_TOO_LARGE`. | AC-12 | **PASS** |
| `testOutboundConcurrencyBulkheadRejection` | Verifies saturated outbound concurrency triggers HTTP 503 `GATEWAY_CAPACITY_EXHAUSTED` with `Retry-After: 2`, and permits are cleanly released. | AC-14, AC-15, AC-16 | **PASS** |

---

## 3. Environment Isolation & Protected Database Audit

- **PostgreSQL Port 5432:** Zero connections were made to `localhost:5432` during test compilation or execution. Tests used MockMVC, mocked downstream REST endpoints, and in-memory isolated test doubles (`jdbc:h2:mem:notification_db`, `jdbc:h2:mem:billing_db`).
- **No Unsafe Retries:** Non-idempotent HTTP `POST` requests did not trigger retry loops under timeout conditions.
