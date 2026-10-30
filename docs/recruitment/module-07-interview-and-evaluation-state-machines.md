# HirrApp — Module 07 Deliverable 3: Interview & Evaluation State Machines

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 07 — Recruitment State Machines, Lifecycle & Transition Architecture
- **Deliverable:** Deliverable 3 — Interview & Evaluation State Machines
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Role:** Principal Software Architect, Senior Recruitment Workflow Engineer
- **Status:** APPROVED / CANONICAL INTERVIEW & SCORECARD SPECIFICATION

### Executive Overview
This document specifies the authoritative state machines governing interview coordination and competency scorecards in HirrApp. 

To eliminate data coupling, **Interview Scheduling** (slot availability, calendar invites, attendance) is formally separated from **Interview Evaluation** (rubric scoring, written feedback, scorecard immutability). The architecture guarantees double-booking prevention, peer scorecard blinding, and permanent lockdown of submitted evaluations in accordance with **REC-006**.

---

## 2. Interview Coordination Lifecycle (`InterviewStatus`)

### 2.1 State Flow Diagram

```mermaid
stateDiagram-v2
    [*] --> SCHEDULED : Schedule Interview Round (Recruiter)
    
    SCHEDULED --> RESCHEDULED : Request Reschedule (Candidate/Recruiter)
    RESCHEDULED --> SCHEDULED : Confirm New Timeslot
    
    SCHEDULED --> COMPLETED : Conduct Interview Session
    RESCHEDULED --> COMPLETED : Conduct Interview Session
    
    SCHEDULED --> NO_SHOW : Candidate / Interviewer Missed Session
    RESCHEDULED --> NO_SHOW : Candidate / Interviewer Missed Session
    
    SCHEDULED --> CANCELLED : Cancel Session (Recruiter/Candidate)
    RESCHEDULED --> CANCELLED : Cancel Session (Recruiter/Candidate)
    
    COMPLETED --> [*] : Concluded (Triggers Scorecard Submission)
    CANCELLED --> [*] : Terminated (Releases Calendar Slots)
    NO_SHOW --> [*] : Logged (Flags Candidate Record)
```

### 2.2 Interview Transition Matrix

| Current State | Requested Action | Target State | Initiating Role | Permissions Required | Preconditions & Invariants | Atomic Operations | Side Effects & Outbox Events |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **`[*]`** | `SCHEDULE` | `SCHEDULED` | `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN` | `CAN_SCHEDULE_INTERVIEW` | Application in `INTERVIEW` or `SHORTLISTED`; slot in future; interviewer has no overlapping sessions | `INSERT interviews`, `INSERT interview_panelists` | Publish `InterviewScheduled`; push iCal invite |
| **`SCHEDULED`** | `REQUEST_RESCHEDULE`| `RESCHEDULED` | `ROLE_USER` (Candidate), `ROLE_RECRUITER` | `CAN_RESCHEDULE_INTERVIEW` | Session in `SCHEDULED`; reschedule reason text provided | `UPDATE interviews SET status = 'RESCHEDULED', notes = append(reason)` | Publish `InterviewRescheduled`; void old calendar invite |
| **`RESCHEDULED`**| `CONFIRM_SLOT` | `SCHEDULED` | `ROLE_RECRUITER` | `CAN_SCHEDULE_INTERVIEW` | New timeslot confirmed with interviewer and candidate | `UPDATE interviews SET scheduled_start = ?, scheduled_end = ?, status = 'SCHEDULED'` | Publish `InterviewScheduled`; send updated iCal |
| **`SCHEDULED`** | `CONCLUDE` | `COMPLETED` | `ROLE_INTERVIEWER`, `ROLE_RECRUITER` | `CAN_CONDUCT_INTERVIEW` | Current time >= scheduled start time | `UPDATE interviews SET status = 'COMPLETED', concluded_at = NOW()` | Publish `InterviewCompleted`; trigger scorecard prompts |
| **`SCHEDULED`** | `CANCEL` | `CANCELLED` | `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN` | `CAN_CANCEL_INTERVIEW` | Cancellation reason mandatory | `UPDATE interviews SET status = 'CANCELLED', cancellation_reason = ?` | Publish `InterviewCancelled`; remove from Google/Outlook |
| **`SCHEDULED`** | `MARK_NO_SHOW` | `NO_SHOW` | `ROLE_INTERVIEWER`, `ROLE_RECRUITER` | `CAN_MANAGE_INTERVIEW` | Current time > scheduled end time + 15 min; no attendance | `UPDATE interviews SET status = 'NO_SHOW'` | Publish `InterviewNoShowRecorded`; alert recruiter |

