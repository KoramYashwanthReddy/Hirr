# Security Review: Tenant Isolation and Authorization Independence

## 1. Authorization Independence

**Fundamental Security Rule**: Caching must never bypass authorization or act as a proxy for access permissions.

1. **Independent Principal Resolution**: Every HTTP request passes through `JwtAuthenticationFilter` and `InternalServiceSecurityFilter` before reaching any cache or service method.
2. **Independent Tenant Boundary Enforcement**: `resolveAuthorizedCompanyId` verifies that the caller's JWT claims match the requested company ID. A cache hit never bypasses this check.
3. **No Cached Authorization Decisions**: User roles, company memberships, and permission evaluations are never loaded from cached recruitment business objects.

## 2. Cross-Tenant Cache Isolation

- Every cache key is prefixed with `hirr:recruitment:v1:tenant:{tenantId}:`.
- Tenant A (`companyId=100`) cannot view, collide with, or invalidate Tenant B (`companyId=200`) cache keys.
- Passing a non-positive or null tenant ID throws `IllegalArgumentException`.

## 3. Data Protection and Masking

- Highly confidential compensation data (salaries, bonus percentiles) is excluded from cached summary DTOs.
- PII (candidate resumes, names, emails) is not stored in recruitment cache representations.

