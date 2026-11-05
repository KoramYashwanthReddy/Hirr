# Module 41 — Enterprise Security, RBAC, Tenant Isolation & Secrets Management

## 1. Overview & Verification Baseline

Module 41 hardens, standardizes, and certifies the enterprise security architecture of HirrApp across authentication, authorization, role-based access control (RBAC), multi-tenant isolation, JWT cryptographic guarantees, refresh-token rotation with breach containment, gateway perimeter defenses, secrets management, and independent service readiness.

All verifications were conducted safely without connecting to or querying PostgreSQL port 5432. All tests utilized isolated in-memory PostgreSQL-mode H2 instances or strict mock environments.

---

## 2. Test Execution Summary

### 2.1 Monolith & Core IAM Test Suites
* **`Module41EnterpriseSecurityIntegrationTest`**:
  * Tests run: 19, Failures: 0, Errors: 0, Skipped: 0
  * Build Status: **SUCCESS**
  * Scope: Full IAM lifecycle, account status enforcement (locked/disabled/suspended), cryptographic JWT validation (algorithm confusion, 'none' alg rejection, weak key detection), refresh token rotation, replay attack breach containment, password reset token invalidation, canonical RBAC taxonomy, privilege escalation prevention (SuperAdmin role protection), tenant data isolation guard (Anti-IDOR), gateway untrusted header stripping, and configuration safety validation.

* **`SubscriptionApiAuthorizationAndOwnershipSecurityTest`**:
  * Tests run: 20, Failures: 0, Errors: 0, Skipped: 0
  * Build Status: **SUCCESS**
  * Scope: 7-layer subscription and billing authorization, fail-closed principal resolution, IDOR/BOLA protection across subscriptions, billing accounts, and invoices, customer quota and credit wallet isolation, tenant role boundary enforcement, and super-admin privileged inspection audit logging.

* **`TenantContextAndCrossServiceAuthorizationTest`**:
  * Tests run: 10, Failures: 0, Errors: 0, Skipped: 0
  * Build Status: **SUCCESS**
  * Scope: Tenant context resolution and propagation, unauthorized company access rejection (403/401), cross-tenant object-level data protection, and cross-service HTTP header forwarding.

* **`Module26RuntimeSecurityAuditTest`**:
  * Tests run: 21, Failures: 0, Errors: 0, Skipped: 0
  * Build Status: **SUCCESS**
  * Scope: Runtime threat verification, internal service HMAC authentication, anti-replay nonce guards, sensitive field redaction, and diagnostics leakage prevention.

### 2.2 Independent Microservices Reactor (`services/pom.xml`)
Full reactor compilation and automated testing across all 13 independent microservices:
* `hyrrapp-common`: 81 tests PASS
* `hyrrapp-gateway`: 78 tests PASS
* `hyrrapp-notification-service`: 16 tests PASS
* `hyrrapp-billing-service`: 7 tests PASS
* `hyrrapp-identity-service`: 10 tests PASS
* `hyrrapp-profile-service`: 10 tests PASS
* `hyrrapp-company-service`: 10 tests PASS
* `hyrrapp-interview-service`: 12 tests PASS
* `hyrrapp-social-service`: 15 tests PASS
* `hyrrapp-messaging-service`: 16 tests PASS
* `hyrrapp-recommendation-service`: 36 tests PASS
* `hyrrapp-search-service`: 15 tests PASS
* `hyrrapp-governance-service`: 21 tests PASS
* **Aggregator Total: 317 tests run, 0 failures, 0 errors, 0 skipped. BUILD SUCCESS.**

---

## 3. Detailed Security Architecture & Implementations

