# HirrApp Module 49 — Fair Hiring Configuration

## 1. Configuration Model

Fair Hiring Mode is configured through the `FairHiringConfiguration` entity, keyed per job requisition (`job_id`) with fallback to the company-level policy (`company_id`):

| Configuration Attribute | Type | Default Value | Description |
| :--- | :--- | :--- | :--- |
| `enabled` | `BOOLEAN` | `true` | Master toggle activating blind screening and bias guardrails. |
| `maskedStages` | `VARCHAR(255)` | `APPLIED,SCREENING,SHORTLISTED` | Comma-separated recruitment stages during which candidate identity masking is active. |
| `maskedFields` | `VARCHAR(255)` | `NAME,PHOTO,EMAIL,PHONE,LOCATION,RESUME_DIRECT_DOWNLOAD` | Specific candidate attributes concealed from reviewers. |
| `unmaskedRoles` | `VARCHAR(255)` | `ROLE_COMPANY_ADMIN,ROLE_SUPER_ADMIN` | Privileged roles exempted from masking to facilitate operational audits and hiring compliance. |
| `evaluationRequiredBeforeReveal` | `BOOLEAN` | `true` | Requires at least one submitted structured scorecard evaluation before candidate identity can be unmasked. |
| `revealPermittedStages` | `VARCHAR(255)` | `INTERVIEW,OFFER,HIRED` | Lifecycle stages where candidate reveal is legally and operationally permissible. |
| `requireStructuredCriteria` | `BOOLEAN` | `true` | Mandates documented job criteria definitions for the requisition. |
| `version` | `BIGINT` | `0` | Optimistic locking token preventing silent configuration overwrites. |

---

## 2. Configuration Hierarchy & Resolution

When evaluating whether blind screening applies to a candidate application:
1. **Requisition-Level Policy:** Lookup `fair_hiring_configurations` matching `application.jobId`.
2. **Company-Level Default:** If no job-specific override exists, lookup matching `company_id` with `job_id IS NULL`.
3. **Safe System Fallback:** If neither is explicitly persisted, an active default policy (`enabled=true`) is instantiated in memory to enforce safe blind screening by default.

---

## 3. Configuration Update Governance

* Modifying configuration requires authoritative company permission (`MANAGE_JOBS` or `ROLE_COMPANY_ADMIN`).
* Updating stages is validated against known system stages (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`, `WITHDRAWN`). Unknown stages immediately trigger `BadRequestException`.
* Every configuration creation or mutation writes an immutable `FairHiringAuditLog` recording the actor's user ID, email, target job ID, and diff summary.
