# Module 06: RBAC, Tenant Isolation & Multi-Layer Authorization Architecture

## 1. Executive Summary

This document specifies the Role-Based Access Control (RBAC), multi-tenant isolation, and Insecure Direct Object Reference (IDOR / BOLA) defense mechanisms verified across the **HirrApp recruitment platform**.

Multi-tenancy in HirrApp is governed at the company boundary: each company represents an isolated tenant with its own job postings, applications, candidate pipelines, interview workflows, and billing subscriptions. A user may hold distinct roles across different companies (e.g., `RECRUITER` in Company A, but an ordinary candidate `USER` in Company B).

Security enforcement is applied across multiple architectural tiers—Gateway, Security Filter Chain, Controller, Service Layer, and Persistence Queries—ensuring that compromising or bypassing a single layer does not yield cross-tenant or unauthorized data access.

---

## 2. Role Taxonomy & Permission Hierarchy

HirrApp defines two distinct but complementary role enumerations: **Platform System Roles** ([`Role.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/auth/entity/Role.java)) and **Company-Scoped Membership Roles** ([`CompanyRole.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/entity/CompanyRole.java)).

### 2.1 System Roles (`com.hyrrapp.modules.auth.entity.Role`)

| Role Name | Authority String | Scope | Description & Permissions |
| :--- | :--- | :--- | :--- |
| **`SUPER_ADMIN`** | `ROLE_SUPER_ADMIN` | Global Platform | Global administrative access, tenant oversight, system audit logs, maintenance mode bypass. |
| **`ADMIN`** | `ROLE_ADMIN` | Global Platform | Platform operations, user administration, reference data, verification review. |
| **`MODERATOR`** | `ROLE_MODERATOR` | Global Platform | Content and verification moderation, moderation queue review. |
| **`COMPANY_OWNER`** | `ROLE_COMPANY_OWNER` | Company Tenant | Primary company owner; subscription purchase, member invitation, all recruiter/hiring rights. |
| **`COMPANY_ADMIN`** | `ROLE_COMPANY_ADMIN` | Company Tenant | Company settings, team management, member roles, job posting management. |
| **`RECRUITER`** | `ROLE_RECRUITER` | Company Tenant | Job creation, candidate pipeline management, application review, interview scheduling. |
| **`HIRING_MANAGER`** | `ROLE_HIRING_MANAGER` | Company Tenant | Job requirement definition, candidate feedback, offer decision reviews. |
| **`INTERVIEWER`** | `ROLE_INTERVIEWER` | Company Tenant | Conducting assigned interviews, submitting candidate evaluation feedback. |
| **`USER`** | `ROLE_USER` | Public / Candidate | Job browsing, candidate profile creation, job application submission. |

### 2.2 Company-Scoped Roles (`com.hyrrapp.modules.company.entity.CompanyRole`)

```
                  ┌──────────────────────┐
                  │    COMPANY_OWNER     │ (Billing, Deletion, Full Control)
                  └──────────┬───────────┘
                             │ inherits
                  ┌──────────▼───────────┐
                  │    COMPANY_ADMIN     │ (Member Management, Settings)
                  └──────────┬───────────┘
                             │ inherits
                  ┌──────────▼───────────┐
                  │      RECRUITER       │ (Post Jobs, View All Applicants)
                  └──────────┬───────────┘
                             │
            ┌────────────────┴────────────────┐
            ▼                                 ▼
┌──────────────────────┐          ┌──────────────────────┐
│    HIRING_MANAGER    │          │     INTERVIEWER      │
│ (Assigned Dept Jobs) │          │ (Assigned Interviews)│
└──────────────────────┘          └──────────────────────┘
```

---

## 3. Authoritative Tenant Resolution & Context Lifecycle

A client cannot establish tenant context simply by submitting `X-Company-ID: 123` in an HTTP header. Tenant membership must be cryptographically or relationally proven against the database.

### 3.1 Tenant Resolution Pipeline ([`TenantAuthorizationServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/tenant/TenantAuthorizationServiceImpl.java))

When an HTTP request enters a tenant-scoped endpoint (e.g., `/api/recruiter/**`, `/api/company/**`):

1. **Extract Actor Principal**: The authenticated `UserPrincipal` is retrieved from `SecurityContextHolder`.
2. **Super Admin Check**: If the user has `ROLE_SUPER_ADMIN`, a privileged `TenantContextDescriptor` is constructed with `globalAdmin = true`.
3. **Database Membership Verification**: For all non-admin users, `CompanyMemberRepository` is queried:
   ```java
   companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId())
   ```
