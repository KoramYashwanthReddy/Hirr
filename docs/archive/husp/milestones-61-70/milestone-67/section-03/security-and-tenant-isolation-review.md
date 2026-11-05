# HUSP Module 67 — Security and Tenant Isolation Review

## 1. Security Architecture and Governance

HirrApp Unified Search Platform operates in a multi-tenant enterprise environment where recruiters, hiring managers, and candidates represent diverse organizations.
Module 67 implements zero-trust verification rules across:
1. Multi-tenant isolation at the service and data layer.
2. Role-Based Access Control (RBAC) on all evaluation endpoints.
3. Strict prohibition of sensitive, protected personal attributes.
4. Input sanitization and bounds enforcement.

---

## 2. Multi-Tenant Isolation Enforcement

Candidate eligibility evaluations frequently cross candidate and job records. The engine enforces the following isolation invariants:

### 2.1 Requisition Boundary
* In `DefaultCandidateEligibilityService`:
  ```java
  if (job.getCompanyId() != null && principal.getCompanyId() != null) {
      if (!principal.getCompanyId().equals(job.getCompanyId()) && !principal.isSystemAdmin()) {
          throw new SecurityException("Unauthorized: Requisition belongs to another enterprise tenant");
      }
  }
  ```
* A recruiter from Tenant A cannot evaluate candidates against a job requisition owned by Tenant B.

### 2.2 Candidate Data Privacy Boundary
* Public candidates (those whose profiles are marked publicly searchable) can be evaluated by authorized recruiters.
* Private candidates (internal employees or confidential applicants) can ONLY be evaluated by recruiters within the candidate's assigned company/tenant.
* Candidate contact information (phone, email, exact residence) is never exposed via the eligibility response payload. Only verified credential statuses and aggregated metrics are returned.

---

## 3. Strict Non-Discriminatory Compliance

Module 67 strictly adheres to fair hiring practices, EEOC guidelines, and GDPR Article 22 principles:

* **Zero Protected Characteristics**: The data model and evaluation logic strictly exclude:
  - Race, ethnicity, or nationality
  - Religion or political affiliation
  - Gender, gender identity, or sexual orientation
  - Age or birthdate
  - Marital status or family composition
  - Disability or health status
* **Deterministic Merit-Based Rules Only**:
  - Validated work experience duration (months)
  - Relevant experience in declared technical domains
  - Educational attainment level and accredited fields of study
  - Professional licensure and industry certifications
  - Explicit candidate work authorization and location preferences (collected lawfully)

---

## 4. Role-Based Access Control (RBAC) Matrix

| Endpoint | Permitted Roles | Unauthorized Action |
| :--- | :--- | :--- |
| `POST /api/v1/search/eligibility/evaluate` | `RECRUITER`, `TALENT_ACQUISITION`, `HIRING_MANAGER`, `ADMIN` | 403 Forbidden |
| `POST /api/v1/search/eligibility/batch` | `RECRUITER`, `TALENT_ACQUISITION`, `ADMIN` | 403 Forbidden |
| `POST /api/v1/search/eligibility/combined` | `RECRUITER`, `TALENT_ACQUISITION`, `ADMIN` | 403 Forbidden |
| `GET /api/v1/search/eligibility/levels` | All Authenticated Users | 401 Unauthorized |

Candidates (`CANDIDATE` role) cannot evaluate arbitrary job requisitions or batch evaluate other candidates. Candidate self-evaluation against publicly applied jobs is routed through safe applicant workflows.

---

## 5. Input Validation & Defense-in-Depth

* **Date Bounds Enforcement**:
  - `startDate > endDate` throws an invalid interval warning and rejects corrupt periods.
  - Future start dates (`startDate > referenceDate`) are excluded from accrued experience.
* **Array Length Limits**:
  - Batch requests are capped at 100 candidate IDs per invocation to prevent resource starvation.
  - Employment history lists per candidate are bounded at 50 intervals.
* **String Normalization**:
  - Certification names, degree titles, and skill keywords undergo uppercase normalization and punctuation stripping before comparison, preventing injection attacks.

