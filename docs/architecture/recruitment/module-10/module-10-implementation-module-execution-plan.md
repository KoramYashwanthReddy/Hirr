# HirrApp Module 10 — Canonical Implementation Execution Plan (Modules 11–45)

**Document Reference:** `docs/architecture/recruitment/module-10/module-10-implementation-module-execution-plan.md`  
**Module ID:** Module 10  
**Module Name:** Recruitment Reliability, Integration & Implementation Governance  
**Phase:** Phase 2 — Database, Security & Core Engine Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Technical Program Manager & Principal Enterprise Architect  

---

## 1. Execution Governance & Roadmap Boundaries

HirrApp is governed by a **fixed 50-module recruitment roadmap**. Modules 01 through 10 constitute the foundational requirements, audit, architecture, security, and reliability milestones.

**Substantial implementation begins in Module 11 and proceeds sequentially through Module 45.**

### Fundamental Boundary Rules
1. **Zero Scope Creep:** Each implementation module owns a strictly bounded work package. An implementation module must NOT silently implement downstream capabilities out of sequence.
2. **Reuse Before Re-implementing:** Every module must inspect and reuse existing code, entities, and services rather than creating duplicate controllers, repositories, or DTOs.
3. **Evidence-Based Completion:** A module is only complete when its unit tests pass, compilation succeeds, and a completion report with real exit codes and changed files is produced.

---

## 2. Master Phased Module Execution Roadmap (Modules 11–45)

```
+-----------------------------------------------------------------------------------+
| PHASE 2: DATABASE INTEGRITY, CORE ENGINE & TALENT PIPELINE (Modules 11 - 18)      |
| M11: Domain Foundation & DB Integrity | M12: Screening & Pipeline Configuration   |
| M13: Ingestion, Duplicate & Cooldown  | M14: Lifecycle & Transition Engine        |
| M15: Recruiter Kanban Board Engine    | M16: Screening Rubrics & Assessment       |
| M17: Recruiter Assignment & Tasks     | M18: Profile & Historical Snapshots       |
+-----------------------------------------------------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
| PHASE 3: INTERVIEW PLANNING, SCHEDULING & CALENDAR OPERATIONS (Modules 19 - 22)   |
| M19: Interview Planning & Sequencing  | M20: Interview Scheduling & Availability   |
| M21: Interviewer Workspace & Calendar | M22: Rescheduling & Self-Service Portal   |
+-----------------------------------------------------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
| PHASE 4: INTERVIEW EVALUATION, SCORECARDS & BLIND REVIEW (Modules 23 - 26)        |
| M23: Evaluation & Scorecard Engine    | M24: Autosave Drafts & Rubrics            |
| M25: Immutable Scorecard Finalization | M26: Blind Review & Confidentiality       |
+-----------------------------------------------------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
| PHASE 5: DECISIONS, OFFERS & PRE-HIRE VERIFICATION (Modules 27 - 36)              |
| M27: Hiring Decisions & Collaborative | M28: Two-Person Decision Approval         |
| M29: Executive Decision Override      | M30: Offer Generation & Compensation      |
| M31: Offer Delivery & Signatures      | M32: Offer Negotiation & Revisions        |
| M33: Offer Expiration State Engine    | M34: Pre-Hire Background Integration      |
| M35: Final Hiring Confirmation        | M36: Recruitment Tasks & SLA Tracking     |
+-----------------------------------------------------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
| PHASE 6: ANALYTICS, PRIVACY, OUTBOX & PRODUCTION ACCEPTANCE (Modules 37 - 45)     |
| M37: Recruitment Funnel Analytics     | M38: Source Conversion Intelligence       |
| M39: Recruiter Capacity Analytics     | M40: Candidate Privacy & GDPR Erasure     |
| M41: Entitlements & Quota Enforcement | M42: Transactional Outbox Event Dispatcher|
| M43: Consumer Deduplication & DLQ     | M44: End-to-End Security & Concurrency    |
| M45: Production Acceptance & Go-Live  |                                           |
+-----------------------------------------------------------------------------------+
```

