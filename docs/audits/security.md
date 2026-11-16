# Security audit notes

## Verified configuration

- `src/main/java/com/hyrrapp/config/SecurityConfig.java` enables `@EnableMethodSecurity` and configures stateless sessions.
- Authentication chain includes JWT, API key, rate-limit, correlation, tenant-context, internal-service, platform-maintenance, logging and gateway sanitation filters.
- Most unmatched requests require authentication; method-level `@PreAuthorize` is present across modules.
- Password encoder bean uses BCrypt. JWT secret is property-backed (`JWT_SECRET`); secret values were not read.
- CORS and CSP are configured in the same security configuration.

## Risks requiring follow-up

| ID | Severity | Evidence | Risk / next verification |
|---|---|---|---|
| RISK-0001 | P1_HIGH | `application.yaml`: `ddl-auto` default is `update` | Confirm production profile overrides to a migration-managed, non-mutating mode. |
| RISK-0002 | P2_MEDIUM | `SecurityConfig.java`: CSRF disabled; stateless configuration | Confirm browser credentials are not ambient cookies and test CSRF assumptions. |
| RISK-0003 | P2_MEDIUM | CSP permits `unsafe-inline`, `unsafe-eval`, broad `https:` | Review required sources and remove broad directives where possible. |
| RISK-0004 | P1_HIGH | Annotation role strings differ from canonical `Role` enum | Test granted authorities and access-denied behavior per route. |
| RISK-0005 | P1_HIGH | Large controller surface and custom authorization beans | Run route-level authorization matrix including cross-tenant/resource-ID attacks. |

These are audit risks, not confirmed exploitable vulnerabilities. No dynamic security tests were run.
