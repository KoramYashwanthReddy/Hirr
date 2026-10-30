# HirrApp — Module 07 Deliverable 1: Recruitment State Machine Inventory

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 07 — Recruitment State Machines, Lifecycle & Transition Architecture
- **Deliverable:** Deliverable 1 — Recruitment State Machine Inventory
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Roles:** Principal Software Architect, Senior Java/Spring Boot Domain Expert, Recruitment Workflow Architect
- **Status:** APPROVED / CANONICAL STATE MACHINE INVENTORY

### Executive Overview
This document delivers an exhaustive architectural inventory of the **10 distinct state machines** governing HirrApp's recruitment subsystem. In enterprise recruitment systems, conflating distinct workflow dimensions (such as interview scheduling, scorecard submission, background checks, and offer issuance) into a single monolithic status field introduces race conditions and data corruption. 

In accordance with strict Domain-Driven Design (DDD) principles established in Module 05, this architecture formally decouples orthogonal lifecycles into dedicated, single-writer state machines with authoritative domain ownership.

---

## 2. Master State Machine Inventory

```mermaid
graph TD
    subgraph Candidate & Requisition Gating
        SM_Job[Job Ingestion Gate]
        SM_Profile[Candidate Profile & Document Vault]
    end

    subgraph Core ATS State Machines
        SM_App[1. Application Lifecycle State Machine]
        SM_Screen[2. Candidate Screening State Machine]
        SM_Interview[3. Interview Scheduling State Machine]
        SM_Scorecard[4. Scorecard & Evaluation State Machine]
        SM_Decision[5. Hiring Committee Decision State Machine]
        SM_Offer[6. Job Offer Lifecycle State Machine]
        SM_PreHire[7. Pre-Hire Verification State Machine]
    end

    subgraph Operational & Infrastructure State Machines
        SM_Task[8. Recruitment Task Assignment State Machine]
        SM_Outbox[9. Transactional Outbox State Machine]
        SM_Notify[10. Notification Delivery State Machine]
    end

    SM_Job -.->|Validates Eligibility| SM_App
    SM_App -->|Advances to| SM_Screen
    SM_Screen -->|Pass triggers| SM_App
    SM_App -->|Advances to| SM_Interview
    SM_Interview -->|Completion triggers| SM_Scorecard
    SM_Scorecard -->|Synthesis feeds| SM_Decision
    SM_Decision -->|Approval triggers| SM_Offer
    SM_Offer -->|Acceptance triggers| SM_PreHire
    SM_PreHire -->|Clearance unblocks HIRED on| SM_App
    SM_App -.->|Publishes events to| SM_Outbox
    SM_Outbox -->|Dispatches| SM_Notify
```

---

## 3. Systematic State Machine Specifications

### 3.1 State Machine 1: Candidate Application Lifecycle
- **Canonical Name:** `JobApplicationStateMachine`
- **Business Purpose:** Manages the overall progression of a candidate's candidacy from initial submission through terminal outcomes (`HIRED`, `REJECTED`, `WITHDRAWN`).
- **Authoritative Domain Owner:** `application` (`com.hyrrapp.modules.application.service.RecruitmentWorkflowService`)
- **Underlying Enum:** `ApplicationStatus` (`com.hyrrapp.modules.application.entity.ApplicationStatus`)
- **Initial State:** `APPLIED`
- **Terminal States:** `HIRED` (Canonical Hire), `REJECTED` (Terminal Reject), `WITHDRAWN` (Candidate Voluntary Termination)
- **Recoverable / Intermediate States:** `APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`
- **Transition Triggers:** Candidate submission, recruiter manual advance, screening pass, hiring decision approval, offer acceptance, candidate withdrawal.
- **Repository Evidence:** `ApplicationStatus.java` (8 canonical enum states confirmed), `V68_1` / `V69_1` migrations.
- **Defects Identified:** Direct mutation in `HiringManagerController:394` bypasses state guards (AUD-RISK-002).

---

