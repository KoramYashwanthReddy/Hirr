# HirrApp — Module 05 Deliverable B: Domain Data Ownership Matrix

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 05 — Recruitment Domain Model, Service Boundaries & Data Ownership Architecture
- **Deliverable:** Deliverable B — Domain Data Ownership Matrix
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Roles:** Principal Software Architect, Enterprise Data Architect, Database Security Lead
- **Status:** APPROVED / CANONICAL DATA GOVERNANCE BASELINE

### Executive Overview
This document establishes the single source of truth and authoritative data ownership boundaries for every business record in the HirrApp recruitment ecosystem. In accordance with Enterprise Domain-Driven Design (DDD), shared multi-master updates are completely eliminated: **every record has exactly one authoritative owning domain responsible for validating invariants and performing state mutations.**

---

## 2. Canonical Domain Data Ownership Matrix

| Business Record | Authoritative Owning Domain | Existing Implementation | Permitted Writers | Permitted Readers | Source of Truth | Consistency Mechanism |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Candidate Identity** | `identity` | `users` table, `User.java` | Identity Service | All authenticated domains | PostgreSQL `users` | Local ACID |
| **Candidate Profile** | `candidate` | `candidate_profiles`, `CandidateProfile.java` | Candidate Owner | Recruiters, Hiring Managers | PostgreSQL `candidate_profiles` | Local ACID |
| **Resume Metadata** | `candidate` | `candidate_resumes` | Candidate Owner | Recruiters, Interviewers | PostgreSQL `candidate_resumes` | Local ACID / S3 ref |
| **Job Application** | `application` | `job_applications`, `JobApplication.java` | Candidate (create), Recruiter (assign) | Candidate, Recruiter, Hiring Manager | PostgreSQL `job_applications` | Local ACID / Optimistic Lock |
| **Application Status** | `application` | `job_applications.status` | `RecruitmentWorkflowService` ONLY | All hiring team, Candidate | PostgreSQL `job_applications.status` | Single-Writer State Machine |
| **Pipeline Configuration**| `application` | `recruitment_stages`, `RecruitmentStage.java` | Company Admin | Recruiters, Hiring Managers | PostgreSQL `recruitment_stages` | Local ACID |
| **Stage Transition History**| `application` | `job_application_status_history` | `RecruitmentWorkflowService` | Auditing, Analytics | PostgreSQL `job_application_status_history` | Append-Only Event Stream |
| **Screening Criteria** | `recruitment` | `job_screening_criteria` (`V88_1`) | Recruiter, Company Admin | Hiring Team | PostgreSQL `job_screening_criteria` | Versioned Entity Snapshot |
| **Screening Result** | `recruitment` | `candidate_evaluations` / Rubric assessments | Assigned Reviewers | Recruiter, Hiring Manager | PostgreSQL `candidate_evaluations` | Local ACID / Rubric Hash |
| **Interview Plan & Rounds**| `interview` | `interviews.round_type` | Recruiter | Interviewers, Hiring Manager | PostgreSQL `interviews` | Local ACID |
| **Interview Record & Slots**| `interview` | `interviews`, `Interview.java` | Recruiter | Assigned Interviewers, Candidate | PostgreSQL `interviews` | Local ACID / Unique Slot Lock |
| **Scorecard / Evaluation**| `interview` | `interview_evaluations` | Assigned Evaluator ONLY | Hiring Committee (post-submit) | PostgreSQL `interview_evaluations` | Immutable Lock (`is_locked`) |
| **Hiring Decision** | `recruitment` | `hiring_decisions` (`V88_1`) | Hiring Committee Approvers | Executive Leadership, Recruiter | PostgreSQL `hiring_decisions` | Multi-Signer Consensus |
| **Job Offer Package** | `offer` *(NEW)* | Missing (`V91_1` Target) | Recruiter, Comp Approver | Candidate, Recruiter, Approver | PostgreSQL `job_offers` | Versioned State Machine |
| **Candidate Offer Response**| `offer` *(NEW)* | Missing (`V91_1` Target) | Candidate ONLY | Recruiter, Hiring Manager | PostgreSQL `job_offers.candidate_action` | Digital Signature / Timestamp |
| **Pre-Hire Verification** | `prehire` *(NEW)* | Missing (Target) | Compliance / Verification Admin | Recruiter, HR Lead | PostgreSQL `pre_hire_verifications` | External Vendor Status Webhook |
| **Recruitment Messaging** | `communications`| `com.hyrrapp.modules.communications` | Thread Participants | Candidate, Hiring Team | PostgreSQL `recruitment_messages` | Local ACID |
| **Notification Record** | `notification` | `Notification.java`, `notifications` | Notification Dispatcher | Recipient User | PostgreSQL `notifications` | Transactional Outbox Worker |
| **Subscription Entitlement**| `billing` / `company`| `CompanyAccessPolicyService` | Billing Webhook Worker | Gateway, Controllers | PostgreSQL / Redis Cache | Redis Sliding TTL / Webhook Sync |
| **Recruitment Audit Event**| `audit` | `outbox_events`, `audit_logs` | System Security Auditor | Platform Auditor, SuperAdmin | PostgreSQL `audit_logs` | Append-Only Cryptographic Log |
| **Analytics Read Model** | `analytics` | `RecruitmentAnalyticsController` | Read-Model Projector | Company Owner, Admin | Redis Cache / Rollup Materialized View | Eventual Consistency (Async Outbox) |