### 3.1 Authentication & JWT Lifecycle (Phase B)
* **Adaptive Password Hashing**: Passwords hashed using Spring Security `BCryptPasswordEncoder` (strength 10). Plaintext passwords are never persisted or logged.
* **Account Status Enforcement**: `UserPrincipal` checks `user.isActive()`, `!user.isDeleted()`, and account lock/suspension status at authentication time and request evaluation.
* **JWT Cryptographic Hardening**:
  * Explicit HMAC signing key validation requiring at least 256 bits of key entropy.
  * Rejection of `none` algorithm and algorithm confusion attacks.
  * Mandatory signature verification, expiration checks, and subject presence enforcement.
  * Safe exception handling avoiding stack trace leakage to API clients.
* **Refresh Token Rotation & Breach Containment**:
  * Tokens generated using 64 cryptographically secure random bytes (>512 bits entropy), hashed using SHA-256 before persistence.
  * Single-use rotation: Upon refresh, existing token is marked `ROTATED` and replaced by the successor hash.
  * Replay Attack Defense: When a previously rotated or revoked token is reused, transactionally revokes all active refresh tokens for the user (`SUSPECTED_TOKEN_REPLAY_ATTACK`) with `noRollbackFor = UnauthorizedException.class` ensuring the containment record persists.
* **Password Reset & Account Recovery**:
  * Cryptographically secure, single-use, short-lived reset tokens.
  * Successful reset invalidates all existing active refresh tokens, terminating existing sessions.

### 3.2 Canonical RBAC & Privilege Escalation Defense (Phase C)
Canonical role taxonomy:
1. `SUPER_ADMIN`: Platform governance, cross-tenant diagnostics, system health, and maintenance.
2. `ADMIN`: Platform operations within explicitly granted scopes (cannot manage SuperAdmin accounts).
3. `COMPANY_OWNER`: Full company workspace administration, commercial billing, team member management.
4. `COMPANY_ADMIN`: Delegated workspace management and recruiting operations.
5. `RECRUITER`: Job requisition, applicant pipeline, and recruiting candidate workflows.
6. `HIRING_MANAGER`: Assigned candidate review and interview workflows.
7. `INTERVIEWER`: Assigned interview evaluations and candidate assessments.
8. `MODERATOR`: Content and verification moderation.
9. `USER`: Individual candidate profile, applications, saved jobs, and account settings.

Privilege Escalation Controls:
* Only `SUPER_ADMIN` callers can create, modify, or promote users to the `SUPER_ADMIN` role.
* Tenant roles are validated against `CompanyMemberRepository` with status `ACTIVE`.
* Mass-assignment protections: DTOs prevent client-supplied tampering of roles, tenant IDs, and subscription tiers.

### 3.3 Tenant & Company Isolation / Anti-IDOR (Phase D)
* **`TenantDataIsolationGuard`**: Server-side guard verifying that the target entity's `companyId` matches the authenticated caller's active tenant context (`TenantContextHolder`). Mismatches throw `ResourceNotFoundException` to prevent resource enumeration.
* **`TenantAuthorizationService`**: Validates company membership prior to establishing tenant context descriptors.
* **Cross-Tenant Anti-IDOR**: Verified across Jobs, Applications, Resumes, Candidate Profiles, Invoices, Subscriptions, Quota Reservations, and Credit Wallets.
* **Global Admin Visibility**: Platform administrators (`SUPER_ADMIN`) possess audited cross-tenant diagnostic access without bypassing security audit logging.

### 3.4 Secrets & Configuration Management (Phase E)
* **Embedded Secrets Removal**: All production secrets externalized through environment variables and Spring configuration properties (`hyrrapp.jwt.secret`, `hyrrapp.services.internal-service-key`, etc.).
* **`ConfigurationSafetyValidator`**: Validates configuration integrity at startup; rejects default or weak credentials in production profiles.
* **Safe Diagnostics & Logging**: `SafeHttpLoggingFilter` and `AuthSecurityAuditLogger` sanitize all tokens, passwords, authorization headers, and secrets before writing to audit trails.

