# AUTHORIZATION AND TENANT ISOLATION POLICY
## Role-Based Access Control (RBAC), Multi-Tenant Isolation, and Object-Level Authorization

**Project:** HirrApp Enterprise Talent Platform  
**Phase:** Phase E — Observability, Resilience & Runtime Security  
**Module:** 26 of 50  
**Status:** PASS  

---

## 1. Role Taxonomy

HirrApp defines explicit, distinct role hierarchies:
- **Platform Roles:** `USER`, `ADMIN`, `SUPER_ADMIN`, `MODERATOR`
- **Tenant/Company Roles:** `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`

Role mappings are converted to Spring Security granted authorities with `ROLE_` prefix by `UserPrincipal.create(user)`.

---

## 2. Multi-Tenant Context Resolution & Isolation

1. **Context Resolution:** `TenantAuthorizationService` validates whether the authenticated user has an active membership (`CompanyMemberStatus.ACTIVE`) in the requested company.
2. **Context Lifecycle:** `TenantContextFilter` binds the verified `TenantContextDescriptor` to `TenantContextHolder` (ThreadLocal) and clears it in a `finally` block to prevent context leakage across worker threads.
3. **Object-Level Guard:** When accessing tenant resources (jobs, applications, interview rubrics, notes), service methods invoke `TenantDataIsolationGuard.assertBelongsToTenant(resourceCompanyId, resourceType, resourceId)`.
4. **Anti-Enumeration Invariant:** If a user attempts to access a resource owned by another tenant, the system throws `ResourceNotFoundException` instead of `AccessDeniedException`. This ensures attackers cannot determine whether an ID exists in a competing company workspace.
5. **Global Admin Governance:** Platform administrators (`SUPER_ADMIN`) have explicit bypass permissions for cross-tenant inspection and support audits.
