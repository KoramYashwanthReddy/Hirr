# Hirr Unified Search Platform (HUSP) — Module 49: Cross-Role Integration Verification

## 1. Role Verification Scope
HUSP enforces rigorous role-based access control (RBAC) across 8 distinct personas. This integration verification ensures that no user can access data outside their authorized permission boundary, and that failure handling always **fails closed** (HTTP 401 Unauthorized or HTTP 403 Forbidden).

---

## 2. Cross-Role Permissions Matrix

| Persona / Role | Permitted Search Domains | Prohibited Search Domains | Facet Access | Autocomplete Access | Snippet PII Exposure |
|---|---|---|---|---|---|
| **1. Anonymous / Public** | `JOB`, `COMPANY` | `CANDIDATE`, `DOCUMENT` | Global facets only | `JOB`, `COMPANY` only | Stripped / Redacted |
| **2. Candidate / General User** (`ROLE_USER`, `ROLE_CANDIDATE`) | `JOB`, `COMPANY` | `CANDIDATE`, `DOCUMENT` | Global facets only | `JOB`, `COMPANY` only | Stripped / Redacted |
| **3. Interviewer** (`ROLE_INTERVIEWER`) | `JOB`, `COMPANY` | `CANDIDATE`, `DOCUMENT` | Global facets only | `JOB`, `COMPANY` only | Stripped / Redacted |
| **4. Recruiter** (`ROLE_RECRUITER`) | `JOB`, `COMPANY`, `CANDIDATE`, `DOCUMENT` | None (within tenant) | Own Company & Global | All Domains (within tenant) | Unmasked within tenant |
| **5. Hiring Manager** (`ROLE_HIRING_MANAGER`) | `JOB`, `COMPANY`, `CANDIDATE` | `DOCUMENT` (unless granted) | Own Company & Global | All Domains (within tenant) | Unmasked within tenant |
| **6. Company Administrator** (`ROLE_COMPANY_ADMIN`) | `JOB`, `COMPANY`, `CANDIDATE`, `DOCUMENT` | None (within tenant) | Own Company & Global | All Domains (within tenant) | Unmasked within tenant |
| **7. Company Owner** (`ROLE_COMPANY_OWNER`) | `JOB`, `COMPANY`, `CANDIDATE`, `DOCUMENT` | None (within tenant) | Own Company & Global | All Domains (within tenant) | Unmasked within tenant |
| **8. Platform Administrator** (`ROLE_ADMIN`, `ROLE_SUPER_ADMIN`) | `JOB`, `COMPANY`, `CANDIDATE`, `DOCUMENT` | None (Cross-tenant allowed) | Any Company & Global | All Domains (Global) | Unmasked |

---

## 3. End-to-End Persona Verification Results

### Persona 1: Anonymous / Public Caller
- **Unified Search (`POST /api/v1/search`)**:
  - `entityTypes: ["job", "company"]` -> **200 OK**
  - `entityTypes: ["candidate"]` -> **403 Forbidden**
  - `entityTypes: ["document"]` -> **403 Forbidden**
- **Dedicated Endpoints**:
  - `GET /api/v1/search/jobs` -> **200 OK**
  - `GET /api/v1/search/companies` -> **200 OK**
  - `GET /api/v1/search/candidates` -> **401/403 Forbidden**
- **Autocomplete & Facets**:
  - `GET /api/v1/search/autocomplete?domain=job` -> **200 OK**
  - `GET /api/v1/search/autocomplete?domain=candidate` -> **403 Forbidden**
  - `GET /api/v1/search/facets` -> **200 OK**
  - `GET /api/v1/search/facets?companyId=10` -> **403 Forbidden**

### Persona 2: Candidate / General User (`ROLE_USER` / `ROLE_CANDIDATE`)
- Public job and company search verified operational.
- Candidate database searches return immediate 403 Forbidden.
- User search history (`/api/v1/search/recent`) isolated strictly to `principal.id`.

### Persona 3: Interviewer (`ROLE_INTERVIEWER`)
- Allowed public jobs/companies exploration.
- Direct candidate directory search (`GET /api/v1/search/candidates`) fails closed with 403 Forbidden.
- Candidate profile view restricted to specific assigned interview evaluations.

### Persona 4: Recruiter (`ROLE_RECRUITER`)
- Full talent database query access enabled for caller's tenant (`companyId = 10`).
- Document search for resumes, offer letters, and job specs authorized.
- Shortlisting, candidate bookmarking, and unmasked candidate contact details enabled.

### Persona 5: Hiring Manager (`ROLE_HIRING_MANAGER`)
- Multi-domain search with candidate domain succeeds within tenant.
- Document search gated by explicit authorization boundaries.

### Persona 6 & 7: Company Administrator & Owner
- Full tenant administrative query access enabled.
- Company-specific facet inspection for own tenant (`companyId = 10`) succeeds.
- Cross-company inspection for foreign tenant (`companyId = 20`) strictly rejected (403 Forbidden).

### Persona 8: Platform Administrator (`ROLE_ADMIN`, `ROLE_SUPER_ADMIN`)
- Universal cross-tenant access permitted.
- Platform administration and governance endpoints (`/api/v1/search/admin/**`) fully accessible.