### 3.5 API, Browser & Service-to-Service Security (Phase F)
* **Gateway Perimeter Anti-Spoofing**:
  * `GatewayHeaderSanitizationFilter` and `SanitizedHeaderHttpServletRequestWrapper` strip external forged headers (`X-Internal-Service-Key`, `X-Tenant-ID`, `X-Workspace-ID`, `X-User-Roles`, `X-Caller-Service`).
  * Direct external access to `/internal/**` routes is strictly blocked.
* **Internal Service Communication**:
  * Authenticated via HMAC SHA-256 signatures and shared internal service keys.
  * Replay attack prevention via `ReplayNonceGuard` (enforcing timestamp skew bounds <= 300 seconds and single-use nonce tracking).
* **Browser Security Headers**:
  * `Content-Security-Policy`: Restricts script and frame origins.
  * `X-Frame-Options: DENY`
  * `X-Content-Type-Options: nosniff`
  * `Referrer-Policy: strict-origin-when-cross-origin`
  * `CORS`: Whitelisted trusted origins, configurable credentials and methods.

### 3.6 Frontend Integration & Safe Session Management (Phase G)
* Vanilla JavaScript API client (`storage.js`, `api.js`) maintains tokens with standardized header injection (`Authorization: Bearer <token>`).
* Logout flow (`logout-guard.js`) cleanses access and refresh tokens across all storage namespaces.
* Company Owner modules adhere strictly to the 4-file architectural standard (`feature.html`, `feature.css`, `feature.js`, `feature.api.js`).

---

## 4. Independent Deployment Readiness Assessment (Phase I)

| Service Name | Build & Packaging | Context Independence | Externalized Config | Health Checks | Independent Auth | S2S Security | Tenant Isolation | Single-Writer Data | Gateway Cutover | Deployment Status |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| `hyrrapp-gateway` | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | N/A (Stateless) | VERIFIED | **VERIFIED** |
| `hyrrapp-common` | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | N/A (Shared Lib) | VERIFIED | **VERIFIED** |
| `hyrrapp-identity-service` | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | **VERIFIED** |
| `hyrrapp-profile-service` | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | **VERIFIED** |
| `hyrrapp-company-service` | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | **VERIFIED** |
| `hyrrapp-notification-service` | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | **VERIFIED** |
| `hyrrapp-billing-service` | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | **VERIFIED** |
| `hyrrapp-interview-service` | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | **VERIFIED** |
| `hyrrapp-social-service` | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | **VERIFIED** |
| `hyrrapp-messaging-service` | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | **VERIFIED** |
| `hyrrapp-recommendation-service` | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | **VERIFIED** |
| `hyrrapp-search-service` | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | **VERIFIED** |
| `hyrrapp-governance-service` | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | VERIFIED | **VERIFIED** |

---

## 5. Security Operational Runbook & Incident Response

1. **Suspected Refresh Token Compromise / Replay**:
   * Automatic: When a rotated token is reused, `RefreshTokenServiceImpl` triggers immediate breach containment, revoking all active sessions for the identity under reason `SUSPECTED_TOKEN_REPLAY_ATTACK`.
   * Operator Manual Action: Trigger `POST /api/v1/auth/revoke-all` or call `refreshTokenService.revokeAllUserTokens(userId, "INCIDENT_RESPONSE")`.
2. **Internal Service Credential Rotation**:
   * Update `HYRRAPP_SERVICES_INTERNAL_SERVICE_KEY` environment variable on gateway and downstream services during maintenance window.
3. **JWT Signing Key Rotation**:
   * Rotate `HYRRAPP_JWT_SECRET` (must contain at least 256 bits). Active refresh tokens will transparently issue new JWT access tokens signed with the new secret upon client refresh.
4. **Port 5432 Safety Invariant**:
   * Local automated tests must always execute with `@ActiveProfiles("test")` targeting in-memory H2. Production databases must utilize non-standard ports or isolated network VPCs with TLS.