4. **Active Status Verification**: The membership must have status `CompanyMemberStatus.ACTIVE`. Members with `SUSPENDED` or `INVITED` status are rejected with `UnauthorizedException("You do not have active membership in company ID ...")`.
5. **Context Binding**: On successful verification, a `TenantContextDescriptor` is placed into [`TenantContextHolder.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/tenant/TenantContextHolder.java) and synchronized with `InternalTenantContext`.
6. **Security Audit**: Every tenant context resolution is recorded via [`TenantSecurityAuditLogger.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/tenant/TenantSecurityAuditLogger.java) with event type `TENANT_CONTEXT_RESOLVED` or `TENANT_ACCESS_DENIED`.

---

## 4. Multi-Layer Authorization Defense

| Layer | Responsibility | Mechanism | Failure Action |
| :--- | :--- | :--- | :--- |
| **1. API Gateway** | Perimeter entry controls, rate limiting, internal route isolation | Intercepts `/internal/**` directly from public clients | HTTP 403 Forbidden |
| **2. Security Filter Chain** | URL-based role restrictions | `SecurityConfig.java`: `.requestMatchers("/api/recruiter/**").hasAnyRole(...)` | HTTP 401 / 403 JSON |
| **3. TenantContextFilter** | Validates tenant membership for tenant-scoped endpoints | `TenantContextFilter.java` validates membership before controller invocation | HTTP 403 Forbidden |
| **4. Method Security** | Granular declarative business constraints | `@PreAuthorize("hasRole('COMPANY_ADMIN')")` | HTTP 403 Forbidden |
| **5. Service Guard** | IDOR and BOLA protection; resource ownership assertions | `TenantDataIsolationGuard.assertBelongsToTenant(resourceTenantId, ...)` | HTTP 404 Not Found (concealment) |
| **6. Data Access Layer** | Tenant-scoped database queries | Repository queries explicitly bind `WHERE r.company.id = :tenantId` | Empty Result Set |

---

## 5. Defense Against IDOR / BOLA Vulnerabilities

### 5.1 Concealment over Enumeration
When an authenticated user attempts to access a resource (e.g. `JobPosting`, `Application`, `Interview`, `VerificationCase`) owned by a different company:
- **Flawed Pattern**: Returning `403 Forbidden` confirms to an attacker that the resource exists and belongs to someone else (resource enumeration).
- **HirrApp Pattern**: [`TenantDataIsolationGuard.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/tenant/TenantDataIsolationGuard.java) throws **`ResourceNotFoundException`** (HTTP 404). This conceals the existence of private tenant resources from unauthorized callers.

### 5.2 Resource Ownership Matrix Verified

```java
public void assertBelongsToTenant(Long resourceTenantId, String resourceType, Long resourceId) {
    if (TenantContextHolder.isGlobalAdmin()) {
        auditLogger.logCrossTenantAdminAccess(resourceTenantId, resourceType, resourceId);
        return; // Super Admin access permitted with audit
    }
    Long currentTenantId = TenantContextHolder.getTenantId();
    if (currentTenantId == null || !currentTenantId.equals(resourceTenantId)) {
        auditLogger.logTenantDataAccessDenied(currentTenantId, resourceTenantId, resourceType, resourceId);
        // Throw 404 Not Found to prevent resource enumeration
        throw new ResourceNotFoundException(resourceType, "id", resourceId);
    }
}
```

---

## 6. Super Admin Auditing & Bound Access

Super Admin access is never treated as an unmonitored blanket bypass:
1. **Explicit Identification**: Identified via `TenantContextDescriptor.isGlobalAdmin()`.
2. **Mandatory Audit Trail**: Every cross-tenant access triggers `TenantSecurityAuditLogger.logCrossTenantAdminAccess` recording:
   - Super Admin email / subject ID
   - Target tenant ID
   - Target resource type and ID
   - Timestamp and correlation ID
3. **Restricted to Administrative Scopes**: Ordinary service credentials and recruiter tokens cannot inherit `globalAdmin = true`.

---

## 7. Distributed Cache Tenant Isolation

When caching tenant-scoped data in Redis:
- All cache keys generated by [`RedisKeyService.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/redis/RedisKeyService.java) embed the tenant identifier:
  $$\text{Key} = \text{"hirr:company:"} + \text{companyId} + \text{":job:"} + \text{jobId}$$
- Company A (`hirr:company:101:job:50`) and Company B (`hirr:company:202:job:50`) map to entirely distinct Redis entries, preventing cache pollution or cross-tenant data leaks.