---

## 3. Detailed Specifications for Modules 11–45

### Module 11: Recruitment Domain Foundation & Database Integrity Implementation
- **Purpose:** Establish the core PostgreSQL recruitment schema, relational constraints, foreign keys, and base domain entity mappings.
- **Scope Included:** Forward database migration `V91_1`; composite foreign keys `(application_id, company_id)`; non-destructive column backfills; `JobApplication` base JPA entity cleanup.
- **Scope Excluded:** Application submission endpoints (Module 13); interview scheduling (Module 20).
- **Upstream Dependencies:** Modules 01–10.
- **Acceptance Criteria:** `mvn test` compiles cleanly; PostgreSQL tables have strict `company_id` constraints; zero cross-tenant orphan rows.

### Module 12: Candidate Screening & Talent Pipeline Configuration
- **Purpose:** Build the multi-tenant pipeline stage configuration engine and job-level screening criteria setup.
- **Scope Included:** `ScreeningCriteria` entity; criteria versioning; stage configuration endpoints; `ScreeningWorkflowController`.
- **Scope Excluded:** Automated rubric scoring execution (Module 16).
- **Upstream Dependencies:** Module 11.
- **Acceptance Criteria:** Recruiter can configure custom sub-stages and mandatory knockout criteria for a job requisition.

### Module 13: Application Submission, Duplicate Detection & Reapplication Policy Engine
- **Purpose:** Implement candidate application submission with 90-day cooldown enforcement (REC-001) and durable idempotency.
- **Scope Included:** `POST /api/v1/applications/jobs/{id}/apply`; Redlock distributed locking on `(userId, jobId)`; idempotency check via `IdempotencyService`.
- **Scope Excluded:** Post-submission stage transitions (Module 14).
- **Upstream Dependencies:** Module 11, 12.
- **Acceptance Criteria:** Rapid concurrent submissions for the same job produce exactly one application; reapplication within 90 days returns HTTP 429/400.

### Module 14: Application Lifecycle & State Transition Management Engine
- **Purpose:** Deploy the centralized application state transition engine, enforcing valid state machine rules (Module 07).
- **Scope Included:** `ApplicationStateEngineService`; transition validator; audit history recording in `job_application_status_history`.
- **Scope Excluded:** Drag-and-drop frontend Kanban UI (Module 15).
- **Upstream Dependencies:** Module 13.
- **Acceptance Criteria:** Invalid transitions (e.g. `WITHDRAWN` $\rightarrow$ `INTERVIEWING`) rejected with HTTP 400; all successful transitions emit outbox events.

### Module 15: Recruiter Pipeline & Kanban Board Integration
- **Purpose:** Connect the frontend Recruiter Kanban workspace to the backend lifecycle engine with optimistic locking.
- **Scope Included:** `POST /api/v1/applications/pipeline/move`; `expectedVersion` concurrency check; frontend card drag-and-drop error handling (`pipeline.js`).
- **Scope Excluded:** Interview scheduling from Kanban (Module 20).
- **Upstream Dependencies:** Module 14.
- **Acceptance Criteria:** Moving a candidate card updates backend state; simultaneous move by another recruiter returns HTTP 409 and snaps card back.

### Module 16: Screening Rubrics, Criteria Versioning & Assessment Workflow
- **Purpose:** Implement screening assessment execution, automated knockout question evaluation, and recruiter screening queue.
- **Scope Included:** `ScreeningAssessment` submission; percentage score calculation; elimination of static mock arrays in `screening.api.js`.
- **Scope Excluded:** Live interview evaluations (Module 23).
- **Upstream Dependencies:** Module 12, 14.
- **Acceptance Criteria:** Screening queue dynamically reflects applicants; submitting assessment advances application to `SCREENING_PASSED` or `SCREENING_FAILED`.

