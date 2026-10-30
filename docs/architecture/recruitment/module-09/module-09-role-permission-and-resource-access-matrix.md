# HirrApp Module 09 — Role-Permission & Resource Access Matrix

**Document Reference:** `docs/architecture/recruitment/module-09/module-09-role-permission-and-resource-access-matrix.md`  
**Module ID:** Module 09  
**Module Name:** Recruitment Security, Tenant Isolation & Data Integrity Architecture  
**Phase:** Phase 2 — Database, Security & Core Engine Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal Application Security Architect & Enterprise Authorization Specialist  

---

## 1. Centralized Authorization Philosophy: Deny-by-Default

HirrApp strictly enforces a **Deny-by-Default** security posture. No user, service, or API client is granted access to any recruitment resource unless an explicit policy rule permits the operation based on five concurrent validation factors:

$$\text{Access Granted} \iff \text{Authenticated}(P) \land \text{HasRole}(P, R) \land \text{BelongsToTenant}(P, T) \land \text{OwnsOrAssigned}(P, \text{Resource}) \land \text{StatePermits}(\text{Resource}, O)$$

Where:
- $P$: Authenticated User Principal.
- $R$: Global Role (`Role`) or Company-Scoped Role (`CompanyRole`).
- $T$: Tenant context identifier (`companyId`).
- $\text{Resource}$: Target entity instance (`JobApplication`, `Interview`, `HiringDecision`, `Offer`).
- $O$: Requested operation (`READ`, `WRITE`, `APPROVE`, `EXPORT`, etc.).

---

## 2. Canonical Roles Definition & Scope

As verified in `com.hyrrapp.modules.auth.entity.Role` and `com.hyrrapp.modules.company.entity.CompanyRole`, the platform recognizes seven primary recruitment actors:

1. **`CANDIDATE` (Represented in database as `ROLE_USER`):** Individual job seekers. Only authorized to access their own candidate profile, active applications, interview invites, and received offers.
2. **`INTERVIEWER` (`CompanyRole.INTERVIEWER`):** Technical or functional staff assigned to interview rounds. Authorized only to view assigned candidate resumes (blind review mode), auto-save draft scorecards, and submit final scorecards.
3. **`HIRING_MANAGER` (`CompanyRole.HIRING_MANAGER`):** Department leads responsible for a job requisition. Authorized to review applications for their jobs, view scorecards, request interviews, and record hiring recommendations.
4. **`RECRUITER` (`CompanyRole.RECRUITER`):** Corporate talent acquisition personnel. Authorized to manage the Kanban pipeline, screen applicants, schedule interviews, dispatch tasks, draft offers, and initiate pre-hire verifications for their tenant company.
5. **`COMPANY_ADMIN` (`CompanyRole.COMPANY_ADMIN`):** Corporate HR or executive administrator. Holds full administrative authority within their company workspace, including approving hiring decisions, managing company recruiters/interviewers, and configuring screening rubrics.
6. **`COMPANY_OWNER` (`CompanyRole.COMPANY_OWNER`):** Primary corporate account holder. Holds all permissions of `COMPANY_ADMIN` plus billing, subscription tier upgrades, and ownership transfers.
7. **`SUPER_ADMIN` / `ADMIN` (`Role.SUPER_ADMIN`, `Role.ADMIN`):** Platform operations engineers. Authorized for cross-tenant maintenance, platform diagnostics, and compliance audits with mandatory security audit logging.

---

## 3. Comprehensive Role-Permission & Resource Access Matrix

