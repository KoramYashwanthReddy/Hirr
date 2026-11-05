# HirrApp Module 27 — Security, Tenant Isolation & Audit Architecture

## 1. Multi-Tenant Authorization & Isolation

Security in Module 27 strictly enforces multi-tenant boundaries across administrative, user, and internal inter-service communication contexts.

```mermaid
flowchart TD
    REQ["Incoming API Request"]
    AUTH["Spring Security JWT Filter"]
    CONTEXT["SecurityContextHolder (Claims: userId, companyId, roles)"]
    
    IS_SUPER{"Role == SUPER_ADMIN?"}
    IS_INTERNAL{"Internal Service Token Valid?"}
    TENANT_MATCH{"companyId Param == JWT companyId?"}
    
    ALLOW["200 OK (Execute Operation)"]
    DENY["403 Forbidden (Cross-Tenant Access Denied)"]

    REQ --> AUTH
    AUTH --> CONTEXT
    CONTEXT --> IS_SUPER
    IS_SUPER -- Yes --> ALLOW
    IS_SUPER -- No --> IS_INTERNAL
    IS_INTERNAL -- Yes --> ALLOW
    IS_INTERNAL -- No --> TENANT_MATCH
    TENANT_MATCH -- Yes --> ALLOW
    TENANT_MATCH -- No --> DENY
```

### Authorization Matrix:
| Endpoint | Required Role / Authority | Tenant Scoping Rules |
| :--- | :--- | :--- |
| `GET /api/v1/entitlements/evaluate` | `COMPANY_ADMIN`, `RECRUITER`, `SUPER_ADMIN` | Enforces `jwt.companyId == param.companyId`. Foreign company requests fail with 403. |
| `GET /internal/v1/entitlements/evaluate/{companyId}` | Internal Service Principal / Gateway | Mutual TLS / Header token verification; trusted internal mesh call. |
| `POST /api/v1/superadmin/subscription/catalog/**` | `ROLE_SUPER_ADMIN` | Global platform scope; restricted to authenticated Super Admins. |
| `PUT /api/v1/superadmin/subscription/plan-builder/**` | `ROLE_SUPER_ADMIN` | Global platform scope; restricted to authenticated Super Admins. |

---

## 2. Cross-Tenant Protection Verification

In `RecruitmentEntitlementController.java`:
```java
private void enforceTenantAccess(Long requestedCompanyId) {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null || !auth.isAuthenticated()) {
        throw new AccessDeniedException("Authentication required to evaluate entitlements");
    }

    boolean isSuperAdmin = auth.getAuthorities().stream()
            .anyMatch(a -> "ROLE_SUPER_ADMIN".equals(a.getAuthority()) || "SUPER_ADMIN".equals(a.getAuthority()));
    if (isSuperAdmin) {
        return; // Super Admin has unrestricted operational access
    }

    if (auth.getPrincipal() instanceof AuthenticatedUser user) {
        if (user.getCompanyId() != null && user.getCompanyId().equals(requestedCompanyId)) {
            return; // Authorized tenant member
        }
    }

    throw new AccessDeniedException("Access denied: You are not authorized to evaluate entitlements for company " + requestedCompanyId);
}
```

---

## 3. Comprehensive Audit Trail

Every modification to feature catalog entries, draft plan capabilities, and plan publication transitions generates an audit log record:
* **Catalog Mutations:** Emits `FEATURE_CATALOG_CREATED`, `FEATURE_CATALOG_UPDATED`, or `FEATURE_STATUS_CHANGED`.
* **Plan Draft Modifications:** Emits `PLAN_CONFIGURATION_UPDATED` with `before_json` and `after_json` diff snapshots.
* **Publication Events:** Emits `PLAN_VERSION_PUBLISHED` capturing user ID, source IP address, timestamp, prior active version, and complete feature capability matrix.

