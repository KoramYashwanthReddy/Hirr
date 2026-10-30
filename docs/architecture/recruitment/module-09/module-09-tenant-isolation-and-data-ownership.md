# HirrApp Module 09 — Tenant Isolation & Data Ownership Architecture

**Document Reference:** `docs/architecture/recruitment/module-09/module-09-tenant-isolation-and-data-ownership.md`  
**Module ID:** Module 09  
**Module Name:** Recruitment Security, Tenant Isolation & Data Integrity Architecture  
**Phase:** Phase 2 — Database, Security & Core Engine Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal Multi-Tenant SaaS Architect & PostgreSQL Data Integrity Specialist  

---

## 1. Canonical Tenant Identification & Lifecycle

In HirrApp, a **Tenant** is canonically identified by `company_id` (64-bit integer, foreign key to `companies.id`).

Tenant context is never trusted blindly from client request parameters. It is authoritatively established, validated, and managed across the request lifecycle:

```
[ Incoming HTTP Request ]
           |
           v
[ 1. Extraction: X-Company-ID / X-Tenant-ID / Query Param / Path Regex ]
           |
           v
[ 2. Database Validation: TenantAuthorizationService ]
     - Company exists in companies table?
     - Company status == ACTIVE (not DELETED or SUSPENDED)?
     - Authenticated user has ACTIVE record in company_members?
           |
     +-----+-----+
     |           |
 (Invalid)    (Valid)
     |           |
     v           v
[ 403 Forbidden ] [ 3. Populate TenantContextHolder & SLF4J MDC ("tenantId") ]
                 |
                 v
           [ Controller / Service / Repository Execution ]
                 |
                 v
           [ 4. Finally Block: TenantContextHolder.clear() & MDC.remove() ]
```

### Context Isolation Guarantee
As verified in `TenantContextFilter.java:59`:
```java
try {
    filterChain.doFilter(request, response);
} finally {
    TenantContextHolder.clear();
    MDC.remove("tenantId");
}
```
The `finally` block guarantees that `ThreadLocal` context is purged upon thread completion, preventing tenant context leakage across container worker threads.

---

## 2. Candidate Data vs. Corporate Tenant Data Boundaries

A foundational challenge in recruitment platforms is managing candidates who apply to multiple competing companies. The system must never treat an entire candidate user account as the exclusive property of a single company.

### 2.1 The Three-Tier Data Ownership Model

```
+-----------------------------------------------------------------------------------+
| TIER 1: CANDIDATE-CONTROLLED DATA SPACE (Global / User-Owned)                     |
| - users table (Name, Email, Password, 2FA credentials)                            |
| - candidate_profiles table (Bio, Education, Past Work History, Master Resume)    |
| - candidate_preferences (Job search preferences, notification channels)           |
| Ownership: Candidate User ID. Zero company can edit or delete this space.         |
+-----------------------------------------------------------------------------------+
                                      |
                           (Application Submission)
                                      v
+-----------------------------------------------------------------------------------+
| TIER 2: APPLICATION SNAPSHOT BOUNDARY (Consent-Governed Immutable Record)         |
| - job_applications table (Application Number, Applied Date, Source)               |
| - application_resume_snapshot (Frozen copy of resume at submission time)          |
| - application_screening_answers (Frozen questionnaire answers)                    |
| Ownership: Dual-key (candidate_id, company_id). Read-only snapshot.              |
+-----------------------------------------------------------------------------------+
                                      |
                            (Recruitment Workflow)
                                      v
+-----------------------------------------------------------------------------------+
| TIER 3: CORPORATE TENANT DATA SPACE (Company-Owned Proprietary Records)           |
| - recruitment_stages & pipeline_state                                             |
| - screening_assessments & internal recruiter notes                                |
| - interview_schedules, interview_evaluations, scorecards                          |
| - hiring_decisions, decision_approvals                                            |
| - job_offers, compensation_breakdowns, pre_hire_cases                             |
| Ownership: Strictly Company ID. Candidate has ZERO access to this private tier.   |
+-----------------------------------------------------------------------------------+
```

### 2.2 Operational Separation Rules
1. **Candidate Profile Edits:** If a candidate updates their master profile (e.g. changes their phone number or uploads a new resume), existing submitted job applications to Company A do NOT automatically mutate. The frozen snapshot preserves the historical record of what was submitted.
2. **Candidate Application Withdrawal:** When a candidate withdraws an application (`POST /api/v1/applications/{id}/withdraw`), the corporate recruitment record transitions to `WITHDRAWN`, but the company's internal notes and historical interview feedback remain preserved for compliance audit.
3. **Candidate Account Deletion (GDPR):** If a candidate exercises "Right to be Forgotten", their master user account and PII are anonymized, but company recruitment transaction logs retain pseudonymized identifiers (e.g. `ANON_USER_8901`) to comply with statutory employment dispute retention laws.

