# MODULE 05: AUTHENTICATION AND AUTHORIZATION CONVENTIONS

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 05 — Search API Standards and Implementation Conventions  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Authentication Layer Integration

HUSP strictly reuses HirrApp's canonical JWT and internal security infrastructure:
1. **User JWT Token Validation**:
   - Processed by `SearchJwtAuthenticationFilter` before reaching controllers.
   - Extracts Claims: `sub` (User ID), `email`, `role`, `companyId`.
   - Populates Spring Security context with `SearchPrincipal`.
2. **Internal Service Authentication**:
   - Processed by `InternalSearchAuthFilter`.
   - Requires HTTP Header `X-Internal-Service-Key` matching `hyrrapp.services.internal-service-key`.
   - Granted authority: `ROLE_INTERNAL_SERVICE`.

---

## 2. Role-Based Search Domain Access Matrix

| Role | Job Search | Company Search | Candidate Search | Recent History | Reindex Trigger |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Anonymous / Public** | Allowed (Active jobs only) | Allowed (Verified only) | **Blocked (HTTP 401)** | Ignored / Empty | **Blocked (HTTP 401)** |
| **ROLE_CANDIDATE / USER** | Allowed | Allowed | **Blocked (HTTP 403)** | Allowed (Own history) | **Blocked (HTTP 403)** |
| **ROLE_RECRUITER** | Allowed | Allowed | Allowed (Public & Company) | Allowed | **Blocked (HTTP 403)** |
| **ROLE_COMPANY_ADMIN** | Allowed | Allowed | Allowed (Public & Company) | Allowed | **Blocked (HTTP 403)** |
| **ROLE_SUPER_ADMIN** | Allowed | Allowed | Allowed (All visibility) | Allowed | Allowed |
| **ROLE_INTERNAL_SERVICE**| Allowed | Allowed | Allowed | Allowed | Allowed (`/internal/*`) |

---

## 3. Server-Side Tenant Context Enforcement

```
[Incoming Request: GET /api/v1/search/candidates?companyId=99]
                             │
                             ▼
                 [SearchJwtAuthenticationFilter]
                             │
                             ▼
              [SearchPrincipal: companyId = 42]
                             │
                             ▼
                 [CandidateSearchEngine]
   (Enforces WHERE company_id = 42 OR visibility = 'PUBLIC')
       (REJECTS client attempt to spoof companyId = 99)
```

- **Inviolable Rule**: Under no circumstances may a recruiter or company administrator access internal candidate notes, salary expectations, or applications belonging to another company tenant.
- **Backend Derivation**: The active tenant is extracted from `principal.getCompanyId()`, never trusted from query string inputs.

