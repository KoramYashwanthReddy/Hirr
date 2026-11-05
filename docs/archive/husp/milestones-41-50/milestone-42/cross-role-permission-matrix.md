# HirrApp Unified Search Platform (HUSP) — Module 42 Cross-Role Permission Matrix
## Canonical Permission Matrix Across Enterprise Roles, Domains, and Search Operations

### 1. Executive Summary

This document presents the authoritative cross-role permission matrix for the Hirr Unified Search Platform (HUSP). Every matrix entry is grounded in verified code paths in `DefaultSearchAuthorizationService`, `UnifiedSearchRequestValidator`, `GlobalSearchController`, `SearchAutocompleteEngine`, `SearchSecurityConfiguration`, and verified automated test evidence.

Status Definitions:
- **ALLOWED**: Unconditionally permitted for authenticated principals holding the role.
- **DENIED**: Strictly rejected (HTTP 403 Forbidden or omitted from results) by server-side authorization.
- **CONDITIONAL**: Permitted only when a verified tenant, ownership, or assignment condition is satisfied.
- **UNKNOWN**: Unsupported or unverified by repository evidence (none present).

---

### 2. Comprehensive Cross-Role Permission Matrix

| Role Persona | JOB Domain Search | COMPANY Domain Search | CANDIDATE Domain Search | DOCUMENT Domain Search | Autocomplete (Job / Co) | Autocomplete (Candidate) | Company-Specific Facets | Search History (Own) | Platform Governance Admin |
|---|---|---|---|---|---|---|---|---|---|
| **Anonymous / Public** | **ALLOWED** | **ALLOWED** | **DENIED** (403) | **DENIED** (403) | **ALLOWED** | **DENIED** (403) | **DENIED** (403) | **DENIED** (403) | **DENIED** (403) |
| **Candidate (`ROLE_CANDIDATE` / `USER`)** | **ALLOWED** | **ALLOWED** | **DENIED** (403) | **DENIED** (403) | **ALLOWED** | **DENIED** (403) | **DENIED** (403) | **ALLOWED** | **DENIED** (403) |
| **Interviewer (`ROLE_INTERVIEWER`)** | **ALLOWED** | **ALLOWED** | **DENIED** (403) | **DENIED** (403) | **ALLOWED** | **DENIED** (403) | **DENIED** (403) | **ALLOWED** | **DENIED** (403) |
| **Recruiter (`ROLE_RECRUITER`)** | **ALLOWED** | **ALLOWED** | **ALLOWED** (Tenant/Opt-in) | **CONDITIONAL** (Own `companyId` only) | **ALLOWED** | **ALLOWED** | **CONDITIONAL** (Own `companyId` only) | **ALLOWED** | **DENIED** (403) |
| **Hiring Manager (`ROLE_HIRING_MANAGER`)** | **ALLOWED** | **ALLOWED** | **ALLOWED** (Tenant/Opt-in) | **CONDITIONAL** (Own `companyId` only) | **ALLOWED** | **ALLOWED** | **CONDITIONAL** (Own `companyId` only) | **ALLOWED** | **DENIED** (403) |
| **Company Admin (`ROLE_COMPANY_ADMIN`)** | **ALLOWED** | **ALLOWED** | **ALLOWED** (Tenant Scope) | **CONDITIONAL** (Own `companyId` only) | **ALLOWED** | **ALLOWED** | **CONDITIONAL** (Own `companyId` only) | **ALLOWED** | **DENIED** (403) |
| **Company Owner (`ROLE_COMPANY_OWNER`)** | **ALLOWED** | **ALLOWED** | **ALLOWED** (Tenant Scope) | **CONDITIONAL** (Own `companyId` only) | **ALLOWED** | **ALLOWED** | **CONDITIONAL** (Own `companyId` only) | **ALLOWED** | **DENIED** (403) |
| **Platform Admin (`ROLE_ADMIN` / `SUPERADMIN`)** | **ALLOWED** | **ALLOWED** | **ALLOWED** (Platform Scope) | **ALLOWED** (All Tenants) | **ALLOWED** | **ALLOWED** | **ALLOWED** (All Companies) | **ALLOWED** | **ALLOWED** |

