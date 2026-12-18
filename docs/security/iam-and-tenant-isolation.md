# IAM & Multi-Tenant Isolation

## Role Vocabularies

- **Global `Role`** (`com.hyrrapp.modules.auth.entity.Role`): `USER`, `ADMIN`, `SUPER_ADMIN`, `MODERATOR`, `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`, plus support and customer-success roles (`SUPPORT_*`, `TECHNICAL_SUPPORT_SPECIALIST`, `BILLING_SUPPORT_SPECIALIST`, `TRUST_SAFETY_SPECIALIST`, `ESCALATION_MANAGER`, `CUSTOMER_SUCCESS_MANAGER`).
- **Company-scoped `CompanyRole`:** Five company-scoped roles evaluated against active `company_members` memberships.
- **Support-scoped `SupportRole`:** Dedicated support role vocabulary.

## Tenant Isolation Flow (`com.hyrrapp.common.tenant`)

1. `TenantContextFilter` clears any prior `TenantContextHolder` state and strips inherited company-role authorities from other memberships.
2. When `X-Company-ID` is supplied, `TenantAuthorizationService` (`TenantAuthorizationServiceImpl`) verifies active membership in `company_members` before granting the company-scoped authority for that request.
3. Without a verified company membership, no company-role authority is attached to the Spring Security context.
4. `TenantDataIsolationGuard` and `TenantSecurityAuditLogger` provide service-layer assertions and security audit logging.

> **Verification note:** `TenantScopedAuthoritiesTest` covers the request-local authority boundary; domain services reading `User.role` directly still require per-endpoint tenant review.