### Module 17: Recruiter Application Assignment & Task Orchestration
- **Purpose:** Implement recruiter assignment and automated task generation with SLA tracking.
- **Scope Included:** `POST /api/v1/applications/{id}/assign`; `RecruitmentTask` dispatch; due-date alerting.
- **Scope Excluded:** Interviewer scheduling tasks (Module 20).
- **Upstream Dependencies:** Module 14, 15.
- **Acceptance Criteria:** Recruiter assignment logs to history; assigned recruiter appears on candidate card; task appears in recruiter topbar.

### Module 18: Candidate Profile & Historical Application Snapshot Engine
- **Purpose:** Implement immutable point-in-time application snapshots (REC-004) and pre-signed resume download.
- **Scope Included:** `application_snapshot_json`; pre-signed S3/GCS download URLs with 15-minute expiration; virus scanning hooks.
- **Scope Excluded:** Master candidate user profile updates.
- **Upstream Dependencies:** Module 13.
- **Acceptance Criteria:** Candidate editing profile post-submission does NOT alter the snapshot stored on the recruiter's application view.

### Module 19: Interview Planning, Stage Configuration & Round Sequencing
- **Purpose:** Define interview rounds (`TECHNICAL_ROUND_1`, `SYSTEM_DESIGN`, `BEHAVIORAL`) and multi-reviewer requirements per job requisition.
- **Scope Included:** Requisition interview plans; mandatory scorecard rubric definitions.
- **Scope Excluded:** Calendar slot booking (Module 20).
- **Upstream Dependencies:** Module 14.
- **Acceptance Criteria:** Job requisition defines sequential rounds; candidate cannot advance to Round 2 without Round 1 completion.

### Module 20: Interview Scheduling, Availability & Calendar Sync Operations
- **Purpose:** Build interview scheduling engine with interviewer availability conflict checking.
- **Scope Included:** `POST /api/v1/interviews`; Redlock on interviewer time slots; outbox event `recruitment.interview.scheduled.v1`.
- **Scope Excluded:** Real-time Google/Microsoft OAuth integration (Module 21).
- **Upstream Dependencies:** Module 19.
- **Acceptance Criteria:** Scheduling round checks interviewer calendar; double-booking rejected with HTTP 400.

### Module 21: Interviewer Workspace, Calendar Operations & Conflict Resolution
- **Purpose:** Implement Interviewer Dashboard (`/app/interviewer/`) and external Google Meet / Microsoft Teams meeting link generation.
- **Scope Included:** External calendar sync workers; automated meeting URL creation; interview details view.
- **Scope Excluded:** Scorecard submission (Module 23).
- **Upstream Dependencies:** Module 20.
- **Acceptance Criteria:** Interviewer dashboard displays scheduled rounds; meeting links accessible with one click.

### Module 22: Interview Rescheduling, Cancellation & Candidate Self-Service Scheduling
- **Purpose:** Support interview rescheduling workflows with audit reasons and candidate cancellation requests.
- **Scope Included:** `POST /api/v1/interviews/{id}/reschedule`; `POST /api/v1/interviews/{id}/cancel`; outbox notifications.
- **Scope Excluded:** Scorecards.
- **Upstream Dependencies:** Module 20, 21.
- **Acceptance Criteria:** Rescheduled round updates calendar; cancelled round frees interviewer time slots.

### Module 23: Interview Evaluation, Structured Feedback & Scorecards Engine
- **Purpose:** Build the interview evaluation engine supporting 1-to-5 competency ratings, qualitative feedback, and recommendations.
- **Scope Included:** `InterviewEvaluation` entity; competency rubrics; scorecard submission endpoint.
- **Scope Excluded:** Autosave drafts (Module 24); blind review masking (Module 26).
- **Upstream Dependencies:** Module 20.
- **Acceptance Criteria:** Interviewer can submit evaluation; submission transitions interview round to `COMPLETED`.

### Module 24: Draft Scorecard Autosave & Competency Rubrics
- **Purpose:** Provide high-speed debounced draft autosaving in Redis to prevent data loss during live interviews.
- **Scope Included:** `PUT /api/v1/interviewer/evaluations/{id}/draft`; Redis TTL 48h; frontend autosave loop (`evaluation-form.js`).
- **Scope Excluded:** Final submission.
- **Upstream Dependencies:** Module 23.
- **Acceptance Criteria:** Interviewer typing feedback auto-saves to Redis every 3s; page reload restores draft seamlessly.