---

## 3. Scorecard & Competency Evaluation Lifecycle

### 3.1 State Flow Diagram (REC-006 Blind Review & Lockdown)

```mermaid
stateDiagram-v2
    [*] --> NOT_STARTED : Interview Concluded (COMPLETED)
    
    NOT_STARTED --> DRAFT : Evaluator Opens Scorecard & Enters Ratings
    DRAFT --> DRAFT : Update Draft Feedback (Auto-Save)
    
    DRAFT --> SUBMITTED : Final Submission (Locked & Immutable)
    NOT_STARTED --> SUBMITTED : Direct Submission
    
    SUBMITTED --> SUPERSEDED : Audited Administrative Correction (Rare)
    
    SUBMITTED --> [*] : Finalized (Unblinds Peer Reviews)
    SUPERSEDED --> [*] : Archived Snapshot
```

### 3.2 Scorecard Transition Matrix

| Current State | Requested Action | Target State | Initiating Role | Permissions Required | Preconditions & Invariants | Atomic Operations | Side Effects & Outbox Events |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **`NOT_STARTED`**| `START_EVALUATION`| `DRAFT` | Assigned Evaluator | `CAN_EVALUATE_INTERVIEW` | Evaluator is assigned panelist on `COMPLETED` interview | `INSERT interview_evaluations (status = 'DRAFT')` | None (Private draft) |
| **`DRAFT`** | `SAVE_DRAFT` | `DRAFT` | Assigned Evaluator | `CAN_EVALUATE_INTERVIEW` | Scorecard `is_locked == FALSE`; evaluator matches owner | `UPDATE interview_evaluations` | None (Private draft) |
| **`DRAFT`** | `SUBMIT_SCORECARD`| `SUBMITTED` | Assigned Evaluator | `CAN_EVALUATE_INTERVIEW` | **REC-006:** All mandatory rubric items scored 1–5; written justification >= 20 chars | `UPDATE interview_evaluations SET status = 'SUBMITTED', is_locked = TRUE, submitted_at = NOW()` | Publish `ScorecardSubmitted`; evaluate committee readiness |
| **`SUBMITTED`** | `SUPERSEDE` | `SUPERSEDED` | `ROLE_COMPANY_OWNER` | `CAN_ADMINISTER_SCORECARDS`| Formal compliance review; written justification text mandatory | `INSERT interview_evaluation_history`, `UPDATE interview_evaluations SET version = version + 1` | Publish `ScorecardCorrected`; audit log flagged |

---

## 4. Cross-Entity Invariants & Enforcement Points

### 4.1 Interviewer Double-Booking Prevention
- **Invariant:** An interviewer cannot have overlapping active interview records across different candidates.
- **Enforcement:** Enforced in `InterviewServiceImpl.scheduleInterview()` via database exclusion constraint or serializable transaction lock:
  ```sql
  SELECT COUNT(1) FROM interviews 
  WHERE interviewer_id = :interviewerId 
    AND status IN ('SCHEDULED', 'RESCHEDULED')
    AND (scheduled_start < :requestedEnd AND scheduled_end > :requestedStart);
  ```
  If count > 0, throw `InterviewSchedulingConflictException` mapped to HTTP 409 Conflict.

### 4.2 Scorecard Immutability (REC-006)
- **Invariant:** Once an evaluation is marked `SUBMITTED` (`is_locked = TRUE`), it is permanently read-only.
- **Enforcement:** Entity listener in `InterviewEvaluationListener.java` and PostgreSQL trigger block all `UPDATE` or `DELETE` statements on locked evaluations.

### 4.3 Blind Review Isolation (REC-006)
- **Invariant:** Evaluators cannot view peer ratings or committee summary until their own scorecard is `SUBMITTED`.
- **Enforcement:** In `InterviewerController.getInterviewEvaluations()`, the service filters the response:
  - If requesting user has not submitted their own scorecard, return `peerEvaluations = []`.
  - Only after user's scorecard `is_locked == TRUE` are peer evaluations visible.
