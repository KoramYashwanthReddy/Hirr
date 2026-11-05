# MODULE 56 — ENTERPRISE ROLE-BASED ACCESS CONTROL & AUTHORIZATION MATRIX

**HirrApp Authorization Policy, Role Taxonomy & Tenant Boundary Specifications**  
**Document Reference:** `docs/security/module-56-authorization-matrix.md`  
**Execution Timestamp:** 2026-10-25T21:09:00+05:30  
**Status:** COMPLETE & VERIFIED  

---

## 1. Canonical Role Hierarchy & Taxonomy

HirrApp enforces a multi-tier role taxonomy supporting platform administrators, tenant corporate teams, and public candidates:

```
                  ┌─────────────────┐
                  │   SUPER_ADMIN   │ (Platform Governance, Full Bypass, Audit Access)
                  └────────┬────────┘
                           │
                  ┌────────▼────────┐
                  │      ADMIN      │ (Operations, Company Verifications, User Support)
                  └────────┬────────┘
                           │
       ┌───────────────────┴───────────────────┐
       │                                       │
┌──────▼────────┐                       ┌──────▼────────┐
│ COMPANY_OWNER │                       │     USER      │ (Candidate, Public Profiles)
└──────┬────────┘                       └───────────────┘
       │
┌──────▼────────┐
│ COMPANY_ADMIN │
└──────┬────────┘
       │
┌──────▼────────┐
│   RECRUITER   │
└──────┬────────┘
       │
┌──────▼────────┐
│ HIRING_MANAGER│
└──────┬────────┘
       │
┌──────▼────────┐
│  INTERVIEWER  │
└───────────────┘
```

---

## 2. Resource-to-Role Authorization Matrix

| Resource Category | Endpoint Scope | Anonymous | Candidate (`USER`) | Recruiter / Hiring Mgr | Company Admin / Owner | Platform Admin | Super Admin |
| :--- | :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **Public Catalog** | `/api/v1/jobs`, `/api/jobs/search` | **ALLOW** (Read) | **ALLOW** (Read) | **ALLOW** (Read) | **ALLOW** (Read) | **ALLOW** (Read) | **ALLOW** (Read) |
| **Auth & Sign-Up** | `/api/auth/register`, `/api/auth/login` | **ALLOW** | **ALLOW** | **ALLOW** | **ALLOW** | **ALLOW** | **ALLOW** |
| **Candidate Profile** | `/api/v1/profile/me`, `/api/candidate/resumes` | **DENY** (401) | **ALLOW** (Own) | **DENY** (403) | **DENY** (403) | **ALLOW** (Read) | **ALLOW** (Full) |
| **Job Application** | `/api/v1/applications` | **DENY** (401) | **ALLOW** (Submit) | **DENY** (Submit) | **DENY** (Submit) | **ALLOW** (Read) | **ALLOW** (Full) |
| **Job Management** | `/api/recruiter/jobs`, `/api/company/jobs` | **DENY** (401) | **DENY** (403) | **ALLOW** (Tenant) | **ALLOW** (Tenant) | **ALLOW** (Tenant) | **ALLOW** (Global) |
| **Applicant Pipeline** | `/api/recruiter/applications/**` | **DENY** (401) | **DENY** (403) | **ALLOW** (Tenant) | **ALLOW** (Tenant) | **ALLOW** (Tenant) | **ALLOW** (Global) |
| **Interview Management** | `/api/interviewer/**`, `/api/calendar/**` | **DENY** (401) | **DENY** (403) | **ALLOW** (Tenant) | **ALLOW** (Tenant) | **ALLOW** (Tenant) | **ALLOW** (Global) |
| **Company Verification** | `/api/company-verification/**` | **DENY** (401) | **DENY** (403) | **DENY** (403) | **ALLOW** (Upload) | **ALLOW** (Review) | **ALLOW** (Full) |
| **Subscription & Billing** | `/api/billing/**`, `/api/v1/plans/**` | **DENY** (401) | **ALLOW** (Personal) | **DENY** (403) | **ALLOW** (Tenant) | **ALLOW** (Inspect)| **ALLOW** (Full) |
| **Audit Compliance Logs** | `/api/admin/audit/**`, `/api/super-admin/**`| **DENY** (401) | **DENY** (403) | **DENY** (403) | **DENY** (403) | **ALLOW** (Admin) | **ALLOW** (Super) |
| **Internal Communication** | `/internal/**` | **DENY** (403) | **DENY** (403) | **DENY** (403) | **DENY** (403) | **DENY** (403) | **DENY** (403)* |

*\*Note: `/internal/**` routes require the specialized internal machine role `ROLE_INTERNAL_SERVICE` combined with valid HMAC-SHA256 request headers. Direct human or browser ingress is blocked at the gateway.*

---

## 3. Tenant Boundary & Object-Level Access Control (Anti-IDOR)

HirrApp strictly enforces server-side tenant scoping to prevent Insecure Direct Object References (IDOR):

1. **Authentication Context Over Client Headers**:
   - The application **never** trusts client-supplied headers such as `X-Tenant-ID` or request query parameters `?companyId=...` for authorization.
   - The active tenant is extracted from the caller's verified `UserPrincipal.getCompanyMembers()` association in [`TenantContextFilter`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/tenant/TenantContextFilter.java).
2. **Object Ownership Validation**:
   - When a recruiter queries `/api/recruiter/applications/{id}`, the service layer validates:
     $$\text{Application.getJob().getCompany().getId()} == \text{Caller.getVerifiedTenantId()}$$
   - Any mismatch immediately raises an `AccessDeniedException` (HTTP 403 Forbidden).
3. **Candidate Resume Privacy**:
   - Candidate resumes stored in [`CandidateResumeServiceImpl`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/candidate/service/impl/CandidateResumeServiceImpl.java) can only be accessed by:
     - The candidate who owns the document (`user.getId() == principal.getId()`).
     - A recruiter who has received an active job application from that candidate within their verified tenant company.
     - Direct unauthenticated or cross-candidate file access returns HTTP 403/404.

---

## 4. Verification Evidence & Test Coverage

All authorization rules are verified in automated test suites:
* `Module56SecurityTestingAndVulnerabilityManagementTest`: Validates JWT claims, algorithm confusion rejection, and tenant ThreadLocal cleanup.
* `Module41EnterpriseSecurityIntegrationTest`: Validates SuperAdmin privilege containment, locked user rejections, and Anti-IDOR guards across 19 test cases.
* `SubscriptionApiAuthorizationAndOwnershipSecurityTest`: Validates 7-layer billing authorization across 20 test cases.