| Resource Category | Operation | Candidate (`USER`) | Interviewer | Hiring Manager | Recruiter | Company Admin | Super Admin | Mandatory Conditions & Workflow State Constraints |
| :--- | :--- | :---: | :---: | :---: | :---: | :---: | :---: | :--- |
| **Candidate Profile** | Read | **ALLOW (Self)** | **ALLOW (Masked)** | **ALLOW** | **ALLOW** | **ALLOW** | **ALLOW** | Interviewer sees masked profile (REC-004) until scorecard submitted. |
| | Update | **ALLOW (Self)** | DENY | DENY | DENY | DENY | DENY | Profile updates do not mutate submitted application snapshots. |
| **Candidate Private Data** (Phone, Address, SSN) | Read | **ALLOW (Self)** | DENY | DENY | **ALLOW** | **ALLOW** | **ALLOW (Audited)** | Strictly redacted from Interviewers and Hiring Managers. |
| **Job Application** | Create | **ALLOW** | DENY | DENY | DENY | DENY | DENY | Job must be `PUBLISHED`; candidate not in 90-day cooldown (REC-001). |
| | Read | **ALLOW (Self)** | **ALLOW (Assigned)** | **ALLOW (Dept)** | **ALLOW** | **ALLOW** | **ALLOW** | Candidate sees sanitized view (REC-008); staff must match `company_id`. |
| | Move Stage | DENY | DENY | **ALLOW (Limited)**| **ALLOW** | **ALLOW** | **ALLOW** | Requires `expectedVersion`; state machine must allow transition. |
| | Withdraw | **ALLOW (Self)** | DENY | DENY | **ALLOW** | **ALLOW** | **ALLOW** | Application must be in non-terminal state (REC-002). |
| | Reopen | DENY | DENY | DENY | **ALLOW** | **ALLOW** | **ALLOW** | Only from terminal `REJECTED` or `WITHDRAWN` within 30 days. |
| | Delete | DENY | DENY | DENY | DENY | DENY | DENY | Hard delete is **FORBIDDEN**; soft archive only (REC-001). |
| **Resume & Documents**| Download | **ALLOW (Self)** | **ALLOW (Assigned)**| **ALLOW** | **ALLOW** | **ALLOW** | **ALLOW** | Pre-signed S3/GCS URL with 15-minute expiration; virus scanned. |
| **Screening Criteria** | Read | DENY | DENY | **ALLOW** | **ALLOW** | **ALLOW** | **ALLOW** | Tenant-scoped read. |
| | Update | DENY | DENY | **ALLOW** | **ALLOW** | **ALLOW** | **ALLOW** | Increments criteria version; applies only to future submissions. |
| **Screening Result** | Submit | DENY | DENY | **ALLOW** | **ALLOW** | **ALLOW** | **ALLOW** | Application must be in `SCREENING` stage. |
| | Read | DENY | DENY | **ALLOW** | **ALLOW** | **ALLOW** | **ALLOW** | Candidate sees only high-level pass/fail milestone, no raw scores. |
| **Interview Schedule** | Create | DENY | DENY | **ALLOW** | **ALLOW** | **ALLOW** | **ALLOW** | Application must be in `INTERVIEWING` stage; no double-booking. |
| | Reschedule | DENY | DENY | **ALLOW** | **ALLOW** | **ALLOW** | **ALLOW** | Round must be `SCHEDULED` or `RESCHEDULED`. |
| | Cancel | DENY | DENY | **ALLOW** | **ALLOW** | **ALLOW** | **ALLOW** | Requires cancellation reason code. |
| **Scorecard Draft** | Save / Read | DENY | **ALLOW (Self)** | **ALLOW (Self)** | DENY | DENY | DENY | Stored in Redis/transient table; accessible only to assigning reviewer. |
| **Final Scorecard** | Submit | DENY | **ALLOW (Assigned)**| **ALLOW (Assigned)**| DENY | DENY | DENY | Locks interview round; becomes strictly immutable (REC-005). |
| | Read | DENY | **ALLOW (Post-Sub)**| **ALLOW** | **ALLOW** | **ALLOW** | **ALLOW** | Peer scorecards hidden from interviewers until their own is submitted. |
| **Hiring Decision** | Record | DENY | DENY | **ALLOW** | **ALLOW** | **ALLOW** | **ALLOW** | All required round scorecards must be submitted. |
| | Approve | DENY | DENY | DENY | DENY | **ALLOW** | **ALLOW** | **Two-Person Rule (REC-003):** Submitter cannot approve own decision. |
| | Override | DENY | DENY | DENY | DENY | **ALLOW (Owner)**| **ALLOW** | Requires mandatory executive justification string logged to audit. |
| **Offer Letter** | Draft / Create | DENY | DENY | DENY | **ALLOW** | **ALLOW** | **ALLOW** | Requisition salary boundary check enforced; decision must be APPROVED. |
| | Extend | DENY | DENY | DENY | **ALLOW** | **ALLOW** | **ALLOW** | Fires `recruitment.offer.extended.v1` notification. |
| | Accept / Decline | **ALLOW (Self)**| DENY | DENY | DENY | DENY | DENY | Candidate digital signature required on acceptance (REC-006). |
| **Pre-Hire Case** | Initiate | DENY | DENY | DENY | **ALLOW** | **ALLOW** | **ALLOW** | Offer must be `ACCEPTED`. |
| | Clear | DENY | DENY | DENY | DENY | **ALLOW** | **ALLOW** | Clears gate for candidate transition to `HIRED` (REC-007). |
| **Recruitment Tasks** | Dispatch | DENY | DENY | **ALLOW** | **ALLOW** | **ALLOW** | **ALLOW** | Target user must be active member of same company. |
| | Complete | DENY | **ALLOW (Assignee)**| **ALLOW (Assignee)**| **ALLOW** | **ALLOW** | **ALLOW** | Task assignee or delegating admin. |
| **Analytics & Reports** | Read | DENY | DENY | **ALLOW (Dept)** | **ALLOW** | **ALLOW** | **ALLOW** | Aggregated tenant metrics; PII anonymized. |
| | Export | DENY | DENY | DENY | DENY | **ALLOW** | **ALLOW** | Subject to export rate limit and enterprise subscription tier. |
| **Company Settings** | Update | DENY | DENY | DENY | DENY | **ALLOW** | **ALLOW** | Company branding, stage workflows, SLA thresholds. |
| **Security Audit Logs** | Read | DENY | DENY | DENY | DENY | **ALLOW (Admin)** | **ALLOW** | Read-only; exportable only by Super Admin or Company Owner. |

