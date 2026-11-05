# Security Audit

**Scope:** Static review anchors and full-suite evidence only; this is not a penetration test or production control validation.

## Implemented controls found

- `src/main/java/com/hyrrapp/config/SecurityConfig.java`: stateless Spring Security chain, path/role matchers, JWT and API-key filters, CORS/security headers, rate-limit and correlation filters. Effective behavior for every route was not exhaustively verified.
- `modules/auth/security/JwtTokenProvider.java`: signed JWT validation with HMAC algorithm check and minimum key-material length.
- Tenant/context, company membership and billing permission code exists. The latest full run passed all 4,631 tests, including recommendation tenant security and lifecycle suites. This does not replace a route-by-route authorization review or production penetration test; see the [40-module verification matrix](platform-verification-matrix.md).
- `application-prod.yaml` requires `JWT_SECRET` and `HYRRAPP_INTERNAL_SERVICE_KEY`. Compose previously supplied a fixed JWT secret and database password while defaulting to the `prod` profile; Compose now requires both secret values and the internal key.
- `.env.example` contains placeholders, not usable credentials, and now documents the internal service key. Actual `.env` values were not read or copied.

## Changes

- Removed production-profile fixed secret/password defaults from `docker-compose.yml` and require `DB_PASSWORD`, `JWT_SECRET`, and `HYRRAPP_INTERNAL_SERVICE_KEY` at Compose interpolation time.
- Updated `.env.example` to document the internal key as a distinct secret.
- `JwtAuthenticationFilter` now clears partial security context on authentication setup exceptions and logs the exception class for diagnosis without dumping request details. It continues unauthenticated; protected routes remain subject to Spring authorization.

## Open risks

Verify every API route and object-level check, test revoked/stale memberships, validate secret rotation and production configuration, and run dependency/secret scanning. The current Maven suite uses H2 and disables Redis; no real PostgreSQL/Redis, live credentials, provider callbacks, or production access were used. The workflow file contains fallback values for test database/JWT configuration; replace them with explicit CI secrets or test-only values before relying on that workflow.
