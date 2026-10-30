# MODULE 02 — DECISION-TO-MODULE TRACEABILITY

**Platform:** HirrApp Enterprise Talent & Recruitment Platform  
**Document Code:** RECRUIT-DECISION-TRACE-02  
**Module:** Module 02 of 50 — Recruitment Decision Register & Business Rules Finalization  
**Phase:** Phase 1 — Recruitment Architecture, Requirements & Domain Foundation  
**Version:** 1.0.0-PROD-SPEC  
**Status:** ARCHITECTURE APPROVED & BUSINESS RULES FINALIZED  
**Author:** Principal Software Architect, Enterprise QA Lead  

---

## 1. Master Decision-to-Module Traceability Matrix

This matrix maps every recruitment business rule and decision finalized in Module 02 to its downstream implementation modules across the **fixed 50-module recruitment roadmap**, detailing affected architectural layers, dependencies, and required automated test suites.

| Decision ID | Decision Title | Downstream Owning Modules | Impacted Backend Services & DTOs | Impacted Database Entities & Migrations | Impacted API Endpoints | Impacted Frontend Views & JS Modules | Security & Tenant Controls | Required Test Verification Suites |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **REC-001** | Candidate Reapplication Cooldown (90 Days) | **Module 05** (Ingestion)<br/>**Module 06** (Idempotency)<br/>**Module 13** (Policy Engine)<br/>**Module 39** (Lifecycle Testing) | `JobApplicationServiceImpl.java`<br/>`JobApplicationSubmissionRequest.java`<br/>`CooldownValidator.java` | `job_applications`<br/>`companies.reapplication_cooldown_days`<br/>Index `idx_job_applications_cooldown` | `POST /api/applications/jobs/{id}/apply`<br/>`GET /api/jobs/{id}/application-status` | `/app/user/job-detail/job-detail.js`<br/>Candidate Apply Modal | Rate limit check; candidate identity verification | `JobApplicationLifecycleIntegrationTest`<br/>`ReapplicationCooldownUnitTest` |
| **REC-002** | Cap of 3 Active Applications per Company | **Module 05** (Ingestion)<br/>**Module 08** (RBAC)<br/>**Module 09** (Candidate Registry)<br/>**Module 15** (Talent Pool) | `JobApplicationServiceImpl.java`<br/>`CandidateProfileServiceImpl.java`<br/>`ActiveApplicationQuotaException` | Table `job_applications`<br/>Partial index on `(user_id, company_id)` | `POST /api/applications/jobs/{id}/apply`<br/>`GET /api/recruiter/candidates/{id}/summary` | Candidate Job Detail;<br/>Recruiter Candidate Profile (`candidate-profile.js`) | Scoped company tenancy check; prevent cross-tenant quota leak | `CandidateCompanyApplicationQuotaTest`<br/>`recruiter-candidate-discovery.test.mjs` |
| **REC-003** | Hierarchical Sub-Stage Pipeline Mapping | **Module 07** (Lifecycle Engine)<br/>**Module 10** (Stage Configuration)<br/>**Module 11** (Domain Foundation)<br/>**Module 14** (State Engine)<br/>**Module 44** (Analytics) | `RecruitmentPipelineServiceImpl.java`<br/>`RecruitmentStageDto.java`<br/>`PipelineStageMoveRequest.java` | Table `recruitment_stages.canonical_status`<br/>Table `job_applications.current_stage_id` | `GET /api/recruitment/pipeline/stages`<br/>`POST /api/recruitment/pipeline/stages`<br/>`POST /api/recruitment/pipeline/move` | Recruiter Kanban (`pipeline.html`, `pipeline.js`);<br/>Company Admin (`/app/company-admin/pipeline/`) | Company Admin role authorization for stage creation | `RecruitmentPipelineIntegrationTest`<br/>`module26-applicant-pipeline.test.mjs` |
| **REC-004** | Point-in-Time Application Snapshot | **Module 05** (Ingestion)<br/>**Module 09** (Candidate Registry)<br/>**Module 11** (Domain Foundation)<br/>**Module 33** (Data Governance)<br/>**Module 46** (Privacy/GDPR) | `JobApplicationServiceImpl.java`<br/>`CandidateApplicationSnapshotDto.java` | Table `job_applications.snapshot_json`<br/>`resume_document_id` | `GET /api/recruiter/applications/{id}/snapshot`<br/>`GET /api/applications/{id}/full-details` | Recruiter Application Details (`application-details.html`, `application-details.js`) | Immutability check; prevent profile edits from altering submitted snapshot | `ApplicationSnapshotImmutabilityTest`<br/>`ApplicationLedgerDataGovernanceTest` |
| **REC-005** | Strict Pre-Hire Gated HIRED Definition | **Module 07** (Lifecycle Engine)<br/>**Module 14** (State Engine)<br/>**Module 24** (Hiring Decisions)<br/>**Module 27** (Pre-Hire Verification)<br/>**Module 34** (Approvals)<br/>**Module 41** (Concurrency) | `RecruitmentHiringServiceImpl.java`<br/>`ConfirmHireCommand.java`<br/>`HiringCollaborationServiceImpl.java` | Table `job_applications.status`<br/>Table `job_postings.filled_positions`<br/>Table `recruitment_task_assignments` | `POST /api/recruitment/hiring/confirm-hire`<br/>Deprecate direct PUT in `HiringManagerController` | Recruiter Pipeline ("Finalize Hire" modal);<br/>Hiring Manager Decisions view | Pessimistic locking on requisition; requires `ROLE_COMPANY_OWNER` or delegated Lead Recruiter | `ConfirmHirePreconditionsIntegrationTest`<br/>`Module39AdvancedRecruitmentWorkflowIntegrationTest` |
| **REC-006** | Three-Tier Blind Scorecard Governance | **Module 08** (API Contracts)<br/>**Module 09** (Security & Tenant)<br/>**Module 20** (Interviews)<br/>**Module 23** (Scorecard Engine)<br/>**Module 28** (Blind Review)<br/>**Module 38** (Security Verification) | `InterviewerServiceImpl.java`<br/>`RecruitmentPipelineServiceImpl.java`<br/>`InterviewEvaluationResponse.java` | Table `interview_evaluations.status`<br/>Table `interview_evaluation_revisions` | `GET /api/interviewer/interviews/{id}/evaluations`<br/>`POST /api/interviewer/interviews/{id}/evaluations` | `/app/interviewer/evaluation-form/`;<br/>Recruiter Feedback View (`feedback.html`) | Strict candidate filter; blind review filter blocks peer access until author submits | `InterviewEvaluationSecurityTest`<br/>`BlindReviewEnforcementIntegrationTest` |
| **REC-007** | Relational JobOffer & Negotiation Model | **Module 03** (Database Schema)<br/>**Module 11** (Domain Foundation)<br/>**Module 25** (Offer Generation)<br/>**Module 26** (Negotiation & Delivery)<br/>**Module 36** (Compensation Structuring)<br/>**Module 39** (Offer Testing) | `JobOfferServiceImpl.java`<br/>`OfferCreateRequest.java`<br/>`CandidateCounterProposalRequest.java` | New tables: `job_offers`, `offer_terms`, `offer_negotiations` | `POST /api/recruitment/offers`<br/>`POST /api/recruitment/offers/{id}/counter`<br/>`POST /api/candidate/offers/{id}/accept` | New `/app/recruiter/offers/`;<br/>New Candidate Offer Portal (`/app/user/offers/`) | Encryption of compensation terms; candidate electronic signature verification | `JobOfferLifecycleIntegrationTest`<br/>`OfferNegotiationConcurrencyTest` |
| **REC-008** | Asynchronous Calendar Outbox Reconciliation | **Module 20** (Interview Planning)<br/>**Module 21** (Calendar Sync)<br/>**Module 29** (Outbox Engine)<br/>**Module 30** (Messaging/Idempotency)<br/>**Module 31** (Distributed Recovery)<br/>**Module 40** (Recovery Testing) | `InterviewServiceImpl.java`<br/>`CalendarSyncRelayService.java`<br/>`TransactionalOutboxService.java` | Table `interviews.sync_status`<br/>Table `transactional_outbox`<br/>Table `calendar_sync_audit` | `POST /api/interviews`<br/>`POST /api/interviews/{id}/retry-sync` | `/app/recruiter/interview-scheduling/` | Tenant-scoped OAuth token retrieval from secure vault | `CalendarSyncOutboxRecoveryTest`<br/>`TransactionalOutboxAndInboxReliabilityTest` |

