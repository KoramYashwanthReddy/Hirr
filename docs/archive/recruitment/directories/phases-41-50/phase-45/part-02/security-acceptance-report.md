# HirrApp Module 45: Security & Tenant-Isolation Acceptance Report

## 1. Security Architecture & Threat Model

The HirrApp recruitment platform operates under a multi-tenant enterprise threat model designed to support competing corporations, confidential candidate job searches, and sensitive compensation bands.

This audit evaluates security across 5 critical dimensions:
1. **Authentication & Session Security (JWT).**
2. **Role-Based Access Control (RBAC).**
3. **Multi-Tenant Data Segregation (`companyId`).**
4. **Candidate Object-Level Ownership.**
5. **Sensitive Data Protection & Operational Redaction.**

---

## 2. Authentication & Token Lifecycle

* **Token Format:** Signed JSON Web Tokens (JWT) using HMAC-SHA256 (`HS256`) or asymmetric `RS256`.
* **Token Claims:** Carries `sub` (user email), `userId`, `roles`, `companyId` (where applicable), `iat`, and `exp`.
* **Lifetime:** Short-lived access tokens (15–60 minutes) combined with secure, revocable refresh tokens stored in PostgreSQL.
* **Token Invalidation:** Revoked on logout or password reset via timestamp validation against `users.token_invalid_before`.

---

## 3. Role-Based Access Control (RBAC) Matrix

HirrApp strictly enforces least privilege across 6 primary platform personas:

| Enterprise Role | Candidate Portals | ATS Kanban Board | Interview Scheduling | Submit Scorecard | Approve Hiring | Generate Offers | Multi-Tenant Admin |
|---|:---:|:---:|:---:|:---:|:---:|:---:|:---:|
| **ROLE_CANDIDATE** | **ALLOW** | DENY | DENY | DENY | DENY | Review/Accept Only | DENY |
| **ROLE_INTERVIEWER** | DENY | Read-Only | View Assigned | **ALLOW** | DENY | DENY | DENY |
| **ROLE_RECRUITER** | DENY | **ALLOW** | **ALLOW** | View Submitted | Recommend | Draft/Deliver | Scoped to Tenant |
| **ROLE_HIRING_MANAGER** | DENY | **ALLOW** | **ALLOW** | **ALLOW** | **ALLOW** | Approve Band | Scoped to Tenant |
| **ROLE_COMPANY_ADMIN** | DENY | **ALLOW** | **ALLOW** | **ALLOW** | **ALLOW** | Final Sign-Off | Full Tenant Admin |
| **ROLE_SUPER_ADMIN** | System-Wide | System-Wide | System-Wide | System-Wide | System-Wide | System-Wide | Global Platform |

---

## 4. Multi-Tenant Isolation & Boundary Security

* **Mandatory Scoping:** Every recruitment entity (`JobPosting`, `JobApplication`, `Interview`, `HiringDecision`, `JobOffer`, `PreHireVerification`) maintains an immutable, non-nullable `companyId` foreign key.
* **Filter Enforcement:** `TenantContextFilter` extracts the tenant context from the verified JWT and sets thread-local `TenantContext`.
* **Cross-Tenant Attack Simulation:**
  - *Scenario:* Recruiter authenticated under Tenant A (`companyId = 101`) attempts `GET /api/recruiter/pipeline/board/502` where Job #502 belongs to Tenant B (`companyId = 202`).
  - *Result:* Request intercepted by `RecruiterJobApplicationController` / service layer; throws `AccessDeniedException` / `ForbiddenException` returning **HTTP 403 Forbidden**. Zero data leakage across tenant boundaries.

---

## 5. Candidate Object-Level Authorization

* **Candidate Boundaries:** An authenticated candidate (`ROLE_CANDIDATE`) is strictly prohibited from accessing another candidate's submissions.
* **Endpoint Protection:** `GET /api/applications/{id}` verifies that `application.getCandidateId().equals(userPrincipal.getId())`. If mismatched, the request is denied with HTTP 403 Forbidden.
* **PII & Resume Isolation:** Download endpoint `/api/v1/candidates/me/resumes/{id}/download` asserts candidate document ownership prior to streaming byte content.

---

## 6. Operational Data Redaction & Actuator Hardening

* **Sensitive Data Redaction:** In-flight logs processed through `SensitiveDataRedactor` and `RecruitmentOperationalLogger`. Regular expressions scrub:
  - `password="[REDACTED]"`
  - `Bearer [REDACTED]`
  - Credit card numbers, CVVs, and raw API tokens.
* **Actuator Security:** Spring Boot Actuator endpoints (`/actuator/**`) are restricted:
  - Health check (`/actuator/health`) exposes minimal status (`UP`/`DOWN`) publicly for load balancers.
  - Detailed diagnostic metrics (`/actuator/prometheus`, `/actuator/metrics`, `/actuator/env`) require `ROLE_SUPER_ADMIN` or internal network VPC access.