### 3.2 State Machine 2: Candidate Screening & Rubric Assessment
- **Canonical Name:** `ScreeningAssessmentStateMachine`
- **Business Purpose:** Tracks the pre-screening evaluation of a candidate against job-specific rubric criteria (`job_screening_criteria`).
- **Authoritative Domain Owner:** `recruitment` (`com.hyrrapp.modules.recruitment.service.ScreeningService`)
- **Underlying Enum:** `ScreeningAssessmentStatus` (`com.hyrrapp.modules.recruitment.enums.ScreeningAssessmentStatus`)
- **States:** `NOT_STARTED`, `IN_PROGRESS`, `NEEDS_REVIEW`, `COMPLETED`, `ESCALATED`
- **Initial State:** `NOT_STARTED`
- **Terminal States:** `COMPLETED` (Score finalized)
- **Transition Triggers:** Recruiter opens candidate assessment, inputs rubric ratings, submits override with justification.
- **Repository Evidence:** `ScreeningAssessmentStatus.java` confirmed in `com.hyrrapp.modules.recruitment.enums`.

---

### 3.3 State Machine 3: Interview Coordination & Scheduling
- **Canonical Name:** `InterviewSchedulingStateMachine`
- **Business Purpose:** Coordinates calendar availability, interview round bookings, rescheduling, and attendance tracking.
- **Authoritative Domain Owner:** `interview` (`com.hyrrapp.modules.interview.service.InterviewService`)
- **Underlying Enum:** `InterviewStatus` (`com.hyrrapp.modules.interview.entity.InterviewStatus`)
- **States:** `SCHEDULED`, `COMPLETED`, `CANCELLED`, `RESCHEDULED`, `NO_SHOW`
- **Initial State:** `SCHEDULED`
- **Terminal States:** `COMPLETED` (Attended and concluded), `CANCELLED` (Session voided), `NO_SHOW` (Candidate/Interviewer missed)
- **Transition Triggers:** Recruiter schedules slot, candidate requests reschedule, session conducted, interviewer marks absence.
- **Repository Evidence:** `InterviewStatus.java` confirmed in `com.hyrrapp.modules.interview.entity`.
- **Defects Identified:** Recruiter search bug in `InterviewServiceImpl:562` (AUD-RISK-003).

---

### 3.4 State Machine 4: Interview Evaluation & Scorecard
- **Canonical Name:** `InterviewScorecardStateMachine`
- **Business Purpose:** Manages evaluator feedback entry, rating scale calculations, and scorecard immutability locking.
- **Authoritative Domain Owner:** `interview` (`com.hyrrapp.modules.interview.service.InterviewEvaluationService`)
- **Target States:** `NOT_STARTED`, `DRAFT`, `SUBMITTED` (Locked), `SUPERSEDED` (Audited Correction)
- **Initial State:** `NOT_STARTED`
- **Terminal State:** `SUBMITTED` (Permanently locked; `is_locked = TRUE` per REC-006)
- **Transition Triggers:** Evaluator opens scorecard, saves draft ratings, clicks final submit.
- **Invariants:** Once in `SUBMITTED`, modifications are strictly prohibited. Peer reviews hidden until submission (Blind Review).

---

### 3.5 State Machine 5: Hiring Committee Decision & Sign-Off
- **Canonical Name:** `HiringDecisionStateMachine`
- **Business Purpose:** Orchestrates hiring committee consensus, multi-reviewer approvals, and compensation tier sign-offs.
- **Authoritative Domain Owner:** `recruitment` (`com.hyrrapp.modules.recruitment.service.HiringCollaborationService`)
- **Target States:** `PENDING_REVIEW`, `AWAITING_FEEDBACK`, `CONSENSUS_REACHED`, `APPROVED_FOR_OFFER`, `REJECTED`, `ON_HOLD`
- **Initial State:** `PENDING_REVIEW`
- **Terminal States:** `APPROVED_FOR_OFFER`, `REJECTED`
- **Transition Triggers:** All round scorecards completed, hiring manager records decision, department lead signs off.
- **Repository Evidence:** `hiring_decisions` table in `V88_1`.

---