---

## 2. Downstream Roadmap Module Dependencies

### Phase 1: Architecture, Requirements & Domain Foundation
* **Module 03 (Non-Destructive Repository, Database & Migration Audit):** 
  * Implements database schema inspection for `job_offers`, `offer_terms`, `interview_evaluation_revisions`, and `cooldown_days`.
  * Verifies partial indexes for duplicate checking (`idx_job_applications_active_dup`).
* **Module 04 (Recruitment Requirements Gap Analysis & Traceability Matrix):**
  * Synthesizes Module 01 and Module 02 baselines into granular engineering requirements for Phase 2.
* **Module 05 (Recruitment Domain Model, Service Boundaries & Data Ownership Architecture):**
  * Implements immutable application snapshot boundaries (REC-004) and 3-application per company quota (REC-002).
* **Module 06 (Application Idempotency, Concurrency & Reapplication Governance):**
  * Implements 90-day cooldown engine (REC-001) and durable submission ledgering.
* **Module 07 (Recruitment State Machines, Lifecycle & Transition Architecture):**
  * Codifies the 8 canonical application states and sub-stage mappings (REC-003, REC-005).
* **Module 08 (Recruitment API Contracts, Event Schemas & Frontend Integration Architecture):**
  * Standardizes REST contracts and WebSocket notification payloads.
