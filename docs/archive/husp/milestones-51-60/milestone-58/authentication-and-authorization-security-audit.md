# Authentication and Authorization Security Audit

## 1. Authentication Architecture Audit
The Hirr Unified Search Platform (HUSP) relies strictly on stateless authentication governed by Spring Security 6.x and JWT tokens:
* **Stateless Session Management**: `SessionCreationPolicy.STATELESS` ensures that search nodes hold zero server-side user session state, preventing session hijacking, fixation, or cluster synchronization issues.
* **Filter Chain Ordering**: `SearchJwtAuthenticationFilter` intercepts inbound HTTP requests before Spring Security's authorization filters.
* **Cryptographic Signature Verification**: Tokens are cryptographically validated against the configured HMAC secret using SHA-256 or RSA. Tokens with expired `exp` claims or invalid signatures are rejected immediately with HTTP 401 Unauthorized.
* **Context Propagation**: Upon successful JWT validation, a trusted `SearchPrincipal` is instantiated and populated into the `SecurityContextHolder`.

## 2. Role-Based Access Control (RBAC) Audit
Authorization is enforced across two complementary layers:
1. **Endpoint Protection (`@PreAuthorize`)**:
   * Public discovery endpoints (`/api/v1/search/jobs/**`, `/api/v1/search/companies/**`) allow unauthenticated or authenticated access.
   * Recruitment endpoints (`/api/v1/search/candidates/**`, `/api/v1/search/documents/**`) require `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`, or `ROLE_ADMIN`.
   * Platform administrative endpoints (`/api/v1/search/admin/**`) require `ROLE_ADMIN`, `ROLE_SUPERADMIN`, or `ROLE_SUPER_ADMIN`.
2. **Service-Level Access Assertions (`SearchAuthorizationService`)**:
   * Explicit programmatic checks (`assertDomainAccess`) prevent access even if misrouted or invoked internally.
   * Standard candidates attempting candidate searches receive an explicit `AccessDeniedException`.

## 3. Threat Model & Verification Matrix
| Threat Scenario | Evaluated Invariant | Audit Result | Evidence |
| :--- | :--- | :--- | :--- |
| **Expired JWT Token** | Token past expiry timestamp rejected with 401 | VERIFIED | `SearchJwtTokenProvider.validateToken` checks `claims.getExpiration().before(new Date())`. |
| **Forged Signature** | Modified payload or signature rejected | VERIFIED | HMAC-SHA256 signature verification fails; rejected. |
| **Missing Authentication** | Unauthenticated candidate domain search | VERIFIED | Rejected via `assertDomainAccess` (`TC-58-01`). |
| **Privilege Escalation** | Candidate user querying recruiter endpoints | VERIFIED | Blocked with 403 Forbidden (`TC-58-02`). |
| **Admin Route Probe** | Non-admin querying `/api/v1/search/admin/**` | VERIFIED | Blocked at Spring Security filter layer. |

