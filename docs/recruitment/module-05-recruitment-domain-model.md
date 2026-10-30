# HirrApp — Module 05 Deliverable A: Recruitment Domain Model & Aggregate Architecture

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 05 — Recruitment Domain Model, Service Boundaries & Data Ownership Architecture
- **Deliverable:** Deliverable A — Recruitment Domain Model & Aggregate Architecture
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Baseline Architecture:** Modules 01–04 Audits & DDD Principles
- **Execution Date:** October 2026
- **Auditor Roles:** Principal Software Architect, Enterprise Domain-Driven Design (DDD) Architect, Senior Java 21/Spring Boot Engineer, Database Architect
- **Status:** APPROVED / CANONICAL DOMAIN MODEL

### Executive Overview
This document defines the production-grade Domain-Driven Design (DDD) model for HirrApp's complete recruitment system. It establishes explicit Bounded Contexts, identifies Aggregate Roots, encapsulates business invariants, specifies scalar identity references to replace tightly coupled JPA entity graphs, and details historical snapshot requirements.

The architecture directly addresses historical design anti-patterns uncovered in Module 03 and Module 04:
1. Eliminates direct, cross-domain `@ManyToOne` entity navigation between `JobApplication`, `JobPosting`, and `User`.
2. Establishes the missing `JobOffer` and `PreHireVerification` aggregate roots.
3. Unifies the divergent `CandidateEvaluation` and `InterviewEvaluation` models into a single normalized scorecard aggregate.
4. Mandates single-writer aggregate encapsulation to terminate direct status mutations from unauthorized controllers.

---

## 2. Bounded Context Taxonomy

The recruitment platform is organized into **9 distinct Bounded Contexts**:

```mermaid
graph TD
    subgraph Core Recruitment Bounded Contexts
        BC_Candidate[Candidate Profile Context]
        BC_App[Application Lifecycle Context]
        BC_Pipeline[Recruitment Pipeline Context]
        BC_Screen[Screening & Assessment Context]
        BC_Interview[Interview Coordination Context]
        BC_Evaluation[Evaluation & Scorecard Context]
        BC_Decision[Hiring Decision Context]
        BC_Offer[Offer Management Context]
        BC_PreHire[Pre-Hire Verification Context]
    end

    subgraph Cross-Cutting Supporting Contexts
        BC_Jobs[Jobs & Requisitions Context]
        BC_Identity[User & Identity Context]
        BC_Company[Company & Tenancy Context]
        BC_Comms[Communications & Outbox Context]
        BC_Analytics[Recruitment Analytics Context]
    end

    BC_App -->|Scalar jobId| BC_Jobs
    BC_App -->|Scalar candidateId| BC_Candidate
    BC_App -->|Scalar stageId| BC_Pipeline
    BC_Screen -->|Evaluates| BC_App
    BC_Interview -->|Anchored to| BC_App
    BC_Evaluation -->|Scores| BC_Interview
    BC_Decision -->|Decides on| BC_App
    BC_Decision -->|Consumes| BC_Evaluation
    BC_Offer -->|Formulated for| BC_App
    BC_Offer -->|Authorized by| BC_Decision
    BC_PreHire -->|Prerequisite for Hire| BC_Offer
    BC_PreHire -->|Unblocks HIRED on| BC_App
```

---

## 3. Aggregate Root Specifications & Business Invariants

### 3.1 `CandidateProfile` Aggregate
- **Context:** Candidate Profile Context
- **Root Entity:** `CandidateProfile` (`com.hyrrapp.modules.candidate.entity.CandidateProfile`)
- **Primary Identity:** `Long id`
- **Scalar References:** `Long userId` (Identity Context), `String email`
- **Child Entities & Value Objects:** `CandidateExperience`, `CandidateEducation`, `CandidateSkill`, `ResumeReference` (Value Object: storage URI, checksum, upload date)
- **Business Invariants:**
  1. A candidate profile must be associated with exactly one active `User` account.
  2. Resumes uploaded must undergo virus inspection and MIME validation before becoming the active resume reference.
  3. Candidate profile updates do not alter historical snapshots captured inside existing `JobApplication` records.
