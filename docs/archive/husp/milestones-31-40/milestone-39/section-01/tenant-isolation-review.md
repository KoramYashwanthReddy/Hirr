# HirrApp Unified Search Platform (HUSP) — Module 39 Tenant Isolation Review
## Verification of Multi-Tenant Security, Query Scoping, and Cross-Tenant Data Leakage Prevention

### 1. Multi-Tenant Architecture in HUSP

HirrApp supports multi-tenant enterprise recruitment where multiple independent organizations operate within the same platform infrastructure. HUSP enforces strict logical tenant boundaries across all indexed entities.

### 2. Tenant Isolation Enforcement Vectors

#### 2.1 Authoritative Tenant Context from JWT
- The tenant identifier (`tenantId` / `companyId`) is extracted directly from the authenticated JWT security context in Spring Security (`SecurityContextHolder`).
- Client-supplied tenant parameters in HTTP query strings or request bodies are strictly rejected or overridden by the server-side security interceptor.

#### 2.2 Server-Side Query Rewriting (`DefaultSearchQueryPlanner.java`)
- For multi-tenant indexes (`candidate`, `job`, `document`), the search query planner injects mandatory `term` filters into the OpenSearch boolean query:
  ```json
  {
    "bool": {
      "filter": [
        { "term": { "tenantId": "org-corp-123" } }
      ]
    }
  }
  ```
- This ensures that OpenSearch never returns documents outside the requester's tenant boundary, regardless of user query text or wildcards.

#### 2.3 Document Domain Tenant Scoping
- Recruitment documents (`doc-5501`, resumes, evaluation scorecards) contain sensitive private candidate data.
- In `DefaultSearchAuthorizationService`:
  - Recruiter access to the document domain is conditioned on matching the tenant context of the document.
  - Cross-tenant document queries are explicitly forbidden and return HTTP 403.
  - Automated tests in `TenantIsolationValidatorTest` and `SearchAuthorizationIntegrationTest` verify that a recruiter from Tenant A cannot discover or retrieve recruitment documents belonging to Tenant B.

#### 2.4 Candidate Pool Privacy vs Shared Talent Discovery
- HirrApp distinguishes between:
  1. *Public Talent Discovery*: Opted-in candidates visible across the platform for standard recruiter discovery (subject to recruiter authorization).
  2. *Internal Tenant Candidates & Notes*: Confidential internal candidate evaluations, salary expectations, and documents scoped strictly to the hiring organization.
- Module 39 preserves this distinction, ensuring internal notes and documents remain completely isolated within the organization's tenant boundary.

### 3. Review Conclusion

The multi-tenant isolation model is robust, enforced exclusively at the server-side query planning and authorization layers, and fully compliant with enterprise privacy and data isolation standards.

