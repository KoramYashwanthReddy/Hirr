# HirrApp Unified Search Platform (HUSP) — Module 40 Prerequisite Audit
## Interviewer, Company Administrator, and Company Owner Search Experience Prerequisite Audit

### 1. Executive Summary

This audit assesses the state of the Hirr Unified Search Platform (HUSP) architecture prior to implementing Module 40: *Interviewer, Company Administrator, and Company Owner Search Experience*. Module 40 extends the unified search platform to interviewers, company administrators, and company owners, establishing explicit role-based visibility, organization and tenant scoping, and workspace topbar integration without compromising sensitive candidate evaluations or cross-tenant privacy boundaries.

---

### 2. Repository & Git State

- **Branch / Worktree**: `d:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend`
- **Backend Baseline**: Java 21, Spring Boot 3.4.1 / Spring Security 6, Maven multi-module architecture.
- **Frontend Baseline**: HTML5, CSS3, Vanilla ES modules (no external frameworks).
- **Previous Modules Verified**: Modules 1 through 39 completed and fully verified with automated test suites.
- **Microservices Under Evaluation**:
  - `services/hyrrapp-search-service`: Centralized search engine, autocomplete, indexing, and Module 37 authorization.
  - `services/hyrrapp-interview-service`: Interview scheduling, assigned participant tracking (`InterviewParticipant`), and evaluator access guards (`InterviewAccessGuard`).
  - `services/hyrrapp-company-service`: Company membership, roles (`CompanyRole`), workspace tenant ownership.
  - `frontend/app/company-admin/`: Company Administrator dashboard, jobs, applications, and topbar.
  - `frontend/app/company-owner/`: Company Owner dashboard, recruitment operations, business billing, and topbar.
  - `frontend/app/interviewer/`: Interviewer dashboard, assigned candidates, evaluations, and topbar.
  - `frontend/app/user/search/`: Unified search interface (`search.html`, `search.js`, `search.css`).

---

### 3. Review of Prior Module Reports

- **Module 1 (Repository Audit)**: Established that PostgreSQL is authoritative and OpenSearch is derived.
- **Module 5 (API Conventions)**: Enforced consistent envelope responses (`ApiResponse<T>`) and HTTP status semantics.
- **Modules 6–11 (Index Design)**: Defined `job`, `candidate`, `company`, and `document` canonical search index families.
- **Modules 18–24 (Search APIs)**: Provided `/api/v1/search`, `/api/v1/search/jobs`, `/api/v1/search/candidates`, and `/api/v1/search/autocomplete`.
- **Modules 32–36 (Frontend & State)**: Delivered unified search layout, keyboard shortcuts (`Ctrl+K`/`⌘K`), state preservation, and WCAG 2.1 AA accessibility.
- **Module 37 (Central Search Authorization)**: Established `DefaultSearchAuthorizationService` as the server-side security perimeter enforcing tenant boundaries and domain-level authorization.
- **Module 38 (Candidate & General User)**: Verified public discovery of jobs and companies with graceful 403 handling for restricted talent domains.
- **Module 39 (Recruiter & Hiring Manager)**: Unified talent search, match score indicators, candidate shortlisting, and topbars for recruiters and hiring managers.

---

### 4. Actual Roles, Authorities & Domain Visibility

Through inspection of `CompanyRole.java`, `InterviewAccessGuard.java`, `SearchPrincipal.java`, and `DefaultSearchAuthorizationService.java`:

| Role Identifier | Candidate Domain | Job Domain | Company Domain | Document Domain | Permitted Actions |
|---|---|---|---|---|---|
| **`ROLE_INTERVIEWER` / `INTERVIEWER`** | ❌ Blocked (HTTP 403 on global talent pool; assigned candidates only in interview workspace) | ✅ Permitted (Public & company jobs) | ✅ Permitted | ❌ Blocked (HTTP 403 on recruitment documents) | View assigned interviews & candidates, conduct evaluations, browse jobs. |
| **`ROLE_COMPANY_ADMIN` / `COMPANY_ADMIN`** | ✅ Permitted (Tenant scoped) | ✅ Permitted (All company jobs) | ✅ Permitted | ✅ Permitted (Strict tenant isolation) | Review candidate profiles, shortlist candidates, manage company requisitions, audit pipelines. |
| **`ROLE_COMPANY_OWNER` / `COMPANY_OWNER`** | ✅ Permitted (Tenant scoped) | ✅ Permitted (All company jobs) | ✅ Permitted | ✅ Permitted (Strict tenant isolation) | Full ownership oversight, candidate review, requisition management, usage & billing. |

---

### 5. Identified Implementation Gaps

1. **Company Administrator Topbar (`frontend/app/company-admin/layout/topbar/topbar.js`)**:
   - `#ca-global-search-input` had a `Ctrl+K` shortcut listener, but lacked an Enter key listener to redirect to `/app/user/search/search.html?q=...`.
2. **Company Owner Topbar (`frontend/app/company-owner/layout/topbar/topbar.js`)**:
   - `#co-global-search-input` redirected to a local candidates page (`/app/company-owner/recruitment/candidates/?q=...`) rather than the unified search platform.
3. **Interviewer Topbar (`frontend/app/interviewer/layout/topbar/topbar.js` & `topbar.api.js`)**:
   - `topbar.api.js` relied on hardcoded mock fallback items.
   - `topbar.js` lacked Enter key navigation to `/app/user/search/search.html?q=...`.
4. **Unified Search Navigation Adaptations (`frontend/app/user/search/search.js`)**:
   - Role-aware requisition management links should resolve to `/app/company-owner/recruitment/jobs/jobs.html?id=...` for Company Owners, `/app/company-admin/jobs/index.html?id=...` for Company Admins, and `/app/recruiter/job-details/job-details.html?id=...` for Recruiters.
   - Role detection should cleanly distinguish between Interviewers (public job/company search only; no shortlisting; candidate domain 403) and Company Admins/Owners (privileged candidate & requisition management).
5. **Backend Verification Suites (`SearchAuthorizationServiceTest.java` & `SearchAuthorizationIntegrationTest.java`)**:
   - Missing explicit tests asserting that `INTERVIEWER` is rejected with HTTP 403 on `POST /api/v1/search` with candidate domain and `GET /api/v1/search/candidates`.
   - Missing explicit integration tests confirming that `COMPANY_ADMIN` and `COMPANY_OWNER` succeed on `POST /api/v1/search` with candidate domain.

---

### 6. Risks, Boundaries, and Mitigation Strategy

- **Security Perimeter Integrity**: The frontend role checks are purely for UI routing and action affordance. The backend `SearchAuthorizationService` and Spring Security `@PreAuthorize` are the authoritative gatekeepers.
- **Interviewer Privacy Protection**: Interviewers must never gain unauthorized access to candidates outside their assignments, unassigned interviews, or confidential offer/billing documents.
- **Module 40 Scope Boundary**: Platform-wide administration and audit logs belong to Module 41. Cross-role matrix verification belongs to Module 42. Module 40 strictly implements the search experience for Interviewer, Company Administrator, and Company Owner.

