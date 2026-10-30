# HirrApp Module 09 — Module Dependency & Requirements Traceability

**Document Reference:** `docs/architecture/recruitment/module-09/module-09-module-dependency-and-requirements-traceability.md`  
**Module ID:** Module 09  
**Module Name:** Recruitment Security, Tenant Isolation & Data Integrity Architecture  
**Phase:** Phase 2 — Database, Security & Core Engine Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal Enterprise Architect & Quality Assurance Lead  

---

## 1. Traceability Architecture & Framework

This matrix establishes 100% bidirectional traceability connecting:
1. Foundational Business Decisions (`REC-001` through `REC-008`).
2. Security & Non-Functional Requirements (`REQ-SEC-001` through `REQ-SEC-005`).
3. Core Functional Requirements (`REQ-FUNC-001` through `REQ-FUNC-030`).
4. Module 09 Security Specifications.
5. Downstream Implementation Modules (Modules 10 through 36).
6. Downstream Verification & Acceptance Modules (Modules 37 through 45).

---

## 2. Security Decision & Requirement Traceability Matrix

| Requirement / Decision ID | Scope & Security Mandate | Module 09 Architectural Specification | Target Implementation Module | Target Verification Module | Acceptance Criteria |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **REC-001** | 90-Day Reapplication Cooldown | Distributed Redlock + DB cooldown query | Module 10 (Reliability) & Module 11 (Application Engine) | Module 37 (Security Test) | Simultaneous sub-second submissions rejected; 90-day window enforced. |
| **REC-002** | Candidate-Initiated Withdrawal | Non-terminal state constraint + auto-cancel rounds | Module 11 (Applications) & Module 14 (Interviews) | Module 37 (Workflow Test) | Candidate can withdraw; scheduled interviews auto-cancelled via outbox. |
| **REC-003** | Two-Person Hiring Decision Rule | Submitter cannot approve own recommendation | Module 17 (Hiring Decisions) | Module 37 (RBAC Test) | Submitter self-approval rejected with HTTP 403 Forbidden. |
| **REC-004** | Blind Screening & Candidate Masking | Dynamic Jackson serializer PII masking | Module 15 (Interviewer Portal) & Module 16 (Scorecards) | Module 37 (Privacy Test) | Candidate name/email/phone redacted from interviewer before scorecard submit. |
| **REC-005** | Immutable Scorecard Submission | Transition to SUBMITTED locks record | Module 16 (Evaluation Engine) | Module 37 (Integrity Test)| Post-submission edit rejected; corrections require admin override log. |
| **REC-006** | Formal Offer Expiration & Response | Monetary string precision + digital signature | Module 18 (Offer Engine) & Module 19 (Candidate Portal) | Module 37 (Offer Security) | Acceptance requires signature; expired offers reject candidate response. |
| **REC-007** | Pre-Hire Verification Gate | Application blocked from HIRED until cleared | Module 20 (Pre-Hire Verification) | Module 37 (Compliance Test)| Application cannot reach HIRED status without verified CLEARED case. |
| **REC-008** | Candidate Transparency Boundary | Sanitized DTO omitting internal notes/scores | Module 23 (Candidate Portal) | Module 37 (Privacy Test) | Raw scorecards and recruiter comments 100% excluded from candidate views. |
| **REQ-SEC-001** | Multi-Tenant Data Isolation | Enforce `company_id` on all tables & queries | Module 10 (Governance) & Module 09 (DDL) | Module 40 (Tenant Audit) | Cross-tenant queries return 404/403; zero data leakage across companies. |
| **REQ-SEC-002** | Anti-IDOR & BOLA Protection | Server-side resource ownership validation | Module 10 (Governance) & Modules 11–20 | Module 37 (Penetration Test)| Probing numeric IDs across tenants or candidates fails safely. |
| **REQ-SEC-003** | Blind Review PII Protection | Identity redacted from interviewers | Module 15 & 16 | Module 37 (Privacy Audit) | Zero candidate personal information exposed in interview workspace. |
| **REQ-SEC-004** | Compensation Confidentiality | Salary restricted to Owner, Admin & Candidate | Module 18 (Offer Management) | Module 37 (Security Test) | Interviewers and general recruiters cannot access offer salary figures. |
| **REQ-SEC-005** | Zero-Trust Inter-Service Auth | mTLS + 5-minute scoped RSA service tokens | Module 10 (Internal Security) & Module 26 | Module 37 (Distributed Sec) | Plaintext HTTP blocked; un-scoped inter-service calls rejected with 403. |
| **REQ-REL-001** | Zero Lost Updates (Optimistic Locking)| Mandatory `expectedVersion` check on moves | Module 10 (Reliability) & Module 11 | Module 38 (Concurrency Test)| Simultaneous updates return HTTP 409 Conflict with conflict payload. |
| **REQ-REL-002** | Exactly-Once Event Processing | Outbox pattern + `event_consumption_ledger` | Module 10 (Outbox Infrastructure) | Module 38 (Event Test) | Redelivered duplicate events skipped cleanly with zero side-effect duplication. |
| **REQ-REL-003** | Dual-Write Prevention | DB entity update & outbox insert in single TX | Module 10 (Outbox Engine) | Module 38 (Integrity Test)| Event publishing failure never leaves DB out-of-sync with message broker. |

---

## 3. Downstream Module Dependency Roadmap

```
[ MODULE 09: Security & Tenant Architecture ] (Current)
                       |
                       v
[ MODULE 10: Reliability, Integration & Governance ] (Next Module)
     - Implements TenantContextFilter whitelist extension
     - Fixes UserPrincipal authority flattener defect
     - Configures global SafeHttpLoggingFilter
     - Standardizes RFC 7807 problem details error handlers
                       |
                       v
[ IMPLEMENTATION MODULES 11 - 36 ]
     - Module 11: Recruiter Pipeline & Kanban Engine
     - Module 12: Screening Criteria & Rubric Engine
     - Module 13 & 14: Interview Scheduling & Calendar Sync
     - Module 15 & 16: Interviewer Workspace & Immutable Scorecards
     - Module 17: Hiring Manager Decisions & Two-Person Approvals
     - Module 18 & 19: Job Offers & Digital Signatures
     - Module 20: Pre-Hire Background Check Verification
     - Module 21: Recruitment Tasks & SLA Engine
     - Module 22: Analytics & Reporting
     - Module 23: Sanitized Candidate Self-Service Portal
                       |
                       v
[ VERIFICATION & COMPLIANCE MODULES 37 - 45 ]
     - Module 37: Automated Security & Penetration Testing
     - Module 38: Performance, Concurrency & Stress Testing
     - Module 40: Multi-Tenant Boundary & Data Leakage Audit
     - Module 45: Final Production Readiness Sign-Off
```

---

**Next Artifact:** `module-09-open-decisions-and-risk-register.md`

