# HirrApp Unified Search Platform (HUSP) — Module 39 Role-Aware Search
## Role-Aware Architecture, Authorization Models, and Dual-Role Parity for Recruiters and Hiring Managers

### 1. Architectural Principles

HUSP implements defense-in-depth for search authorization:
1. **Server-Side Authorization as Security Boundary**: The browser client is treated as untrusted. Displaying or hiding buttons in the UI is purely an ergonomic affordance; actual data access and index querying are strictly controlled by `SearchAuthorizationService` in the backend service.
2. **Dual-Role Parity for Recruitment Operations**: In HirrApp, both Recruiters (`ROLE_RECRUITER`) and Hiring Managers (`ROLE_HIRING_MANAGER`) require access to candidate pools, match scores, and recruitment documents, subject to organizational tenancy controls.
3. **Adaptive Frontend Presentation**: Rather than maintaining duplicate search pages, the frontend dynamically inspects the authenticated user's session (`storage.getUser()`) to render recruiter-specific links, actions, and metadata when authorized.

---

### 2. Role Model and Scope Matrix

| Role | Candidate Domain | Job Domain | Company Domain | Document Domain | Recruiter Actions |
|---|---|---|---|---|---|
| **CANDIDATE** / **GENERAL_USER** | ❌ 403 Forbidden | ✅ Public active jobs | ✅ Public company profiles | ❌ 403 Forbidden | View Public Profile, Apply, Follow |
| **RECRUITER** (`ROLE_RECRUITER`) | ✅ Permitted (Tenant / Pool) | ✅ Permitted (All company jobs) | ✅ Permitted | ✅ Permitted (Tenant scoped) | Recruiter Profile, Shortlist, Manage Requisition |
| **HIRING_MANAGER** (`ROLE_HIRING_MANAGER`) | ✅ Permitted (Tenant / Pool) | ✅ Permitted (All company jobs) | ✅ Permitted | ✅ Permitted (Tenant scoped) | Recruiter Profile, Shortlist, Manage Requisition |
| **COMPANY_ADMIN** (`ROLE_COMPANY_ADMIN`) | ✅ Permitted | ✅ Permitted | ✅ Permitted | ✅ Permitted | Full administrative review |
| **ADMIN** (`ROLE_ADMIN`) | ✅ Permitted (Cross-tenant) | ✅ Permitted | ✅ Permitted | ✅ Permitted | System-wide search audit |

---

### 3. Backend Authorization Implementation

#### 3.1 `DefaultSearchAuthorizationService.java`
- Canonical role sets:
  ```java
  private static final Set<String> RECRUITER_ROLES = Set.of(
      "ROLE_RECRUITER",
      "ROLE_HIRING_MANAGER",
      "ROLE_COMPANY_ADMIN",
      "ROLE_COMPANY_OWNER",
      "ROLE_ADMIN"
  );
  ```
- Evaluated on every search request via `authorizeDomainAccess(SearchContext context, SearchDomain domain)`.
- If a non-recruiter requests the `CANDIDATE` or `DOCUMENT` domain directly, a `SearchAuthorizationException` (HTTP 403) is thrown immediately.
- If a multi-domain (`ALL`) search is executed by a general user, `SearchQueryPlanner` silently removes restricted domains from the execution plan, preventing unauthorized index scanning while delivering public results without errors.

#### 3.2 `SearchAutocompleteEngine.java`
- Autocomplete candidate suggestions are guarded by `CANDIDATE_AUTHORIZED_ROLES` which includes `ROLE_HIRING_MANAGER`. Non-privileged users never receive candidate typeahead suggestions.

---

### 4. Frontend Role Detection & UI Adaptation

`frontend/app/user/search/search.js` implements `isRecruiterOrHiringManager()`:
```javascript
function isRecruiterOrHiringManager() {
    try {
        const u = storage.getUser();
        if (!u) return false;
        const roles = [];
        if (typeof u.role === 'string') roles.push(u.role);
        if (Array.isArray(u.roles)) roles.push(...u.roles);
        if (Array.isArray(u.authorities)) {
            u.authorities.forEach(a => {
                if (typeof a === 'string') roles.push(a);
                else if (a && a.authority) roles.push(a.authority);
            });
        }
        if (typeof u.userRole === 'string') roles.push(u.userRole);

        const upperRoles = roles.map(r => String(r).toUpperCase().trim());
        const privileged = [
            'RECRUITER', 'ROLE_RECRUITER',
            'HIRING_MANAGER', 'ROLE_HIRING_MANAGER',
            'ADMIN', 'ROLE_ADMIN',
            'COMPANY_ADMIN', 'ROLE_COMPANY_ADMIN',
            'COMPANY_OWNER', 'ROLE_COMPANY_OWNER'
        ];
        return upperRoles.some(r => privileged.includes(r));
    } catch {
        return false;
    }
}
```

This helper handles:
1. Standard string roles (e.g. `role: "RECRUITER"`).
2. Role array formats (e.g. `roles: ["HIRING_MANAGER"]`).
3. Spring Security user authority structures (e.g. `authorities: [{ authority: "ROLE_HIRING_MANAGER" }]`).
4. Fallback attributes (`userRole`).