---

### 3. Detailed Operation Evaluation by Domain

#### 3.1 Job Requisitions Domain (`JOB`)
- **Public & Candidate Search**: **ALLOWED**. Open jobs are discoverable by all users and anonymous callers via `POST /api/v1/search` and `GET /api/v1/search/jobs`.
- **Filtering & Facets**: **ALLOWED** on public fields (locations, work modes, employment types, experience levels, salary bounds).
- **Requisition Management Link**:
  - **Company Owner**: **ALLOWED** (`/app/company-owner/recruitment/jobs/jobs.html?id=...`).
  - **Company Admin**: **ALLOWED** (`/app/company-admin/jobs/index.html?id=...`).
  - **Recruiter / Hiring Manager**: **ALLOWED** (`/app/recruiter/job-details/job-details.html?id=...`).
  - **Interviewer / Candidate / Public**: **DENIED** (view preview only).

#### 3.2 Companies Domain (`COMPANY`)
- **Public Discovery**: **ALLOWED** across all roles via `POST /api/v1/search` and `GET /api/v1/search/companies`.
- **Company Facet Aggregation**:
  - Global facets (`GET /api/v1/search/facets`): **ALLOWED** for all users.
  - Company-specific facets (`GET /api/v1/search/facets?companyId=...`):
    - Platform Administrator: **ALLOWED**.
    - Member of that company (`principal.companyId == requestedCompanyId`): **ALLOWED**.
    - Member of different company or Anonymous: **DENIED** (HTTP 403 Forbidden).

#### 3.3 Candidate Talent Pool Domain (`CANDIDATE`)
- **Anonymous / Candidate / Interviewer**: **DENIED** (HTTP 403 Forbidden via `assertDomainAccess` and `@PreAuthorize`).
- **Recruiter / Hiring Manager / Company Admin / Company Owner**: **ALLOWED** within authenticated organization tenant context.
- **Match Score Display**:
  - Privileged recruitment roles: **ALLOWED** (AI match score badges `.srch-score-pill` rendered).
  - Candidates & Interviewers: **DENIED** (omitted from response and UI).
- **Candidate Shortlisting (`★ Shortlist`)**:
  - Privruiter / Hiring Manager / Company Admin / Company Owner: **ALLOWED**.
  - Interviewer / Candidate / Public: **DENIED**.

#### 3.4 Recruitment Documents Domain (`DOCUMENT`)
- **Anonymous / Candidate / Interviewer**: **DENIED** (HTTP 403 Forbidden).
- **Recruiter / Hiring Manager / Company Admin / Company Owner**: **CONDITIONAL**.
  - Requires non-null `companyId` on authenticated principal.
  - Documents returned are strictly constrained to `companyId = principal.companyId`.
  - Mismatched `companyId` filter or client tenant override is rejected with HTTP 403.
- **Platform Administrator**: **ALLOWED** across all tenants.

---

### 4. Supporting Code Evidence

1. `DefaultSearchAuthorizationService.java`:
   - `RECRUITER_ROLES`: Lines 21-30 (`RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN`, `SUPER_ADMIN`, `SUPERADMIN`, `INTERNAL_SERVICE`).
   - `PLATFORM_ADMIN_ROLES`: Lines 32-37 (`ADMIN`, `SUPER_ADMIN`, `SUPERADMIN`, `INTERNAL_SERVICE`).
   - `hasDomainAccess`: Lines 48-60.
   - `assertDomainAccess`: Lines 63-76.
   - `assertFacetAccess`: Lines 165-187.
   - `resolveEffectiveTenantId`: Lines 99-127.
   - `validateTenantFilterBoundaries`: Lines 130-162.
   - `sanitizeSnippet`: Lines 220-234.
2. `UnifiedSearchRequestValidator.java`:
   - `enforceDomainAuthorization`: Line 596.
   - `resolveAndValidateTenantContext`: Lines 599-607.
3. `SearchAutocompleteEngine.java`:
   - `hasCandidateAccess`: Lines 607-609.
4. `SearchSecurityConfiguration.java`:
   - `/api/v1/search/admin/**`: Lines 44-46.
   - `/api/v1/search/candidates`: Lines 42-43.

