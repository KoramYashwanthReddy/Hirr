# HirrApp Module 10 — End-to-End Workflow Reliability Matrix

**Document Reference:** `docs/architecture/recruitment/module-10/module-10-end-to-end-workflow-reliability-matrix.md`  
**Module ID:** Module 10  
**Module Name:** Recruitment Reliability, Integration & Implementation Governance  
**Phase:** Phase 2 — Database, Security & Core Engine Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal Software Architect & Technical Program Manager  

---

## 1. Scope & Workflow Reliability Principles

This matrix establishes the definitive reliability, consistency, and error-recovery contracts for all eighteen (18) primary recruitment workflows across the platform.

Each workflow specification defines the authoritative database boundary, failure recovery protocols, idempotency mechanisms, and frontend error states to ensure that no operation leaves the system in an ambiguous or inconsistent state.

---

## 2. Comprehensive Workflow Reliability Matrix

### Workflows 01 to 06: Ingestion, Lifecycle & Screening

| Workflow ID | Workflow Name | Owning Domain | Authoritative Data Source | Transaction Boundary | Failure Points & Recovery Strategy | Idempotency Key | Target Impl Module | Target Verif Module |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :---: | :---: |
| **WF-01** | **Candidate Registration & Auth** | Auth & Identity | PostgreSQL `users`, `refresh_tokens` | Local ACID TX | **Failure:** Duplicate email, Redis blacklist failure.<br/>**Recovery:** Rollback TX; return HTTP 409 Conflict. | User Email hash | Module 11 | Module 37 |
| **WF-02** | **Candidate Profile Update** | Candidate Management | PostgreSQL `candidate_profiles` | Local ACID TX | **Failure:** DB timeout, validation failure.<br/>**Recovery:** Rollback; profile edit does NOT mutate submitted application snapshots. | `User-ID` + timestamp | Module 18 | Module 37 |
| **WF-03** | **Job Application Submission** | Application Ingestion | PostgreSQL `job_applications`, `outbox_events` | Single ACID TX (App insert + Outbox insert) | **Failure:** DB lock timeout, S3 resume upload fail.<br/>**Recovery:** Rollback TX; delete orphan S3 resume; return HTTP 400. | `Idempotency-Key` (UUID) | Module 13 | Module 38 |
| **WF-04** | **Duplicate & Cooldown Detection** | Ingestion Policy | PostgreSQL `job_applications` | Read-only check in submission TX | **Failure:** Sub-second race condition.<br/>**Recovery:** Distributed Redis Redlock `hirr:lock:cooldown:{userId}:{jobId}` + DB unique constraint. | Composite `(user_id, job_id)` | Module 13 | Module 38 |
| **WF-05** | **Application Withdrawal** | Application Lifecycle | PostgreSQL `job_applications`, `outbox_events` | Local ACID TX | **Failure:** Application already in terminal state.<br/>**Recovery:** Reject with HTTP 400; if valid, emit `application.withdrawn` to auto-cancel pending interviews. | `Application-ID` + version | Module 14 | Module 37 |
| **WF-06** | **Screening Assessment Submission** | Screening & Rubrics | PostgreSQL `screening_assessments` | Local ACID TX | **Failure:** Rubric version mismatch.<br/>**Recovery:** Reject with 400; prompt recruiter to reload active criteria version. | `Application-ID` + criteriaVersion | Module 16 | Module 37 |

---

### Workflows 07 to 12: Pipeline, Interviews & Evaluation