---

## 3. Operational Invariant Analysis (The 8 Governance Questions)

For every critical record category, the operational boundaries are defined below:

### 3.1 Application Record & Status Mutation
1. **Creation Owner:** `application` domain via `JobApplicationSubmissionService`.
2. **Update Owner:** Strictly `RecruitmentWorkflowService`. Direct updates via `HiringManagerController` or other controllers are forbidden.
3. **Invariant Validator:** `RecruitmentWorkflowService` asserts valid state transitions (REC-002, REC-003).
4. **API Exposure:** `GET /api/applications/{id}` (role-filtered DTOs).
5. **Permitted Referencers:** `interview`, `offer`, `analytics`, `communications` (via `applicationId`).
6. **Unauthorized Prevention:** `@PreAuthorize` and `CompanyAccessPolicyService.enforceRecruitmentAccess()`.
7. **Historical Consistency:** Append-only transition history in `job_application_status_history`.
8. **Fault Behavior:** If `notification` or `email` is down, `JobApplication` commits locally and dispatches event to `outbox_events`; user request succeeds without delay.

### 3.2 Scorecard & Evaluation Subsystem
1. **Creation Owner:** `interview` domain via `InterviewEvaluationService`.
2. **Update Owner:** The specific assigned evaluator prior to submission.
3. **Invariant Validator:** `InterviewEvaluationService` enforces rating ranges (1–5) and mandatory justifications.
4. **API Exposure:** `POST /api/interviews/{id}/evaluations`, `GET /api/interviews/{id}/evaluations`.
5. **Permitted Referencers:** `recruitment` (Hiring Decision Engine).
6. **Unauthorized Prevention:** Evaluator identity check against `interview_panelists`.
7. **Historical Consistency:** Once `is_locked = TRUE`, database trigger or entity listener blocks all updates and deletes (REC-006).
8. **Fault Behavior:** Independent entity; persists regardless of external calendar or email status.

### 3.3 Formal Offer Package Subsystem
1. **Creation Owner:** `offer` domain via `JobOfferService`.
2. **Update Owner:** Recruiter (draft/terms) and Candidate (accept/decline/counter).
3. **Invariant Validator:** `JobOfferService` asserts salary $\le \text{maxSalary}$ or flags `PENDING_EXECUTIVE_APPROVAL`.
4. **API Exposure:** `POST /api/offers`, `PUT /api/offers/{id}/counter`, `POST /api/offers/{id}/accept`.
5. **Permitted Referencers:** `application`, `analytics`, `prehire`.
6. **Unauthorized Prevention:** Candidate action endpoint asserts token signature and `candidateId == principal.id`.
7. **Historical Consistency:** Every revision increments `version` and archives previous version snapshot (REC-007).
8. **Fault Behavior:** Background scheduler voids offers when `expires_at < NOW()`, publishing `OfferExpiredEvent` via outbox.

---

## 4. Current Ownership vs Target Ownership vs Migration Path

| Business Domain | Current Implementation Reality | Target DDD Ownership | Migration Step to Enforce |
| :--- | :--- | :--- | :--- |
| **Application Status** | Mutated in 3 separate controllers (`JobApplicationController`, `ApplicationPipelineController`, `HiringManagerController`). | Single-writer domain engine: `RecruitmentWorkflowService`. | Refactor `HiringManagerController:394` in Module 24 to delegate to workflow service. |
| **Interview Records** | Scoped strictly to candidate (`application.user.id == user.id`), breaking recruiter searches. | Explicit `companyId` ownership with role-aware query predicates. | Patch `InterviewServiceImpl:562` in Module 21 to scope by `companyId` for recruiters. |
| **Scorecard Models** | Split across `CandidateEvaluation` (general notes) and `InterviewEvaluation` (interviews). | Consolidated under `InterviewEvaluation` with dynamic rubric items. | Unify evaluation services in Module 23 & 28. |
| **Offer Management** | **MISSING**. Status flag `OFFER` exists with zero backing tables. | Dedicated `offer` domain with `JobOffer` aggregate root and versioning. | Implement `V91_1` and `com.hyrrapp.modules.offer` in Module 25 & 26. |
| **Pre-Hire Checks** | **MISSING**. Candidate advanced to `HIRED` without verification gate. | Dedicated `prehire` domain gating `HIRED` transition. | Implement `PreHireVerification` aggregate in Module 27. |