### Module 25: Immutable Scorecard Finalization & Multi-Reviewer Calibration
- **Purpose:** Enforce scorecard immutability (REC-005) upon submission and multi-reviewer scorecard aggregation.
- **Scope Included:** Scorecard lock; formal administrative override audit trail; consensus scoring calculations.
- **Scope Excluded:** Hiring manager decision (Module 27).
- **Upstream Dependencies:** Module 23, 24.
- **Acceptance Criteria:** Scorecard cannot be edited after final submit; admin override requires mandatory justification string.

### Module 26: Blind Review Enforcement & Scorecard Confidentiality Safeguards
- **Purpose:** Enforce blind review masking (REC-004) and peer scorecard confidentiality.
- **Scope Included:** Jackson dynamic PII filter for interviewers; peer scorecard hiding until user's own scorecard is submitted.
- **Scope Excluded:** Candidate portal.
- **Upstream Dependencies:** Module 23, 25.
- **Acceptance Criteria:** Interviewer cannot see candidate name/photo before submitting feedback; cannot see peer scores until submitted.

### Module 27: Collaborative Hiring Decisions & Recommendation Engine
- **Purpose:** Implement hiring manager decision recording (`PROCEED_TO_OFFER`, `REJECT`, `PUT_ON_HOLD`).
- **Scope Included:** `HiringDecision` entity; prerequisite check (all scorecards completed); refactoring legacy direct setter in `HiringManagerController`.
- **Scope Excluded:** Two-person approval (Module 28).
- **Upstream Dependencies:** Module 25.
- **Acceptance Criteria:** Hiring decision cannot be recorded if required interview rounds lack scorecards; direct setter mutation completely eliminated.

### Module 28: Multi-Level Decision Approval Workflow & Two-Person Verification
- **Purpose:** Implement the two-person decision approval gate (REC-003) for corporate governance.
- **Scope Included:** `POST /api/v1/recruitment/decisions/{id}/approve`; validation preventing submitter from approving own decision.
- **Scope Excluded:** Executive override (Module 29).
- **Upstream Dependencies:** Module 27.
- **Acceptance Criteria:** Submitter self-approval rejected with HTTP 403; approval transitions decision to `APPROVED`, unlocking offer creation.

### Module 29: Executive Decision Override & Audit Justification Ledger
- **Purpose:** Allow authorized Company Owners/Admins to override hiring decisions with mandatory compliance logging.
- **Scope Included:** `POST /api/v1/recruitment/decisions/{id}/override`; structured audit log in `audit_events`.
- **Scope Excluded:** Offer creation.
- **Upstream Dependencies:** Module 28.
- **Acceptance Criteria:** Non-admin override rejected; successful override emits `recruitment.decision.overridden` event with reason.

### Module 30: Offer Generation, Compensation Bands & Template Management
- **Purpose:** Implement formal offer drafting with compensation requisition boundary checks and template rendering.
- **Scope Included:** `JobOffer` entity; string `BigDecimal` monetary precision; salary range validation; removal of mock catch blocks in `offers.api.js`.
- **Scope Excluded:** Candidate offer acceptance (Module 31).
- **Upstream Dependencies:** Module 28.
- **Acceptance Criteria:** Salary outside job requisition range rejected; draft offer generated with unique offer number.

### Module 31: Formal Offer Delivery, Digital Signatures & Candidate Portal
- **Purpose:** Deliver formal job offers to candidates with electronic signature capture (REC-006).
- **Scope Included:** `POST /api/v1/offers/{id}/extend`; candidate offer view modal; digital signature SVG/hash storage.
- **Scope Excluded:** Counter-negotiations (Module 32).
- **Upstream Dependencies:** Module 30.
- **Acceptance Criteria:** Candidate receives offer notification; candidate can review salary breakdown and sign electronically.