| Workflow ID | Workflow Name | Owning Domain | Authoritative Data Source | Transaction Boundary | Failure Points & Recovery Strategy | Idempotency Key | Target Impl Module | Target Verif Module |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :---: | :---: |
| **WF-07** | **Recruiter Stage Move (Kanban)** | Pipeline Management | PostgreSQL `job_applications`, `outbox_events` | Local ACID TX (Update status + Outbox insert) | **Failure:** Concurrency conflict (`expectedVersion != currentVersion`).<br/>**Recovery:** Rollback TX; return HTTP 409 Conflict; snap Kanban card back in UI. | `Application-ID` + `expectedVersion` | Module 15 | Module 38 |
| **WF-08** | **Recruiter Application Assignment** | Recruitment Tasks | PostgreSQL `job_applications`, `recruitment_tasks` | Local ACID TX | **Failure:** Assigned recruiter not active member of tenant.<br/>**Recovery:** Reject with HTTP 403 Forbidden. | `Application-ID` + `recruiterId` | Module 17 | Module 37 |
| **WF-09** | **Interview Scheduling** | Interview Coordination | PostgreSQL `interviews`, `outbox_events` | Local ACID TX (Save interview + Outbox insert) | **Failure:** Interviewer double-booking; candidate stage not INTERVIEWING.<br/>**Recovery:** Rollback TX; return HTTP 400; prompt recruiter with alternate slots. | `Idempotency-Key` (UUID) | Module 20 | Module 38 |
| **WF-10** | **Calendar Sync & Link Generation** | Integration Worker | Google/Microsoft Graph API | Outbox consumer execution | **Failure:** Calendar API rate limit or outage.<br/>**Recovery:** Retry up to 5 times with jitter; mark interview as `LINK_PENDING`; provide manual link entry. | `Event-ID` in `consumer_inbox` | Module 21 | Module 38 |
| **WF-11** | **Scorecard Draft Auto-Save** | Evaluation Engine | Redis `hirr:interviewer:eval:{id}:draft` | Redis write (48h TTL) | **Failure:** Redis network partition.<br/>**Recovery:** Fail-open to client `localStorage`; retry sync when connection restored. | `Interview-ID` + `interviewerId` | Module 24 | Module 37 |
| **WF-12** | **Final Scorecard Submission** | Evaluation Engine | PostgreSQL `interview_evaluations` | Local ACID TX | **Failure:** Reviewer already submitted scorecard; unassigned reviewer.<br/>**Recovery:** Reject with HTTP 403; on success, lock scorecard immutably (REC-005). | `Interview-ID` + `interviewerId` | Module 25 | Module 37 |

---

### Workflows 13 to 18: Decisions, Offers, Pre-Hire & Analytics

| Workflow ID | Workflow Name | Owning Domain | Authoritative Data Source | Transaction Boundary | Failure Points & Recovery Strategy | Idempotency Key | Target Impl Module | Target Verif Module |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :---: | :---: |
| **WF-13** | **Hiring Decision Recording** | Collaboration Engine | PostgreSQL `hiring_decisions` | Local ACID TX | **Failure:** Pending interview rounds have missing scorecards.<br/>**Recovery:** Reject with HTTP 422 Unprocessable; list incomplete interview rounds. | `Application-ID` + version | Module 27 | Module 37 |
| **WF-14** | **Two-Person Decision Approval** | Collaboration Engine | PostgreSQL `hiring_decisions`, `outbox_events` | Local ACID TX | **Failure:** Submitter attempts self-approval (**REC-003 violation**).<br/>**Recovery:** Reject with HTTP 403 Forbidden; log security audit violation. | `Decision-ID` + `approverId` | Module 28 | Module 37 |
| **WF-15** | **Job Offer Generation & Delivery** | Offer Management | PostgreSQL `job_offers`, `outbox_events` | Local ACID TX | **Failure:** Base salary outside requisition compensation band.<br/>**Recovery:** Reject with HTTP 400; require explicit executive compensation override. | `Idempotency-Key` (UUID) | Module 30, 31 | Module 37 |
| **WF-16** | **Candidate Offer Acceptance** | Offer Management | PostgreSQL `job_offers`, `job_applications` | Local ACID TX | **Failure:** Offer expired; missing digital signature.<br/>**Recovery:** Reject with HTTP 400; if valid, transition offer to `ACCEPTED` and trigger pre-hire. | `Offer-ID` + candidate signature | Module 32, 33 | Module 37 |
| **WF-17** | **Pre-Hire Verification Gate** | Pre-Hire Subsystem | PostgreSQL `prehire_cases` | Local ACID TX | **Failure:** Background check failed or incomplete.<br/>**Recovery:** Application blocked from `HIRED` status until case marked `CLEARED` (REC-007). | `Offer-ID` + caseId | Module 34, 35 | Module 37 |
| **WF-18** | **Recruitment Funnel Analytics** | Analytics Subsystem | PostgreSQL Read-Replica / Aggregation Cache | Read-only query / Redis cache | **Failure:** Long-running query timeout.<br/>**Recovery:** Return cached 15-minute aggregation; never block operational ATS pipeline. | `Company-ID` + `dateRange` | Module 37, 38 | Module 39 |

---

**Next Artifact:** `module-10-distributed-consistency-and-recovery-strategy.md`