---

## 4. Resource-Level & Relationship-Based Authorization (ReBAC)

To eliminate **Broken Object-Level Authorization (BOLA / IDOR)**, having a corporate role (`ROLE_RECRUITER`) is necessary but never sufficient. Authorization must evaluate resource relationships:

```
[ Request: GET /api/v1/applications/{id} ]
                 |
                 v
   [ 1. Is User Authenticated? ] --(No)--> [ 401 Unauthorized ]
                 | (Yes)
                 v
   [ 2. Is Candidate Owner? ] -----(Yes)-> [ Return Sanitized DTO ]
                 | (No)
                 v
   [ 3. Has Staff Role? ] ---------(No)--> [ 403 Forbidden ]
                 | (Yes)
                 v
   [ 4. Does App.CompanyId == User.ActiveCompanyId? ] --(No)--> [ 403 Forbidden (Audit Logged) ]
                 | (Yes)
                 v
   [ 5. If Interviewer: Assigned to Round? ] -----------(No)--> [ 403 Forbidden ]
                 | (Yes)
                 v
        [ Access Granted ]
```

### Server-Side Enforcement Method
Downstream modules must enforce relationship checks at the service layer:
```java
@PreAuthorize("@recruitmentSecurity.canAccessApplication(principal, #applicationId, 'READ')")
public JobApplicationResponse getApplicationDetails(Long applicationId) { ... }
```

Where `recruitmentSecurity.canAccessApplication`:
1. If `principal.getId().equals(application.getUser().getId())` $\rightarrow$ Returns `true` (candidate self-access).
2. If `principal.hasRole('ADMIN')` $\rightarrow$ Returns `true` (system admin).
3. If `!application.getJob().getCompany().getId().equals(TenantContextHolder.getContext().getTenantId())` $\rightarrow$ Returns `false` (cross-tenant attempt).
4. If `principal.hasRole('INTERVIEWER')`: queries `interviewRepository.existsByApplicationIdAndInterviewerId(applicationId, principal.getId())`.

---

**Next Artifact:** `module-09-tenant-isolation-and-data-ownership.md`

