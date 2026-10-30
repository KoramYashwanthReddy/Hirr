# HirrApp Module 08 — Requirement-to-API Traceability Matrix

**Document Reference:** `docs/architecture/recruitment/module-08/module-08-requirement-to-api-traceability-matrix.md`  
**Module ID:** Module 08  
**Module Name:** Recruitment API Contracts, Event Schemas & Frontend Integration Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal API Architect & Systems Integration Lead  

---

## 1. Traceability Architecture & Coverage Summary

This matrix establishes 100% bidirectional traceability between the finalized recruitment requirements (`REQ-FUNC-001`..`030`, `REQ-PERF-*`, `REQ-REL-*`, `REQ-SEC-*`), the canonical REST API catalog, the event schema catalog, frontend user workspaces, and downstream implementation modules.

**Coverage Verification:**
- Total Requirements: 45
- Total Mapped API Operations: 26
- Total Mapped Event Schemas: 16
- Orphaned Requirements: **0 (Zero)**

---

## 2. Functional Requirements Traceability Matrix (`REQ-FUNC-001`..`030`)

| Req ID | Requirement Summary | Canonical API Operation | HTTP Route | Event Contract | Frontend Consumer | Impl Module |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **REQ-FUNC-001** | Candidate application submission | `OP-APP-01` | `POST /api/v1/applications/jobs/{id}/apply` | `recruitment.application.submitted.v1` | Candidate Job View (`/app/jobs/`) | Module 09 |
| **REQ-FUNC-002** | Reapplication cooldown enforcement | `OP-APP-01` | `POST /api/v1/applications/jobs/{id}/apply` | None (Checked pre-submit) | Candidate Job View (`/app/jobs/`) | Module 09 |
| **REQ-FUNC-003** | Candidate application withdrawal | `OP-APP-02` | `POST /api/v1/applications/{id}/withdraw` | `recruitment.application.withdrawn.v1` | Candidate Dashboard (`/app/user/`) | Module 10 |
| **REQ-FUNC-004** | Kanban pipeline stage transition | `OP-APP-03` | `POST /api/v1/applications/pipeline/move` | `recruitment.application.stage_changed.v1` | Recruiter Kanban (`/app/recruiter/pipeline/`) | Module 10 |
| **REQ-FUNC-005** | Optimistic locking on stage move | `OP-APP-03` | `POST /api/v1/applications/pipeline/move` | None (Error 409 on fail) | Recruiter Kanban (`/app/recruiter/pipeline/`) | Module 10 |
| **REQ-FUNC-006** | Recruiter application assignment | `OP-APP-04` | `POST /api/v1/applications/{id}/assign` | `recruitment.application.stage_changed.v1` | Recruiter Details (`/app/recruiter/`) | Module 11 |
| **REQ-FUNC-007** | Job screening criteria configuration | `OP-SCR-01` | `POST /api/v1/recruitment/screening/jobs/{id}/criteria` | `recruitment.screening.criteria_updated.v1` | Screening Setup (`/app/recruiter/screening/`) | Module 12 |
| **REQ-FUNC-008** | Screening candidate queue retrieval | `OP-SCR-02` | `GET /api/v1/recruitment/screening/queue` | None (Read Query) | Screening Queue (`/app/recruiter/screening/`) | Module 12 |
| **REQ-FUNC-009** | Screening assessment submission | `OP-SCR-03` | `POST /api/v1/recruitment/screening/assessments` | `recruitment.screening.assessment_completed.v1`| Screening Modal (`/app/recruiter/screening/`) | Module 12 |
| **REQ-FUNC-010** | Multi-round interview scheduling | `OP-INT-01` | `POST /api/v1/interviews` | `recruitment.interview.scheduled.v1` | Scheduling Modal (`/app/recruiter/calendar/`) | Module 13 |
| **REQ-FUNC-011** | Calendar integration & link gen | `OP-INT-01` | `POST /api/v1/interviews` | `recruitment.interview.scheduled.v1` | Scheduling Modal (`/app/recruiter/calendar/`) | Module 13 |
| **REQ-FUNC-012** | Interview rescheduling workflow | `OP-INT-02` | `POST /api/v1/interviews/{id}/reschedule` | `recruitment.interview.rescheduled.v1` | Recruiter Calendar (`/app/recruiter/calendar/`) | Module 14 |
| **REQ-FUNC-013** | Interview cancellation with reason | `OP-INT-03` | `POST /api/v1/interviews/{id}/cancel` | `recruitment.interview.cancelled.v1` | Recruiter Details (`/app/recruiter/`) | Module 14 |
| **REQ-FUNC-014** | Interviewer round assignment list | `OP-INT-04` | `GET /api/v1/interviewer/interviews` | None (Read Query) | Interviewer Dashboard (`/app/interviewer/`) | Module 15 |
| **REQ-FUNC-015** | Scorecard draft auto-save | `OP-EVAL-01` | `PUT /api/v1/interviewer/evaluations/{id}/draft`| None (Transient storage) | Evaluation Form (`/app/interviewer/`) | Module 16 |
| **REQ-FUNC-016** | Interview scorecard submission | `OP-EVAL-02` | `POST /api/v1/interviews/{id}/evaluations` | `recruitment.evaluation.scorecard_submitted.v1`| Evaluation Form (`/app/interviewer/`) | Module 16 |
| **REQ-FUNC-017** | Hiring manager decision recording | `OP-DEC-01` | `POST /api/v1/recruitment/decisions` | `recruitment.decision.recorded.v1` | Hiring Manager App (`/app/hiring-manager/`) | Module 17 |
| **REQ-FUNC-018** | Two-person decision approval | `OP-DEC-02` | `POST /api/v1/recruitment/decisions/{id}/approve` | `recruitment.decision.approved.v1` | Admin Queue (`/app/admin/decisions/`) | Module 17 |
| **REQ-FUNC-019** | Offer generation & compensation | `OP-OFF-01` | `POST /api/v1/offers` | `recruitment.offer.drafted.v1` | Recruiter Offers (`/app/recruiter/offers/`) | Module 18 |
| **REQ-FUNC-020** | Requisition salary boundary check | `OP-OFF-01` | `POST /api/v1/offers` | None (Validation rule) | Recruiter Offers (`/app/recruiter/offers/`) | Module 18 |
| **REQ-FUNC-021** | Formal offer extension to candidate| `OP-OFF-02` | `POST /api/v1/offers/{id}/extend` | `recruitment.offer.extended.v1` | Offer Details (`/app/recruiter/offer-details/`)| Module 18 |
| **REQ-FUNC-022** | Candidate offer accept / decline | `OP-OFF-03` | `POST /api/v1/candidate/offers/{id}/respond` | `recruitment.offer.accepted.v1` | Candidate Offer View (`/app/user/offers/`) | Module 19 |
| **REQ-FUNC-023** | Pre-hire verification case creation | `OP-PRE-01` | `POST /api/v1/prehire/cases` | None (Subsystem init) | Pre-Hire Manager (`/app/recruiter/prehire/`) | Module 20 |
| **REQ-FUNC-024** | Pre-hire check clearing & hire | `OP-PRE-02` | `POST /api/v1/prehire/cases/{id}/clear` | `recruitment.application.stage_changed.v1` | Pre-Hire Manager (`/app/recruiter/prehire/`) | Module 20 |
| **REQ-FUNC-025** | Recruitment task dispatch & SLA | `OP-TSK-01` | `POST /api/v1/recruitment/tasks/assign` | None (Task init) | Recruiter Tasks (`/app/recruiter/tasks/`) | Module 21 |
| **REQ-FUNC-026** | Task completion tracking | `OP-TSK-02` | `PATCH /api/v1/recruitment/tasks/{id}/status` | None (Task update) | Topbar Task Widget (`/app/recruiter/topbar/`) | Module 21 |
| **REQ-FUNC-027** | Pipeline funnel conversion metrics | `OP-ANL-01` | `GET /api/v1/analytics/recruitment/funnel` | None (Read Aggregation) | Analytics Dashboard (`/app/recruiter/analytics`)| Module 22 |
| **REQ-FUNC-028** | Time-to-hire & SLA bottleneck calc| `OP-ANL-02` | `GET /api/v1/analytics/recruitment/sla-bottlenecks`| None (Read Aggregation) | HM Dashboard (`/app/hiring-manager/`) | Module 22 |
| **REQ-FUNC-029** | Sanitized candidate history list | `OP-CND-01` | `GET /api/v1/candidate/applications` | None (Sanitized Read) | Candidate Portal (`/app/user/my-apps.html`) | Module 23 |
| **REQ-FUNC-030** | Candidate application status detail| `OP-CND-02` | `GET /api/v1/candidate/applications/{id}` | None (Sanitized Read) | Status Tracker (`/app/user/status.html`) | Module 23 |