### Module 32: Offer Negotiation, Counter-Proposals & Revision Versioning
- **Purpose:** Manage candidate counter-proposals and structured offer revisions.
- **Scope Included:** Counter-offer requests; revised offer drafting; previous offer archiving.
- **Scope Excluded:** Pre-hire background checks (Module 34).
- **Upstream Dependencies:** Module 31.
- **Acceptance Criteria:** Counter-proposal creates formal negotiation record; revised offer increments version number.

### Module 33: Offer Expiration, Cancellation & Acceptance State Engine
- **Purpose:** Enforce offer expiration cron tasks and handle candidate acceptance/decline state transitions.
- **Scope Included:** Scheduled expiration poller; offer decline reason tracking; acceptance state transition.
- **Scope Excluded:** Pre-hire verification.
- **Upstream Dependencies:** Module 31, 32.
- **Acceptance Criteria:** Offer expires automatically at 23:59:59 UTC on expiry date; accepted offer triggers pre-hire workflow.

### Module 34: Pre-Hire Verification, Background Check Integration & Onboarding Prerequisites
- **Purpose:** Deploy the pre-hire verification gate (REC-007) and background check integration.
- **Scope Included:** `PreHireCase` entity; criminal/degree/employment check tracking; vendor webhook integration.
- **Scope Excluded:** Final hire confirmation (Module 35).
- **Upstream Dependencies:** Module 33.
- **Acceptance Criteria:** Candidate cannot be transitioned to `HIRED` while pre-hire case is `PENDING` or `ADVERSE_ACTION`.

### Module 35: Final Hiring Confirmation, Requisition Closure & Headcount Depletion
- **Purpose:** Execute the final `HIRED` state transition and decrement requisition headcount.
- **Scope Included:** `HIRED` status update; job requisition auto-closure when remaining headcount reaches 0; onboarding handoff.
- **Scope Excluded:** Analytics.
- **Upstream Dependencies:** Module 34.
- **Acceptance Criteria:** Application transitions to `HIRED`; job headcount decremented atomically; hiring event broadcast.

### Module 36: Recruitment Tasks, SLA Tracking & Action Item Dispatcher
- **Purpose:** Consolidate task assignments, SLA bottleneck calculations, and overdue reminders across the recruitment lifecycle.
- **Scope Included:** Recruitment task dashboard; SLA countdown badges; automated overdue notifications.
- **Scope Excluded:** Core lifecycle state mutations.
- **Upstream Dependencies:** Modules 11–35.
- **Acceptance Criteria:** Tasks automatically resolve upon workflow action (e.g. submitting scorecard completes review task).

### Modules 37–45: Verification, Analytics, Privacy & Production Readiness
- **Module 37: End-to-End Recruitment Funnel & SLA Analytics:** Conversion metrics, time-to-hire, funnel bottleneck reports.
- **Module 38: Candidate Source & Channel Conversion Intelligence:** ROI per talent channel (LinkedIn, Direct, Referral).
- **Module 39: Recruiter Capacity & Interviewer Workload Analytics:** Reviewer load balancing and SLA tracking.
- **Module 40: Candidate Privacy, Consent Governance & Regulatory Right-to-Erasure:** GDPR Article 17 automated erasure engine.
- **Module 41: Recruitment Premium/Pro Entitlement Integration & Quota Enforcement:** Tiered feature gating via `@RequireEntitlement`.
- **Module 42: Transactional Outbox Event Dispatcher & Message Bus Integration:** High-throughput outbox worker and Kafka publisher.
- **Module 43: Consumer Idempotency, Deduplication Ledger & DLQ Infrastructure:** Dead-letter queue and administrative replay tooling.
- **Module 44: End-to-End Integration, Security & Concurrency Verification:** Multi-threaded stress testing, penetration audits, and race-condition checks.
- **Module 45: Production Acceptance, Performance Certification & Go-Live Readiness:** Formal production sign-off and deployment readiness certification.

---

**Next Artifact:** `module-10-cross-layer-integration-governance.md`

