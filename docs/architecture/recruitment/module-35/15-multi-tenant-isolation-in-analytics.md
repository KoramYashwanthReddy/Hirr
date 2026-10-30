# Multi-Tenant Isolation in Analytics

## 1. Isolation Guarantees

Analytics queries aggregate sensitive organizational recruitment data. Strict multi-tenant isolation is enforced at every layer:

1. **Gateway and Tenant Context Filter**:
   `TenantContextHolder` resolves the calling tenant ID from authenticated claims.
2. **Controller-Level Tenant Verification**:
   The `resolveAuthorizedCompanyId` method validates:
   - If the caller requests a `companyId` differing from their authorized company, the request is immediately aborted with `AccessDeniedException("Cross-tenant access forbidden")`.
   - Platform admins (`SUPER_ADMIN`, `ADMIN`) can query any company ID.
3. **Repository-Level Parameter Binding**:
   Every database query includes `WHERE company_id = :companyId`. No query executes without tenant scoping.

## 2. Prevention of Information Leakage

- Outbox event projections verify tenant ownership before mutating metrics.
- Export endpoints validate tenant ownership prior to file stream generation.
- Error messages do not reveal whether an unauthorized tenant exists.

