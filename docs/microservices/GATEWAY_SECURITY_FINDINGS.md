# Gateway Security Findings & Audit Log

This document records the verified security findings, severity classifications, remediation actions, and automated verification tests conducted during Module 14 — Gateway Security & Compatibility Certification.

## 1. Summary of Findings

| Finding ID | Title | Severity | Status | Affected Component | Verification Test |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **SEC-FIND-01** | Missing Tenant & Identity Headers in External Stripping Set | **High** | **RESOLVED** | `SanitizedHeaderHttpServletRequestWrapper.java` | `Module14GatewaySecurityAndCompatibilityCertificationTest.testUntrustedIdentityHeadersStripped` |
| **SEC-FIND-02** | Role Prefix Mismatch Between JWT and Route Authority Matrix | **Medium** | **RESOLVED** | `GatewayUserPrincipal.java` | `Module14GatewaySecurityAndCompatibilityCertificationTest.testAdminRouteAllowsPrefixedRoleAdmin` |
| **SEC-FIND-03** | Route Inventory Gaps for Canonical File Uploads & V1 Aliases | **Medium** | **RESOLVED** | `GatewayRouteRegistry.java`, `GatewayDispatcherController.java` | `Module14GatewaySecurityAndCompatibilityCertificationTest.testCanonicalRouteRegistryIntegrity` |
| **SEC-FIND-04** | Premature JWT (NBF) Contract Handling & Error Code Standardization | **Low** | **RESOLVED** | `GatewayJwtValidator.java` | `Module14GatewaySecurityAndCompatibilityCertificationTest.testPrematureTokenRejected` |
| **SEC-FIND-05** | Direct Internal Endpoint Access Filter Configuration Default | **Medium** | **RESOLVED** | `GatewayProperties.java` | `Module14GatewaySecurityAndCompatibilityCertificationTest.testDirectInternalRouteAccessForbidden` |

---

## 2. Detailed Finding Profiles

### Finding SEC-FIND-01: Missing Tenant & Identity Headers in External Stripping Set
* **Severity**: **High**
* **Affected Component**: `SanitizedHeaderHttpServletRequestWrapper.java`
* **Root Cause**: The initial untrusted header list omitted `X-Company-Id`, `X-Company-Roles`, `X-Organization-Id`, and custom `X-Hyrr-*` headers. An attacker could potentially pass `X-Company-Id: 999` to downstream services that accepted company ID from headers.
* **Remediation**: Added `x-company-id`, `x-company-roles`, `x-organization-id`, `x-user-email`, `x-caller-identity`, `x-caller-tenant`, `x-authenticated-role`, `x-authenticated-roles` to `UNTRUSTED_EXTERNAL_HEADERS`, and added wildcard prefix check `lower.startsWith("x-hyrr-")`.
* **Verification**: `Module14GatewaySecurityAndCompatibilityCertificationTest.testUntrustedIdentityHeadersStripped` asserts that all these headers are stripped to `null`.
* **Remaining Risk**: None.

### Finding SEC-FIND-02: Role Prefix Mismatch Between JWT and Route Authority Matrix
* **Severity**: **Medium**
* **Affected Component**: `GatewayUserPrincipal.java`
* **Root Cause**: Spring Security often assigns authorities with a `ROLE_` prefix (e.g., `ROLE_ADMIN`), whereas route definitions specify roles without the prefix (`ADMIN`). Direct string equality checks caused valid administrative tokens to be rejected with HTTP 403.
* **Remediation**: Added `normalizeRole(String r)` to strip `ROLE_` prefixes prior to case-insensitive comparison.
* **Verification**: `testAdminRouteAllowsPrefixedRoleAdmin` verifies that a token with `role: "ROLE_ADMIN"` cleanly accesses `/api/admin/**`.
* **Remaining Risk**: None.

### Finding SEC-FIND-03: Route Inventory Gaps for Canonical File Uploads & V1 Aliases
* **Severity**: **Medium**
* **Affected Component**: `GatewayRouteRegistry.java` & `GatewayDispatcherController.java`
* **Root Cause**: The dispatcher mapped `/api/resumes/**`, `/api/documents/**`, `/api/files/**`, but these were not registered in the default route registry, causing legitimate file uploads to return 404. Furthermore, `/api/v1/company/**`, `/api/v1/companies/**`, and `/api/v1/interviews/**` were missing.
* **Remediation**: Added canonical default route registrations with `UPLOAD` and `STANDARD` profiles. Simplified dispatcher mapping to `/api/**` and `/internal/**` to deterministically govern all edge traffic.
* **Verification**: `testCanonicalRouteRegistryIntegrity` and `testResumeUploadRouteProfile` verify all routes exist and resolve to `core` with proper profiles.
* **Remaining Risk**: None.

### Finding SEC-FIND-04: Premature JWT (NBF) Contract Handling & Error Code Standardization
* **Severity**: **Low**
* **Affected Component**: `GatewayJwtValidator.java`
* **Root Cause**: JJWT throws `PrematureJwtException` when a token contains a future `notBefore` (`nbf`) claim. This was caught under generic `JwtException` returning `INVALID_TOKEN` instead of a standardized, RFC 7519 compliant code.
* **Remediation**: Added an explicit catch block for `PrematureJwtException` returning `TOKEN_NOT_YET_VALID`.
* **Verification**: `testPrematureTokenRejected` confirms HTTP 401 with `code: GATEWAY_UNAUTHORIZED` and error message containing `nbf constraint`.
* **Remaining Risk**: None.

### Finding SEC-FIND-05: Direct Internal Endpoint Access Filter Configuration Default
* **Severity**: **Medium**
* **Affected Component**: `GatewayProperties.java`
* **Root Cause**: `properties.blockDirectInternalAccess` defaulted to `false`. While `GatewayDispatcherController` had a secondary check, the servlet filter `GatewayHeaderSanitizationFilter` allowed direct internal requests to proceed through to the controller rather than failing fast at the filter perimeter.
* **Remediation**: Changed `blockDirectInternalAccess` default to `true`.
* **Verification**: `testDirectInternalRouteAccessForbidden` confirms fast-fail HTTP 403 at the perimeter.
* **Remaining Risk**: None.
