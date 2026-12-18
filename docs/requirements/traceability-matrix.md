# Requirements Traceability Matrix

| ID | Requirement | Authoritative Source Evidence | Verification / Status |
| --- | --- | --- | --- |
| `REQ-0001` | Stateless JWT & method-level security on all non-public routes | `SecurityConfig.java`, `JwtAuthenticationFilter` | `IMPLEMENTED_UNVERIFIED` |
| `REQ-0002` | PostgreSQL 16 + JPA (`ddl-auto: validate`, `open-in-view: false`) + Flyway (`67` migrations) | `pom.xml`, `application.yaml`, `db/migration/` | `IMPLEMENTED_UNVERIFIED` |
| `REQ-0003` | Modular domain boundaries (`47` packages) with centralized response/error handling | `com.hyrrapp.modules.*`, `GlobalExceptionHandler.java` | `IMPLEMENTED_UNVERIFIED` |
| `REQ-0004` | Hybrid React 19 SPA + legacy role workspaces (`6` + `6` areas) | `frontend/src/app/routes.tsx`, `frontend/app/`, `frontend/auth/` | `IMPLEMENTED_UNVERIFIED` |
| `REQ-0005` | Externalized environment configuration with fail-closed production checks | `application.yaml`, `ConfigurationSafetyValidator.java`, `.env.example` | `IMPLEMENTED_UNVERIFIED` |
| `REQ-0006` | Multi-tenant company isolation (`X-Company-ID`) | `TenantContextFilter.java`, `TenantAuthorizationServiceImpl.java` | `IMPLEMENTED_UNVERIFIED` (`TenantScopedAuthoritiesTest` exists) |
| `REQ-0007` | Outbound SSRF protection & HMAC-SHA256 webhook signing | `OutboundNetworkSecurityService.java`, `WebhookDestinationValidator.java`, `WebhookSignature.java` | `IMPLEMENTED_VERIFIED` (`25/25` unit tests passed `2026-12-19`) |
| `REQ-0008` | MFA, Passkeys/WebAuthn & OIDC login | `shared/mfa/`, `spring-security-webauthn`, `spring-security-oauth2-jose` | `IMPLEMENTED_UNVERIFIED` |
| `REQ-0009` | Automated secret scanning & CycloneDX SBOM in CI | `.github/workflows/ci-cd.yml`, `scripts/audit/scan_secrets.py`, `pom.xml` | `IMPLEMENTED_VERIFIED` (SBOM generated in Maven build `2026-12-19`) |
| `REQ-0010` | Automated documentation link, diagram & hygiene validation | `scripts/audit/validate-docs.ps1`, `.github/workflows/docs-validation.yml` | `IMPLEMENTED_VERIFIED` (`2026-12-19`) |
