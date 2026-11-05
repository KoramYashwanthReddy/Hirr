# HirrApp Unified Search Platform (HUSP) — Module 40 Role-Aware Search UX
## User Experience, Role Navigation, and Workflow Specification for Interviewers, Company Administrators, and Company Owners

### 1. Executive Summary

Module 40 delivers a tailored, role-aware search experience for three core organizational roles in HirrApp:
1. **Interviewers (`ROLE_INTERVIEWER`)**: Subject-matter evaluators focused on assigned interviews and candidate assessments.
2. **Company Administrators (`ROLE_COMPANY_ADMIN`)**: Talent operations leads overseeing requisitions, applications, and team hiring pipelines.
3. **Company Owners (`ROLE_COMPANY_OWNER`)**: Executive stakeholders managing business growth, company settings, team governance, and overall talent acquisition.

Rather than fragmenting search into isolated siloed tools, Module 40 connects each role's dedicated workspace directly to the Hirr Unified Search Platform (HUSP) while adapting detail actions, management links, and domain permissions to each user's authenticated scope.

---

### 2. Workspace Topbar Search Entry Points

Every major enterprise workspace now features a unified global search entry point with standardized keyboard shortcuts, responsive layout, and instant navigation:

| Role / Workspace | Search Input ID | Shortcut | Typeahead Suggestions | Enter Redirect Target |
|---|---|---|---|---|
| **Company Administrator** (`/app/company-admin/`) | `#ca-global-search-input` | `Ctrl+K` / `⌘K` | Unified search input with immediate focus. | `/app/user/search/search.html?q=<query>` |
| **Company Owner** (`/app/company-owner/`) | `#co-global-search-input` | `Ctrl+K` / `⌘K` | Unified search input with immediate focus. | `/app/user/search/search.html?q=<query>` |
| **Interviewer** (`/app/interviewer/`) | `#iv-global-search` | `Ctrl+K` / `⌘K` | Scoped typeahead dropdown blending assigned interviews and public jobs/companies via live APIs. | `/app/user/search/search.html?q=<query>` |

---

### 3. Interviewer Search Experience

1. **Information Visibility**:
   - **Jobs & Requisitions**: Interviewers can search and explore all open company and platform jobs to understand role requirements, leveling, and job context.
   - **Companies**: Interviewers can explore partner organizations, industry affiliations, and company overviews.
   - **Candidate Profiles**: Broad talent database search is **strictly restricted** (HTTP 403 Forbidden). Interviewers do not possess sourcing or hiring manager rights. Their candidate interactions occur strictly within the context of **assigned interviews** via `/app/interviewer/candidate-profile/candidate-profile.html?id=<candidateId>`.
   - **Recruitment Documents**: Internal recruitment documents, billing contracts, and unassigned candidate files are protected and restricted.

2. **Actions & Affordances**:
   - In job search cards, interviewers receive the standard "View Job" link. They do not receive "Manage Requisition" buttons.
   - Interviewers are not presented with candidate shortlisting (`★ Shortlist`) actions.
   - When attempting to navigate to the restricted `CANDIDATE` or `DOCUMENT` domain tabs in unified search, the UI displays a clear "Access Restricted" state explaining:
     *"Talent profiles and internal recruitment documents require recruiter, company admin, or administrator authorization. As an interviewer or general member, you have full access to discover open jobs and explore hiring companies."*

---

### 4. Company Administrator Search Experience

1. **Information Visibility**:
   - **Candidate Talent Pool**: Full search access across authorized candidates with AI match score badges (`🎯 Match: 95%`), skills, experience, and current employers.
   - **Job Requisitions**: Full search access across company requisitions with departmental attribution (`📁 Department`).
   - **Recruitment Documents**: Full search access across organization documents (resumes, interview notes, verification packets) strictly isolated within their company tenant.
   - **Companies**: Exploration of employer organizations.

2. **Actions & Navigation**:
   - Candidate cards feature "View Candidate Profile" linking to `/app/recruiter/candidate-profile/candidate-profile.html?id=<id>` and one-click `★ Shortlist` actions.
   - Job requisition cards feature "Manage Requisition" routing to `/app/company-admin/jobs/index.html?id=<id>` alongside the standard "View Job" preview.

---

### 5. Company Owner Search Experience

1. **Information Visibility**:
   - Company Owners possess executive oversight across company candidates, job requisitions, organizational documents, and company profiles.
   - Cross-tenant data leakage is strictly prohibited by backend tenant-isolation guards.

2. **Actions & Navigation**:
   - Requisition search cards feature "Manage Requisition" routing directly to `/app/company-owner/recruitment/jobs/jobs.html?id=<id>`.
   - Candidate cards link to `/app/recruiter/candidate-profile/candidate-profile.html?id=<id>` with one-click candidate shortlisting enabled.
   - Requisition and candidate metadata are rendered with strict XSS sanitization and high-contrast accessibility.