- **Tenant Scope:** Platform-wide candidate ownership (candidate owns their profile data across all applications).

---

### 3.2 `JobApplication` Aggregate
- **Context:** Application Lifecycle Context
- **Root Entity:** `JobApplication` (`com.hyrrapp.modules.application.entity.JobApplication`)
- **Primary Identity:** `Long id`
- **Scalar References:** 
  - `Long candidateId` (formerly `@ManyToOne User`)
  - `Long jobId` (formerly `@ManyToOne JobPosting`)
  - `Long companyId` (formerly `@ManyToOne Company`)
  - `Long currentStageId` (references `RecruitmentStage`)
  - `Long assignedRecruiterId` (references `User`)
- **Child Entities & Value Objects:** 
  - `ApplicationSnapshot` (Immutable Value Object: candidate contact details, resume URI, and job requisition requirements at submission time)
  - `ApplicationAnswers` (Value Object: validated question-answer pairs)
  - `ApplicationStatusHistory` (Entity: status, stage, changed_by, reason, timestamp)
- **Business Invariants:**
  1. **Single-Writer Encapsulation:** `JobApplication.status` can ONLY be mutated via `RecruitmentWorkflowService`. Direct setter calls from external packages are prohibited.
  2. **Active Mutual Exclusion:** A candidate cannot hold more than one application in non-terminal states (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`) for the same `jobId`.
  3. **180-Day Cooldown (REC-001):** Reapplication after terminal `REJECTED` status is blocked until `CURRENT_TIMESTAMP >= rejected_at + 180 days`.
  4. **Terminal Immutability (REC-002):** Once in `HIRED`, `REJECTED`, or `WITHDRAWN`, status transitions are permanently forbidden.
  5. **Optimistic Versioning:** Every mutation increments `Long version` to prevent lost updates.
- **Tenant Scope:** Multi-tenant; strictly segregated by `companyId`.

---

### 3.3 `RecruitmentPipeline` Aggregate
- **Context:** Recruitment Pipeline Context
- **Root Entity:** `RecruitmentPipeline` (`com.hyrrapp.modules.application.entity.RecruitmentPipeline`)
- **Primary Identity:** `Long id`
- **Scalar References:** `Long companyId` (null indicates platform system default pipeline)
- **Child Entities:** `RecruitmentStage` (order, code, name, color, is_terminal, is_active)
- **Business Invariants:**
  1. Display orders must be contiguous positive integers ($1, 2, \dots, N$).
  2. Every pipeline must contain exactly one initial stage (`APPLIED`) and at least two terminal stages (`HIRED`, `REJECTED`).
  3. Deleting an active stage populated with candidate applications is prohibited.
- **Tenant Scope:** Scoped to `companyId` with fallback inheritance to platform defaults (`companyId IS NULL`).

---

### 3.4 `ScreeningCriteria` Aggregate
- **Context:** Screening & Assessment Context
- **Root Entity:** `JobScreeningCriteria` (`com.hyrrapp.modules.recruitment.entity.JobScreeningCriteria`)
- **Primary Identity:** `Long id`
- **Scalar References:** `Long jobId`, `Long companyId`
- **Child Entities:** `JobScreeningCriterionItem` (category, name, weight, min_score, max_score, rule_type)
- **Business Invariants:**
  1. Criterion weights must sum to exactly 100% ($\sum \text{weight} = 100$).
  2. Modifying active screening criteria increments `version` and archives the prior version to preserve audit integrity for previously screened candidates.
  3. Passing threshold must be between 50.0% and 100.0%.
- **Tenant Scope:** Scoped to `companyId` and `jobId`.

---

### 3.5 `Interview` Aggregate
- **Context:** Interview Coordination Context
- **Root Entity:** `Interview` (`com.hyrrapp.modules.interview.entity.Interview`)
- **Primary Identity:** `Long id`
- **Scalar References:** 
  - `Long applicationId`
  - `Long companyId` *(NEW: Denormalized to avoid cross-domain deep join)*
  - `Long candidateId`
- **Child Entities & Value Objects:** 
  - `InterviewPanelist` (Entity: `userId`, `role` [PRIMARY/PANELIST], `attendance_status`)
  - `ScheduleSlot` (Value Object: `scheduledStart`, `scheduledEnd`, `timezone`)
  - `CalendarSyncRef` (Value Object: `iCalUid`, `externalEventId`, `provider` [GOOGLE/OUTLOOK])
- **Business Invariants:**
  1. Scheduled interval must be in the future at booking time ($\text{start} > \text{now}$).
  2. Interviewer double-booking is strictly prohibited: an interviewer cannot have overlapping active interview records.
  3. Rescheduling generates an updated `CalendarSyncRef` and logs a historical schedule audit entry.
- **Tenant Scope:** Scoped to `companyId`.

---

### 3.6 `InterviewEvaluation` Aggregate
- **Context:** Evaluation & Scorecard Context
- **Root Entity:** `InterviewEvaluation` (`com.hyrrapp.modules.interview.entity.InterviewEvaluation`)
- **Primary Identity:** `Long id`
- **Scalar References:** `Long interviewId`, `Long evaluatorId`, `Long companyId`
- **Child Entities:** `ScorecardRatingItem` (criterion_item_id, rating [1–5], justification_text)
- **Business Invariants:**
  1. Exactly one evaluation per evaluator per interview round.
  2. **Scorecard Immutability (REC-006):** Once `is_locked = TRUE`, no modifications, recalculations, or deletions are permitted.
  3. **Blind Scorecard Isolation (REC-006):** An evaluator cannot read peer ratings for the same interview until their own evaluation is locked and submitted.
- **Tenant Scope:** Scoped to `companyId`.

---

### 3.7 `HiringDecision` Aggregate
- **Context:** Hiring Decision Context
- **Root Entity:** `HiringDecision` (`com.hyrrapp.modules.recruitment.entity.HiringDecision`)
- **Primary Identity:** `Long id`
- **Scalar References:** `Long applicationId`, `Long companyId`, `Long decidedByUserId`
- **Child Entities:** `ApprovalSignOff` (approver_id, role, decision [APPROVE/REJECT/REVISE], signature_timestamp, notes)
- **Business Invariants:**
  1. A formal hiring decision requires passing scorecard consensus across all completed interview rounds.
  2. Extending an offer requires affirmative sign-off from both the designated Hiring Manager and Department Lead (REC-004).
  3. Recording a decision does NOT transition `JobApplication.status` to `HIRED` directly; it transitions to `OFFER_PENDING` (REC-005).
- **Tenant Scope:** Scoped to `companyId`.

---

### 3.8 `JobOffer` Aggregate *(NEW DOMAIN AGGREGATE)*
- **Context:** Offer Management Context
- **Root Entity:** `JobOffer` (`com.hyrrapp.modules.offer.entity.JobOffer`)
- **Primary Identity:** `Long id`
- **Scalar References:** `Long applicationId`, `Long companyId`, `Long createdByUserId`
- **Child Entities & Value Objects:**
  - `CompensationPackage` (Value Object: baseSalary, currency, signingBonus, equityShares, equityVestingMonths, benefitsTier)
  - `OfferTerms` (Value Object: startDate, employmentType, workLocation, expirationTimestamp)
  - `OfferVersionHistory` (Entity: version, compensation_snapshot, modified_by, reason, created_at)
  - `CandidateSignature` (Value Object: signedName, ipAddress, userAgent, signedTimestamp)
- **Business Invariants:**
  1. An application can have at most one active offer (`DRAFT`, `PENDING_APPROVAL`, `OFFERED`, `UNDER_NEGOTIATION`).
  2. Candidate counter-proposals archive the current version and generate version $N+1$ (REC-007).
  3. When `CURRENT_TIMESTAMP > expirationTimestamp`, offer automatically transitions to `EXPIRED` and voids candidate acceptance tokens.
  4. Salary values cannot be negative; out-of-band salaries trigger `PENDING_EXECUTIVE_APPROVAL`.
- **Tenant Scope:** Scoped to `companyId`.

---

### 3.9 `PreHireVerification` Aggregate *(NEW DOMAIN AGGREGATE)*
- **Context:** Pre-Hire Verification Context
- **Root Entity:** `PreHireVerification` (`com.hyrrapp.modules.prehire.entity.PreHireVerification`)
- **Primary Identity:** `Long id`
- **Scalar References:** `Long applicationId`, `Long candidateId`, `Long companyId`
- **Child Entities:** `VerificationCheckItem` (check_type [CRIMINAL, EDUCATION, EMPLOYMENT, REFERENCE], status [PENDING, PASSED, FAILED], verified_at, vendor_reference)
- **Business Invariants:**
  1. Pre-hire verification begins only after candidate accepts a formal offer (`JobOffer.status = 'ACCEPTED'`).
  2. `JobApplication` CANNOT transition to `HIRED` until `PreHireVerification.status = 'CLEARED'` (REC-005).
  3. Any `FAILED` mandatory check item transitions overall verification to `FAILED` and blocks hiring.
- **Tenant Scope:** Scoped to `companyId`.

---

## 4. Cross-Domain Entity Decoupling Strategy

To eliminate tight JPA object-graph coupling while remaining within the modular monolith:

| Existing Tightly-Coupled Mapping | Target Decoupled DDD Pattern | Architectural Justification |
| :--- | :--- | :--- |
| `JobApplication` -> `@ManyToOne User user` | `JobApplication` -> `Long candidateId` | Prevents deep object loading of user credentials/auth tokens into application pipelines. |
| `JobApplication` -> `@ManyToOne JobPosting job` | `JobApplication` -> `Long jobId` | Decouples recruitment workflow from jobs domain; prevents cascade locking on job updates. |
| `JobApplication` -> `@ManyToOne Company company`| `JobApplication` -> `Long companyId` | Retains tenant identity as a scalar key; allows pure row-level multi-tenancy filtering. |
| `Interview` -> `@ManyToOne JobApplication` | `Interview` -> `Long applicationId`, `Long companyId` | Enables fast tenant calendar queries without multi-table joins. |
| `InterviewEvaluation` -> `@ManyToOne Interview` | `InterviewEvaluation` -> `Long interviewId`, `Long companyId` | Allows independent caching and evaluation rubric processing. |

---

## 5. Historical Snapshots & Immutability Specifications

| Historical Artifact | Authoritative Trigger | Data Captured in Snapshot | Retention & Immutability Rule |
| :--- | :--- | :--- | :--- |
| **Application Submission Snapshot** | Candidate submits application | Candidate name, email, phone, location, resume storage URI, active job title, job requirements | Permanently immutable; guarantees candidate cannot alter evidence of submitted qualifications. |
| **Screening Rubric Version** | Recruiter modifies criteria | Full rubric categories, weights, passing threshold, items | Historical screening decisions retain reference to exact rubric version used at evaluation time. |
| **Scorecard Submission Snapshot** | Interviewer clicks submit | Technical ratings, cultural ratings, written justifications, timestamp | Set `is_locked = TRUE`; DB trigger or JPA entity listener rejects update/delete operations. |
| **Offer Package Versions** | Counter-offer or terms revision | Base salary, bonus, equity, start date, expiration date, version number | Every revision creates new version row; prior versions immutable for compliance audit. |
| **Status Transition Ledger** | Any application state change | Source state, target state, actor ID, reason text, timestamp | Append-only ledger in `job_application_status_history`; deletion prohibited. |

