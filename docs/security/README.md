# Security Architecture

> **Verified against source on 2026-12-19.** Presence of security controls in source does not constitute an external security certification or penetration-test sign-off.

## Filter Chain & Authentication (`SecurityConfig.java`)

- **Stateless sessions:** `SessionCreationPolicy.STATELESS`, `@EnableWebSecurity`, `@EnableMethodSecurity`.
- **JWT lifecycle:** JJWT `0.12.6` (`JwtTokenProvider`, `JwtAuthenticationFilter`), refresh token rotation (`auth_refresh_tokens`), and optional Redis token blacklisting (`RedisTokenBlacklistStore`).
- **OAuth2 / OIDC:** `spring-security-oauth2-jose` verifies external OIDC tokens (Google/Microsoft) and mints HirrApp JWTs.
- **MFA & Passkeys:** `spring-security-webauthn`, `shared/mfa/` (`MfaPolicy`, `Passkeys`, `JdbcFactors`), and TOTP / OTP flows.
- **Request hardening:** `RateLimitingFilter`, `CorrelationFilter`, `GatewayHeaderSanitizationFilter`, `TenantContextFilter`, and terminal `.anyRequest().authenticated()` rule.
- **Known security review areas:** CSRF is disabled for stateless token APIs; CSP and endpoint-level ownership checks require per-module verification (see [audit register](../audits/README.md)).

## Security Domain Documents

- [IAM & Tenant Isolation](iam-and-tenant-isolation.md)
- [SSRF & Egress Hardening](ssrf-and-egress-hardening.md)
- [Auth, IAM & Tenant Flow Diagram](../architecture/diagrams/auth-iam-tenant-flow.puml)
