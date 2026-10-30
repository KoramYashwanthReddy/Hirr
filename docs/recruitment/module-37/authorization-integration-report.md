# Module 37: Authorization Integration Report

## 1. Role-Based Access Control (RBAC) Architecture

The HirrApp recruitment platform enforces defense-in-depth authorization using a two-tier model:
1. **Global Account Role:** Configured on `users` entity (`ROLE_USER`, `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`).
2. **Tenant Membership Role:** Configured on `company_members` entity (`COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`).

Authorization checks are evaluated via Spring Security's `@PreAuthorize` annotations, method security interceptors, and explicit service-level validation gates.

---

## 2. Granular Permissions by Persona

| Persona | Permitted Capabilities | Prohibited Capabilities | Enforcement Mechanism |
|---------|------------------------|-------------------------|-----------------------|
| **Candidate** (`ROLE_USER`) | Discover jobs, check eligibility, apply for jobs, view own application status, submit verification evidence, view own offers, accept/decline offers, send communications to assigned team | View internal screening criteria, review other candidates, view reviewer feedback scorecards, create or approve offers, access recruiter analytics | `@PreAuthorize("hasRole('USER')")`, ownership check (`application.userId == principal.userId`) |
| **Recruiter** (`RECRUITER`) | Screen applications, assign candidate reviewers, schedule interviews, draft job offers, deliver offers to candidates, initiate pre-hire checks, view recruitment analytics | Override executive hiring decisions without Owner approval, access financial compensation without privilege, access other companies | `@PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER')")` |
| **Interviewer** (`INTERVIEWER`)| View assigned interviews, download resume, draft and submit structured evaluation scorecards | Edit job postings, view candidate salary expectations, view unapproved offers, confirm hiring | `@PreAuthorize("hasAnyRole('INTERVIEWER', ...)")`, assignment check (`evaluation.interviewerId == principal.userId`) |
| **Hiring Manager** (`HIRING_MANAGER`)| Define interview plans, participate in hiring decision reviews, recommend hire/no-hire, view operational metrics | Modify platform-level settings, access unauthorized tenant workspaces | `@PreAuthorize("hasAnyRole('HIRING_MANAGER', ...)")` |
| **Company Owner** / **Company Admin** | Approve hiring decisions, approve executive salary exceptions, override hiring recommendations, waive background checks, confirm hiring | Access non-owned company data | `@PreAuthorize("hasAnyRole('COMPANY_OWNER', 'COMPANY_ADMIN')")` |

---

## 3. Sensitive Data Masking & Governance

- **Salary & Compensation Masking:** Interviewers and standard screening reviewers cannot view candidate compensation expectations or proposed equity packages. Only `RECRUITER`, `COMPANY_ADMIN`, and `COMPANY_OWNER` have visibility.
- **Candidate PII Protection:** Candidate contact details (phone, email) are protected and only accessible to authorized hiring team members with legitimate operational requirements.
- **Decision Rationale Immutability:** Executive override records maintain an audit trail recording both the original committee decision and the overriding rationale.

