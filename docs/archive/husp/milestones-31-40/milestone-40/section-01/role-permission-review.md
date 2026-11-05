# HirrApp Unified Search Platform (HUSP) — Module 40 Role-Permission Review
## Role-Permission Matrix, Access Control Lists, and Security Governance

### 1. Executive Summary

This review details the permission model governing search operations across Interviewer, Company Administrator, and Company Owner roles in HirrApp. All access rights are enforced on the server by `DefaultSearchAuthorizationService` and Spring Security annotations.

---

### 2. Comprehensive Role-Permission Matrix

| Permission / Capability | Candidate (`CANDIDATE`) | Interviewer (`INTERVIEWER`) | Recruiter / Hiring Mgr (`RECRUITER`) | Company Admin (`COMPANY_ADMIN`) | Company Owner (`COMPANY_OWNER`) | Platform Admin (`ADMIN`) |
|---|---|---|---|---|---|---|
| **Public Job Discovery** | ✅ Yes | ✅ Yes | ✅ Yes | ✅ Yes | ✅ Yes | ✅ Yes |
| **Public Company Discovery** | ✅ Yes | ✅ Yes | ✅ Yes | ✅ Yes | ✅ Yes | ✅ Yes |
| **Talent Pool Search** | ❌ 403 Forbidden | ❌ 403 Forbidden | ✅ Yes (Tenant/Opted-in) | ✅ Yes (Company Scope) | ✅ Yes (Company Scope) | ✅ Yes (All Tenants) |
| **AI Match Score Display** | ❌ No | ❌ No | ✅ Yes | ✅ Yes | ✅ Yes | ✅ Yes |
| **Candidate Shortlisting** | ❌ No | ❌ No | ✅ Yes | ✅ Yes | ✅ Yes | ✅ Yes |
| **Requisition Management Link** | ❌ No | ❌ No | ✅ `/recruiter/job-details/` | ✅ `/company-admin/jobs/` | ✅ `/company-owner/.../jobs/` | ✅ Full Access |
| **Recruitment Document Search** | ❌ 403 Forbidden | ❌ 403 Forbidden | ✅ Yes (Tenant Scoped) | ✅ Yes (Tenant Scoped) | ✅ Yes (Tenant Scoped) | ✅ Yes (All Tenants) |
| **Assigned Interview Search** | ❌ Own only | ✅ Assigned only | ✅ Company scope | ✅ Company scope | ✅ Company scope | ✅ All Tenants |
| **Cross-Tenant Document Access** | ❌ Blocked | ❌ Blocked | ❌ Blocked | ❌ Blocked | ❌ Blocked | ✅ Audit Only |

---

### 3. Server-Side Enforcement Mechanisms

#### 3.1 `DefaultSearchAuthorizationService.java`
- Defines `RECRUITER_ROLES`:
  ```java
  private static final Set<String> RECRUITER_ROLES = Set.of(
      "ROLE_RECRUITER",
      "ROLE_HIRING_MANAGER",
      "ROLE_COMPANY_ADMIN",
      "ROLE_COMPANY_OWNER",
      "ROLE_ADMIN",
      "ROLE_SUPER_ADMIN",
      "ROLE_SUPERADMIN",
      "ROLE_INTERNAL_SERVICE"
  );
  ```
- Evaluated on every search request via `assertDomainAccess(domain, principal)`.
- Rejects `ROLE_INTERVIEWER` with HTTP 403 `AccessDeniedException` when requesting `SearchEntityType.CANDIDATE` or `SearchEntityType.DOCUMENT`.
- Permitted domains for `ROLE_INTERVIEWER` are strictly `JOB` and `COMPANY`.

#### 3.2 Snippet and PII Sanitization
- `sanitizeSnippet(snippet, domain, principal)`:
  - If caller is a platform administrator or verified recruiter/company administrator, snippets preserve full context.
  - If caller is an unprivileged user or interviewer, email addresses and telephone numbers are automatically redacted using regex masking (`[REDACTED_EMAIL]`, `[REDACTED_PHONE]`).

#### 3.3 Facet Intelligence Shielding
- `assertFacetAccess(requestedCompanyId, principal)`:
  - Prevents Company Administrators or Company Owners from discovering competitor organizational structures, salary aggregates, or hiring volumes by inspecting company-specific facets.

