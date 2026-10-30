# HirrApp Module 08 — API Security & Authorization Matrix

**Document Reference:** `docs/architecture/recruitment/module-08/module-08-api-security-and-authorization-matrix.md`  
**Module ID:** Module 08  
**Module Name:** Recruitment API Contracts, Event Schemas & Frontend Integration Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal API Architect & Systems Integration Lead  

---

## 1. Security Architecture Principles

Recruitment platforms manage extremely sensitive personal, financial, and confidential business data. The HirrApp API security framework is grounded in four non-negotiable principles:

1. **Principle of Least Privilege (PoLP):** No user or role is granted broader access than strictly required for their job function (e.g., interviewers cannot view salary offers; candidates cannot see recruiter notes).
2. **Strict Multi-Tenant Boundary Isolation:** Tenant boundaries are verified on EVERY request via database queries or policy checks. No cross-tenant data leakage is permitted.
3. **Anti-IDOR (Insecure Direct Object Reference) Protection:** Supplying a valid numeric ID in a URL path (e.g., `/api/v1/applications/1042`) is NEVER sufficient for access. The server must verify that the requesting user's company owns the resource or that the candidate is the authenticated owner.
4. **Blind Review & Sensitive Field Masking:** When blind screening or blind interviewing is active, demographic and identifying candidate details are redacted from responses.

---

## 2. Operation-Level Role-Based Access Control (RBAC) Matrix

| Operation ID | Endpoint Route | Candidate | Recruiter | Hiring Manager | Interviewer | Company Admin | Super Admin |
| :--- | :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **OP-APP-01** | `POST /api/v1/applications/jobs/{id}/apply` | **ALLOW** | DENY | DENY | DENY | DENY | DENY |
| **OP-APP-02** | `POST /api/v1/applications/{id}/withdraw` | **ALLOW (Owner)** | **ALLOW** | DENY | DENY | **ALLOW** | **ALLOW** |
| **OP-APP-03** | `POST /api/v1/applications/pipeline/move` | DENY | **ALLOW** | **ALLOW** | DENY | **ALLOW** | **ALLOW** |
| **OP-APP-04** | `POST /api/v1/applications/{id}/assign` | DENY | **ALLOW** | DENY | DENY | **ALLOW** | **ALLOW** |
| **OP-SCR-01** | `POST /api/v1/recruitment/screening/jobs/{id}/criteria` | DENY | **ALLOW** | **ALLOW** | DENY | **ALLOW** | **ALLOW** |
| **OP-SCR-02** | `GET /api/v1/recruitment/screening/queue` | DENY | **ALLOW** | **ALLOW** | DENY | **ALLOW** | **ALLOW** |
| **OP-SCR-03** | `POST /api/v1/recruitment/screening/assessments` | DENY | **ALLOW** | **ALLOW** | DENY | **ALLOW** | **ALLOW** |
| **OP-INT-01** | `POST /api/v1/interviews` | DENY | **ALLOW** | **ALLOW** | DENY | **ALLOW** | **ALLOW** |
| **OP-INT-02** | `POST /api/v1/interviews/{id}/reschedule` | DENY | **ALLOW** | **ALLOW** | DENY | **ALLOW** | **ALLOW** |
| **OP-INT-03** | `POST /api/v1/interviews/{id}/cancel` | DENY | **ALLOW** | **ALLOW** | DENY | **ALLOW** | **ALLOW** |
| **OP-INT-04** | `GET /api/v1/interviewer/interviews` | DENY | **ALLOW** | **ALLOW** | **ALLOW** | **ALLOW** | **ALLOW** |
| **OP-EVAL-01** | `PUT /api/v1/interviewer/evaluations/{id}/draft` | DENY | DENY | **ALLOW (Assignee)** | **ALLOW (Assignee)** | DENY | DENY |
| **OP-EVAL-02** | `POST /api/v1/interviews/{id}/evaluations` | DENY | DENY | **ALLOW (Assignee)** | **ALLOW (Assignee)** | DENY | DENY |
| **OP-DEC-01** | `POST /api/v1/recruitment/decisions` | DENY | **ALLOW** | **ALLOW** | DENY | **ALLOW** | **ALLOW** |
| **OP-DEC-02** | `POST /api/v1/recruitment/decisions/{id}/approve` | DENY | DENY | DENY | DENY | **ALLOW** | **ALLOW** |
| **OP-OFF-01** | `POST /api/v1/offers` | DENY | **ALLOW** | DENY | DENY | **ALLOW** | **ALLOW** |
| **OP-OFF-02** | `POST /api/v1/offers/{id}/extend` | DENY | **ALLOW** | DENY | DENY | **ALLOW** | **ALLOW** |
| **OP-OFF-03** | `POST /api/v1/candidate/offers/{id}/respond` | **ALLOW (Owner)** | DENY | DENY | DENY | DENY | DENY |
| **OP-PRE-01** | `POST /api/v1/prehire/cases` | DENY | **ALLOW** | DENY | DENY | **ALLOW** | **ALLOW** |
| **OP-PRE-02** | `POST /api/v1/prehire/cases/{id}/clear` | DENY | DENY | DENY | DENY | **ALLOW** | **ALLOW** |
| **OP-TSK-01** | `POST /api/v1/recruitment/tasks/assign` | DENY | **ALLOW** | **ALLOW** | DENY | **ALLOW** | **ALLOW** |
| **OP-TSK-02** | `PATCH /api/v1/recruitment/tasks/{id}/status` | DENY | **ALLOW** | **ALLOW** | **ALLOW (Assignee)** | **ALLOW** | **ALLOW** |
| **OP-ANL-01** | `GET /api/v1/analytics/recruitment/funnel` | DENY | **ALLOW** | **ALLOW** | DENY | **ALLOW** | **ALLOW** |
| **OP-ANL-02** | `GET /api/v1/analytics/recruitment/sla-bottlenecks` | DENY | DENY | **ALLOW** | DENY | **ALLOW** | **ALLOW** |
| **OP-CND-01** | `GET /api/v1/candidate/applications` | **ALLOW (Owner)** | DENY | DENY | DENY | DENY | DENY |
| **OP-CND-02** | `GET /api/v1/candidate/applications/{id}` | **ALLOW (Owner)** | DENY | DENY | DENY | DENY | DENY |

