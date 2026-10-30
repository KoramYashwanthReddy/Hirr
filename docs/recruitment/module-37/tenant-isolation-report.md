# Module 37: Multi-Tenant Isolation & Boundary Security Report

## 1. Multi-Tenant Architecture Overview

HirrApp implements a pooled schema multi-tenancy model where tenant segregation is enforced deterministically at the routing, service, and persistence layers.

### Multi-Tenant Isolation Mechanics

1. **Tenant Identification & Ingress Binding:**
   - Every tenant request is tagged with the user's authenticated company membership.
   - The optional `X-Company-Id` header provides multi-company user selection.
   - The `TenantContextFilter` verifies that the authenticated user possesses active membership (`CompanyMemberStatus.ACTIVE`) in the specified company.
   - Validated tenant context is stored in `TenantContextHolder` (a `ThreadLocal` storage), cleaned up reliably in a `finally` block.

2. **Query Filtering & Row-Level Segregation:**
   - Every recruitment entity (`JobApplication`, `JobPosting`, `Interview`, `HiringDecision`, `JobOffer`, `PreHireWorkflow`, `RecruitmentDocument`, `RecruitmentCommunication`) contains a mandatory, indexed `company_id` column.
   - All repository query methods require explicit `companyId` filtering (e.g. `findByCompanyIdAndStatus`, `existsByIdAndCompanyId`).

3. **Controller Boundary Checks:**
   - Methods like `resolveAuthorizedCompanyId()` in controllers explicitly compare the requested ID against the authenticated tenant context. If a user tries to pass `?companyId=999` while belonging to company `100`, an `AccessDeniedException` is thrown immediately.

---

## 2. Empirical Cross-Tenant Penetration Tests

| Test Scenario | Attack Vector | Expected Outcome | Actual Verification |
|---------------|---------------|------------------|---------------------|
| **Cross-Tenant Analytics Query** | Company Beta recruiter queries `/api/recruiter/analytics?companyId={CompanyAlpha.id}` | HTTP 403 Forbidden | **VERIFIED** — Rejection with `Cross-tenant access forbidden` |
| **Cross-Tenant Document Access** | Company Beta recruiter attempts `GET /api/recruitment/documents/applications/{AlphaAppId}` | HTTP 401 / 403 Forbidden | **VERIFIED** — Rejection preventing document leakage |
| **Cross-Tenant Screening Submission** | Company Beta recruiter submits assessment for Company Alpha's application | HTTP 401 / 403 Forbidden | **VERIFIED** — Rejection with `Access denied: application does not belong to specified company` |
| **Cross-Tenant Offer Delivery** | Company Beta recruiter attempts to deliver Company Alpha's job offer | HTTP 401 / 403 Forbidden | **VERIFIED** — Company isolation enforced in service layer |
| **Candidate Cross-Application Access** | Candidate X attempts to view Candidate Y's offer letter PDF | HTTP 403 Forbidden / 404 | **VERIFIED** — Candidate ownership check enforces strict privacy |