---

## 3. Non-Functional Requirements Traceability Matrix

### 3.1 Performance & SLA Requirements
| Req ID | Requirement | Architectural Enforcement & Contract SLA |
| :--- | :--- | :--- |
| **REQ-PERF-001** | Kanban board load time < 800ms (P95) | `OP-APP-03` uses paginated queries and indexed `(job_id, status)` columns. |
| **REQ-PERF-002** | Candidate search latency < 300ms | Elastic/PostgreSQL trigram indexes on applicant name and skills. |
| **REQ-PERF-003** | Stage move latency < 200ms | Single ACID write to entity + outbox insert, decoupled from async notifications. |
| **REQ-PERF-004** | Draft auto-save latency < 150ms | Debounced `PUT` storing draft state in fast Redis / JSONB cache. |
| **REQ-PERF-005** | High-concurrency event publishing | Outbox worker batched poller (`FOR UPDATE SKIP LOCKED`) publishing up to 5,000 evt/s. |

### 3.2 Reliability & Fault Tolerance Requirements
| Req ID | Requirement | Architectural Enforcement & Contract SLA |
| :--- | :--- | :--- |
| **REQ-REL-001** | Zero lost updates during concurrent edits | Strict optimistic locking via `expectedVersion` returning HTTP 409 Conflict. |
| **REQ-REL-002** | Exactly-once business side effects | At-least-once outbox publishing + consumer idempotency ledger table. |
| **REQ-REL-003** | Zero dual-write data corruption | Business entity update and outbox insertion executed in identical ACID transaction. |
| **REQ-REL-004** | Safe handling of out-of-order events | Version gating buffer in consumers rejecting or buffering `entityVersion > local.version + 1`. |
| **REQ-REL-005** | Dead-letter queue & automatic recovery | Max 5 retries with exponential backoff and jitter, routing to DLQ with admin replay API. |

### 3.3 Security & Multi-Tenancy Requirements
| Req ID | Requirement | Architectural Enforcement & Contract SLA |
| :--- | :--- | :--- |
| **REQ-SEC-001** | Multi-tenant isolation | `CompanyAccessPolicyService` verifies `company_id` matches JWT claims on every query. |
| **REQ-SEC-002** | Anti-IDOR protection | Explicit resource ownership assertion preventing cross-tenant or cross-candidate probing. |
| **REQ-SEC-003** | Blind review data masking | Dynamic Jackson serializers masking candidate PII and demographics before scorecard submission. |
| **REQ-SEC-004** | Compensation data protection | Salary amounts restricted to `ROLE_HIRING_MANAGER`, `ROLE_COMPANY_ADMIN`, and offer candidate. |
| **REQ-SEC-005** | Service-to-service authentication | Internal microservice calls secured with mutual TLS (mTLS) and scoped 5-minute RSA JWTs. |

---

**Next Artifact:** `module-08-open-decisions-and-risk-register.md`