* **Module 09 (Recruitment Security, Tenant Isolation & Data Integrity Architecture):**
  * Implements server-side tenant scoping and blind review security filters (REC-006).

### Phase 2: Candidate Screening, Pipelines & Talent Sourcing
* **Module 10 (Multi-Tenant Recruitment Pipeline & Stage Configuration):**
  * Delivers the Kanban board engine respecting sub-stage parent status mappings (REC-003).
* **Module 13 (Application Submission, Duplicate Detection & Reapplication Policy Engine):**
  * Deploys production cooldown validation and active duplicate prevention.
* **Module 14 (Application Lifecycle & State Transition Management Engine):**
  * Deploys the centralized transition engine and deprecates duplicate controller mutations.

### Phase 3: Interview Planning, Scheduling & Calendar Operations
* **Module 20 (Interview Planning, Interview Rounds & Interviewer Assignment):**
  * Implements multi-round sequencing and double-booking mutual exclusion (BR-INT-002).
* **Module 21 (Interview Scheduling, Availability & Conflict Detection):**
  * Integrates Google/Outlook calendar synchronization via transactional outbox (REC-008).

### Phase 4: Interview Evaluation, Structured Feedback & Scorecards
* **Module 23 (Interview Evaluation, Scorecards & Structured Feedback Engine):**
  * Deploys 1-5 competency scoring, draft autosaving, and evaluation revisions.
* **Module 28 (Blind Review Enforcement & Scorecard Confidentiality Safeguards):**
  * Implements database and API-level blind review locks (REC-006).

### Phase 5: Collaborative Hiring Decisions, Approvals, Offers & Pre-Hire
* **Module 24 (Hiring Decision, Approval Workflow & Decision Consistency Engine):**
  * Standardizes tiered executive approvals and override logging (REC-005).
* **Module 25 & 26 (Offer Generation, Delivery, Negotiation & Expiration Management):**
  * Builds the relational `job_offers` engine and counter-proposal workflow (REC-007).
* **Module 27 (Pre-Hire Verification, Onboarding Prerequisites & Final Hiring Confirmation):**
  * Implements the strict pre-hire verification gate before final `HIRED` transition (REC-005).

### Phase 6: Communications, Analytics, Privacy, Premium/Pro & Hardening
* **Module 41 (Recruitment Concurrency, Idempotency & Data-Integrity Testing):**
  * Validates optimistic locking, double-booking prevention, and headcount race conditions under simulated high concurrency.
* **Module 44 (End-to-End Recruitment Funnel & SLA Analytics):**
  * Computes conversion funnels, time-to-hire, and recruiter capacity metrics.
* **Module 46 (Candidate Privacy, Consent Governance & Regulatory Right-to-Erasure):**
  * Implements automated candidate anonymization preserving ledger counts.
* **Module 47 (Candidate & Recruiter Premium/Pro Entitlement Integration):**
  * Enforces recruitment-scoped entitlements via `@RequireEntitlement`.

---
*Traceability Matrix Approved for Phase 1 Architectural Sign-Off.*