---

## 3. Multi-Tenant Isolation & Anti-IDOR Enforcement

### 3.1 Tenant Verification Architecture
All enterprise recruitment data is partitioned by `company_id`.

```java
@PreAuthorize("@companyAccessPolicyService.hasAccessToApplication(principal, #applicationId)")
@PostMapping("/api/v1/applications/{applicationId}/assign")
public ResponseEntity<ApiResponse<JobApplicationResponse>> assignRecruiter(
        @PathVariable Long applicationId,
        @RequestBody AssignRecruiterRequest request) { ... }
```

In `CompanyAccessPolicyService`:
1. Extract `currentCompanyId` from the authenticated `UserPrincipal` (derived from JWT claim `cid`).
2. Query database for `application.getJob().getCompany().getId()`.
3. If `targetCompanyId != currentCompanyId` and user is not `SUPER_ADMIN`, throw `AccessDeniedException` (HTTP 403 Forbidden).
4. Record security audit log entry in `audit_events` with actor IP, timestamp, target entity, and violation reason.

### 3.2 Candidate IDOR Defense
For candidate endpoints (`/api/v1/candidate/applications/{id}`):
- The service explicitly asserts:
  ```java
  if (!application.getUser().getId().equals(principal.getUserId())) {
      throw new AccessDeniedException("You are not authorized to view this application.");
  }
  ```
- Prevents candidates from probing sequential integer IDs to view other candidates' application histories.

---

## 4. Blind Review & Field Masking Policy

To support unbiased hiring evaluations and comply with EEOC / diversity regulations, the API layer provides dynamic field masking based on the stage and requester role:

```
[Candidate Entity] ---> [Security Serializer / Jackson Filter] ---> [Masked DTO]
```

### Masking Rules Table
| Field Name | Candidate View | Interviewer View (Before Eval) | Interviewer View (After Eval) | Recruiter View | Hiring Manager View |
| :--- | :---: | :---: | :---: | :---: | :---: |
| **Candidate Full Name** | Visible | Masked (e.g. "Candidate #1042") | Revealed | Visible | Visible |
| **Candidate Photo / Avatar** | Visible | Masked (Default silhouette) | Masked | Visible | Visible |
| **Candidate Email & Phone** | Visible | Redacted | Redacted | Visible | Visible |
| **Graduation Year / Age** | Visible | Redacted | Redacted | Visible | Visible |
| **Peer Interviewer Scorecards**| Redacted | Redacted (Blind review) | Visible after submit | Visible | Visible |
| **Offered Salary & Equity** | Visible (on offer) | Redacted | Redacted | Masked (unless Lead) | Visible |
| **Internal Recruiter Notes** | Redacted | Redacted | Redacted | Visible | Visible |

---

## 5. Inter-Service Security & Service Tokens

In preparation for distributed microservices (Module 06):
1. **Transport Security:** All service-to-service calls mandate **Mutual TLS (mTLS)** with certificates issued by an internal HashiCorp Vault CA.
2. **Service-to-Service JWTs:** When the Application Lifecycle Service invokes the Interview Service, it requests an ephemeral service token signed by asymmetric RSA-256 keys containing:
   - `iss: hirrapp-auth`
   - `sub: svc-application-engine`
   - `aud: svc-interview-service`
   - `exp: 300` (5 minutes)
   - `scope: ["interviews:schedule", "interviews:read"]`
3. **Public Gateway Termination:** External clients terminate SSL at the API Gateway. The Gateway validates client JWTs, injects verified user identity headers (`X-User-Id`, `X-Company-Id`, `X-User-Roles`), and signs the downstream request.

---

**Next Artifact:** `module-08-contract-testing-and-acceptance-plan.md`