---

## 3. PostgreSQL Tenant Isolation & Row-Level Security (RLS)

To eliminate software bugs where developers accidentally omit `WHERE company_id = ?`, the database architecture establishes three defensive layers:

### 3.1 Layer 1 — Explicit `company_id` Foreign Keys
Every corporate recruitment table must include a mandatory `company_id BIGINT NOT NULL REFERENCES companies(id)` column with an index:
- `job_applications.company_id`
- `interviews.company_id`
- `interview_evaluations.company_id`
- `hiring_decisions.company_id`
- `job_offers.company_id`
- `recruitment_tasks.company_id`

### 3.2 Layer 2 — PostgreSQL Row-Level Security (RLS) Policies
Downstream migration modules must enable native PostgreSQL RLS:
```sql
ALTER TABLE job_applications ENABLE ROW LEVEL SECURITY;

CREATE POLICY tenant_isolation_policy ON job_applications
    FOR ALL
    USING (company_id = NULLIF(current_setting('app.current_tenant_id', true), '')::bigint);
```
During connection checkout in the Spring Data JPA connection pool, a lightweight session variable is set:
```sql
SET LOCAL app.current_tenant_id = '12';
```
Any raw SQL, JPQL, or native query that fails to filter by `company_id` is automatically restricted by the database engine to rows belonging to Company 12.

### 3.3 Layer 3 — Composite Foreign Key Integrity
To prevent cross-tenant parent-child relationships (e.g., linking an interview for Company 12 to an application for Company 99):
```sql
ALTER TABLE job_applications ADD CONSTRAINT uq_app_id_company UNIQUE (id, company_id);

ALTER TABLE interviews ADD CONSTRAINT fk_interview_application_tenant 
    FOREIGN KEY (application_id, company_id) 
    REFERENCES job_applications(id, company_id) 
    ON DELETE RESTRICT;
```
This guarantees at the database constraint level that an interview cannot reference an application belonging to a different tenant.

---

## 4. Cross-Tenant Failure Scenarios & Security Mitigations

| Failure Scenario | Threat Vector | System Detection Point | Mandated Secure Behavior | Verification Metric |
| :--- | :--- | :--- | :--- | :--- |
| **Missing Tenant Context** | Request to `/api/v1/recruiter/pipeline` without company header or session context. | `TenantContextFilter` | Immediate HTTP `403 Forbidden` with `"Tenant context required"`. No controller invocation. | 100% blocked; audit log emitted. |
| **Forged Tenant Header** | User A (Member of Co. 10) sends header `X-Company-ID: 20` (Competitor). | `TenantAuthorizationServiceImpl.validateAndBuildDescriptor` | Database query checks `company_members` for `(20, UserA)`. Record not found. Throws `UnauthorizedException`. Returns HTTP `403`. | Logged as `TENANT_ACCESS_DENIED`. |
| **Recruiter with Multiple Memberships** | Recruiter belongs to both Co. 10 and Co. 20; performs move on Co. 10 card while Co. 20 is active in header. | `recruitmentSecurity.canAccessApplication` | Verifies `application.company_id == active_tenant_id`. Rejects with HTTP `403`. | Prevents inadvertent cross-company mutation. |
| **Removed User with Valid JWT** | Recruiter fired from Co. 10; JWT has 8 hours remaining until expiration. | `CustomUserDetailsService` / `TenantAuthorizationService` | On *every* request, `findByCompanyIdAndUserId` checks `CompanyMemberStatus.ACTIVE`. Membership revoked $\rightarrow$ immediate HTTP `403`. | Zero-latency revocation; no stale token window. |
| **Cross-Tenant Cache Collision** | Redis cache key uses `hirr:application:1042` without tenant scoping. | `RedisKeyService` | Mandatory tenant namespace: `hirr:company:{companyId}:application:{id}`. Redis keys isolated. | Zero cross-company cache read risk. |
| **Event Delivered to Wrong Tenant** | Kafka/Redis consumer reads event with `companyId: 99` in tenant 12 worker. | Event Consumer Filter | Consumer validates `event.companyId == worker.activeTenantId`. Drops mismatched event and triggers security alert. | Zero cross-tenant event processing. |

---

**Next Artifact:** `module-09-candidate-privacy-and-sensitive-data-classification.md`

