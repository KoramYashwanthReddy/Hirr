# Module 16 — Security and Tenant Isolation Report

## 1. Security Architecture & Threat Modeling

Module 16 safeguards recruitment operations by implementing defense-in-depth across authentication, company multi-tenancy, candidate data isolation, and API tampering prevention.

---

## 2. Threat Mitigation Matrix

| Threat ID | Threat Description | Attack Vector | Module 16 Mitigation | Verification |
|:---|:---|:---|:---|:---|
| **THR-16-01** | Information Leakage of Internal Job Postings | Candidate requests draft, pending-approval, or future-scheduled jobs by guessing `jobId`. | Enforced `JobPostingRepository.findPublicJobById(id)` which strictly excludes unapproved, inactive, draft, expired, or future-scheduled jobs. Returns HTTP 404. | Tested in `JobEligibilityAndApplicationIntegrationTest` |
| **THR-16-02** | TOCTOU Submission Bypass | Candidate loads eligible form, recruiter closes job or deadline passes, candidate submits application anyway. | Authoritative server-side revalidation in `JobApplicationServiceImpl.applyForJob` executing `JobEligibilityEngine.evaluateEligibility` before persistence. | Tested in integration tests |
| **THR-16-03** | Cross-Company Tenant Infiltration | Recruiter from Company A attempts to view, edit, or close job postings owned by Company B. | Tenant isolation enforcement checking `authenticatedUser.getCompanyId() == job.getCompanyId()`. Rejects with HTTP 403 / AccessDeniedException. | ATS and Job Security Suites |
| **THR-16-04** | Cooldown Bypass (REC-001) | Rejected candidate attempts rapid repeated applications within 90 days. | `JobEligibilityEngineImpl` checks previous application status and `rejectedAt` timestamp. Throws `ApplicationDuplicateException` (HTTP 409). | Tested in `testRejectedWithin90DaysCooldownBlocked` |
| **THR-16-05** | Dynamic Form Answer Tampering | Candidate submits arbitrary JSON payload bypassing required screening answers. | Submission engine delegates validation to `dynamicJobFormService.validateSubmission`, enforcing question types, mandatory answers, and version matching. | Tested in `testDynamicFormIntegration` |

---

## 3. Role-Based Authorization Enforcement

| Operation | Candidate (`ROLE_USER`) | Recruiter / Hiring Mgr | Company Admin / Owner | Anonymous |
|:---|:---:|:---:|:---:|:---:|
| Search Public Jobs | Allowed | Allowed | Allowed | Allowed |
| View Public Job Details | Allowed (Public only) | Allowed (Public only) | Allowed (Public only) | Allowed (Public only) |
| Pre-flight Eligibility Check | Allowed | Allowed | Allowed | Allowed (with email param) |
| Submit Job Application | Allowed | Denied | Denied | Denied (Auth required) |
| View Company Job Postings | Denied | Allowed (Own Company) | Allowed (Own Company) | Denied |
| Modify Job Lifecycle / Status | Denied | Allowed (Own Company) | Allowed (Own Company) | Denied |

