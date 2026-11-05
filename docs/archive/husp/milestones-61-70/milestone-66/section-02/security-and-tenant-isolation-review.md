# Module 66: Security and Tenant Isolation Review

## 1. Security Architecture & Threat Model

The skill matching engine interacts with sensitive candidate profile data and proprietary job requirements. The security architecture addresses the following risks:

1. **Cross-Tenant Data Leakage**: An authenticated recruiter from Tenant A attempting to evaluate or view candidate data belonging exclusively to Tenant B.
2. **Horizontal Privilege Escalation**: Unauthorized users calling evaluation endpoints for jobs outside their organization.
3. **Information Disclosure via Error Messages**: Leaking stack traces or internal entity identifiers upon failed lookups.

---

## 2. Tenant Isolation Controls

Tenant isolation is strictly enforced in `DefaultRecruitmentSkillMatchingService`:

```java
// Candidate Tenant Boundary Verification
if (candidate.getTenantId() != null && !candidate.getTenantId().equals(principal.getCompanyId())) {
    log.warn("Cross-tenant candidate access attempt: targetTenant={}, principalTenant={}, user={}",
            candidate.getTenantId(), principal.getCompanyId(), principal.getId());
    throw new SearchSecurityException("Access denied: Candidate belongs to another tenant.");
}

// Job Tenant Boundary Verification
if (job.getTenantId() != null && !job.getTenantId().equals(principal.getCompanyId())) {
    log.warn("Cross-tenant job access attempt: targetTenant={}, principalTenant={}, user={}",
            job.getTenantId(), principal.getCompanyId(), principal.getId());
    throw new SearchSecurityException("Access denied: Job requisition belongs to another tenant.");
}
```

---

## 3. Role-Based Access Control (RBAC)

- **Permitted Roles**: `RECRUITER`, `HIRING_MANAGER`, `ADMIN`, `SUPER_ADMIN`.
- **Restricted Roles**: Candidates and anonymous visitors attempting to call `/evaluate` or `/batch` endpoints receive HTTP 403 Forbidden.
- **Auditing**: All cross-tenant access attempts trigger high-severity audit log warnings detailing `targetTenant`, `principalTenant`, and `userId`.

---

## 4. Verification Evidence

In `SkillMatchingEngineTest`:
- `testCrossTenantCandidateAccessRejected()`: Evaluates a candidate with `tenantId = 2000` using a principal with `companyId = 1000`. Confirmed that `SearchSecurityException` is thrown with "Access denied".
- `testCrossTenantJobAccessRejected()`: Evaluates a job with `tenantId = 2000` using principal with `companyId = 1000`. Confirmed that `SearchSecurityException` is thrown.