### 3.6 State Machine 6: Formal Job Offer & Compensation Lifecycle
- **Canonical Name:** `JobOfferStateMachine`
- **Business Purpose:** Governs formal offer generation, compensation band approvals, candidate delivery, counter-offer negotiations, and expiration deadlines.
- **Authoritative Domain Owner:** `offer` (`com.hyrrapp.modules.offer.service.JobOfferService`)
- **Target States:** `DRAFT`, `PENDING_EXECUTIVE_APPROVAL`, `APPROVED`, `OFFERED`, `UNDER_NEGOTIATION`, `ACCEPTED`, `DECLINED`, `EXPIRED`, `REVOKED`
- **Initial State:** `DRAFT`
- **Terminal States:** `ACCEPTED` (Triggers pre-hire), `DECLINED`, `EXPIRED`, `REVOKED`
- **Transition Triggers:** Recruiter drafts package, executive signs compensation, candidate receives letter, candidate counters or accepts, background cron expires token.
- **Repository Evidence:** **MISSING IN CODE** (Critical Gap AUD-RISK-001; forward migration `V91_1` target).

---

### 3.7 State Machine 7: Pre-Hire Verification & Background Check
- **Canonical Name:** `PreHireVerificationStateMachine`
- **Business Purpose:** Tracks third-party background, education, and employment verifications required before confirmed hiring.
- **Authoritative Domain Owner:** `prehire` (`com.hyrrapp.modules.prehire.service.PreHireVerificationService`)
- **Target States:** `INITIATED`, `IN_PROGRESS`, `CLEARED`, `FAILED`, `WAIVED_WITH_JUSTIFICATION`
- **Initial State:** `INITIATED`
- **Terminal States:** `CLEARED` (Unblocks `HIRED` state per REC-005), `FAILED`
- **Transition Triggers:** Candidate accepts offer, background check vendor delivers webhook result, HR compliance lead waives.

---

### 3.8 State Machine 8: Recruitment Task Assignment
- **Canonical Name:** `RecruitmentTaskStateMachine`
- **Business Purpose:** Tracks internal team assignments, resume review tasks, and SLA due dates.
- **Authoritative Domain Owner:** `recruitment` (`com.hyrrapp.modules.recruitment.service.RecruitmentTaskService`)
- **Underlying Enum:** `TaskAssignmentStatus` (`com.hyrrapp.modules.recruitment.enums.TaskAssignmentStatus`)
- **States:** `PENDING`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`, `OVERDUE`
- **Initial State:** `PENDING`
- **Terminal States:** `COMPLETED`, `CANCELLED`
- **Transition Triggers:** Recruiter creates task, assignee begins review, task completed, background timer marks overdue.
- **Repository Evidence:** `TaskAssignmentStatus.java` confirmed in `com.hyrrapp.modules.recruitment.enums`.

---

### 3.9 State Machine 9: Transactional Outbox Event Publishing
- **Canonical Name:** `OutboxEventStateMachine`
- **Business Purpose:** Guarantees reliable, at-least-once asynchronous domain event dispatching.
- **Authoritative Domain Owner:** `automation` (`com.hyrrapp.modules.automation.service.TransactionalOutboxService`)
- **Underlying Enum:** `OutboxStatus` (`com.hyrrapp.modules.automation.enums.OutboxStatus`)
- **States:** `PENDING`, `PROCESSING`, `PUBLISHED`, `FAILED`, `DEAD_LETTER`
- **Initial State:** `PENDING`
- **Terminal States:** `PUBLISHED`, `DEAD_LETTER`
- **Transition Triggers:** Domain operation writes outbox row, poller publishes to broker, broker acknowledges.
- **Repository Evidence:** `OutboxEvent.java` and `OutboxStatus.java` confirmed in `com.hyrrapp.modules.automation`.

---

### 3.10 State Machine 10: Multi-Channel Notification Delivery
- **Canonical Name:** `NotificationDeliveryStateMachine`
- **Business Purpose:** Manages outbound email (SMTP) and WebSocket push delivery attempts, retry loops, and failure tracking.
- **Authoritative Domain Owner:** `notification` (`com.hyrrapp.modules.notification.service.NotificationService`)
- **Target States:** `QUEUED`, `SENDING`, `DELIVERED`, `RETRY_SCHEDULED`, `PERMANENTLY_FAILED`
- **Initial State:** `QUEUED`
- **Terminal States:** `DELIVERED`, `PERMANENTLY_FAILED`
- **Transition Triggers:** Outbox event received, SMTP server responds 250 OK, connection timeout triggers retry.
- **Key Invariant:** Notification failure must **NEVER** roll back a successfully committed recruitment transaction.
