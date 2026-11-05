# HirrApp — Module 04 Deliverable B: End-to-End Workflow Gap Analysis

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 04 — Recruitment Requirements Gap Analysis & Traceability Matrix
- **Deliverable:** Deliverable B — End-to-End Workflow Gap Analysis
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Roles:** Principal Software Architect, Senior Java 21/Spring Boot Engineer, Frontend Architect
- **Status:** APPROVED / CANONICAL AUDIT EVIDENCE

### Executive Overview
This document delivers an exhaustive architectural tracing of the **7 critical recruitment workflows** in HirrApp:
1. **Candidate Application Workflow**
2. **Screening & Qualification Workflow**
3. **Interview Coordination & Scheduling Workflow**
4. **Evaluation & Hiring Decision Workflow**
5. **Offer Generation, Delivery & Acceptance Workflow**
6. **Multi-Channel Communication & Notification Workflow**
7. **Recruitment Subscription-Entitlement Workflow**

Each workflow is analyzed through an end-to-end trace from initiating actor to persistence and external side-effects, identifying exact points of failure, missing components, race conditions, and required remediations across the 50-module roadmap.

---

## 2. Critical Workflow Deep-Dive Analysis

### 2.1 Workflow 1: Candidate Application Workflow

```mermaid
sequenceDiagram
    autonumber
    actor Candidate as Candidate (User)
    participant Gateway as API Gateway / Filter
    participant Ledger as Submission Ledger (V74_1)
    participant AppCtrl as JobApplicationController
    participant AppSvc as JobApplicationService
    participant DB as PostgreSQL (job_applications)
    participant Outbox as TransactionalOutboxService
    participant Recruiter as Recruiter UI (Kanban)

    Candidate->>Gateway: POST /api/applications (Idempotency-Key)
    Gateway->>Ledger: Check Idempotency-Key
    alt Duplicate Key Detected
        Ledger-->>Candidate: Return Cached 201 Response (Idempotent)
    else New Request
        Ledger->>AppCtrl: Forward Request
        AppCtrl->>AppSvc: submitApplication(dto)
        AppSvc->>DB: Check Active Application (user_id, job_id)
        alt Active Application Exists
            AppSvc-->>Candidate: 409 Conflict (Already Applied)
        else Eligible
            AppSvc->>DB: INSERT job_applications (status = APPLIED)
            Note over AppSvc,Outbox: GAP: Bypasses Outbox; uses in-memory event
            AppSvc->>Outbox: (Planned) Publish ApplicationSubmittedEvent
            AppSvc-->>Candidate: 201 Created (ApplicationSummaryDto)
            DB-->>Recruiter: Visible in Recruiter Kanban (APPLIED Stage)
        end
    end
```

#### End-to-End Trace Verification
1. **Candidate Identity & Eligibility:** Authenticated candidate identity resolved via `UserPrincipal`. Verified job posting is active, approved, and not past `deadline`.
2. **Duplicate Detection:** Guarded by unique constraint on `(user_id, job_id)` for active applications. Reapplication cooldown (180 days) checked in service layer.
3. **Persistence:** `job_applications` updated with dynamic answers JSON and initial stage.
4. **Discovered Gaps:**
   - Dynamic form answers JSON is stored without server-side validation against the job's active form schema definition.
   - Events are dispatched via Spring in-memory publisher rather than `TransactionalOutboxService`.
5. **Remediation Target:** Module 13 (Application Submission & Duplicate Detection Engine) and Module 14 (Application Lifecycle Engine).

---

### 2.2 Workflow 2: Screening & Qualification Workflow

```mermaid
sequenceDiagram
    autonumber
    actor Recruiter as Recruiter
    participant ScreenCtrl as ScreeningCriteriaController
    participant ScreenEngine as ScreeningRulesEngine
    participant DB as PostgreSQL (job_screening_criteria)
    participant Workflow as RecruitmentWorkflowService
    actor Candidate as Candidate

    Recruiter->>ScreenCtrl: GET /api/recruitment/screening-criteria/{jobId}
    ScreenCtrl->>DB: Fetch versioned criteria & rubric items
    DB-->>ScreenCtrl: Return Criteria Rubric
    Recruiter->>ScreenEngine: Evaluate Candidate against Rubric
    ScreenEngine->>DB: Persist candidate_evaluations
    alt Score >= Minimum Passing Score
        Recruiter->>Workflow: Transition to SHORTLISTED
        Workflow->>DB: UPDATE job_applications SET status = 'SHORTLISTED'
    else Score < Passing Score
        alt Recruiter Authorized Override
            Recruiter->>Workflow: Override with Justification
            Workflow->>DB: UPDATE status = 'SHORTLISTED', record override audit
        else Auto-Reject / Hold
            Workflow->>DB: UPDATE status = 'REJECTED'
            Workflow-->>Candidate: Send polite rejection notice
        end
    end
```

#### End-to-End Trace Verification
1. **Criteria Definition:** `job_screening_criteria` (introduced in `V88_1`) defines weighted items (Skills, Experience, Certifications).
2. **Execution & Override:** Recruiter reviews candidate qualifications; passing scores advance candidate; failing scores allow authorized recruiter override with mandatory reason text.
3. **Discovered Gaps:**
   - Candidate screening assessment items are not scored automatically from form answers; every screening currently requires manual human scoring.
   - Dual evaluation storage (`candidate_evaluations` in application module vs `interview_evaluations` in interview module) creates data duplication.
4. **Remediation Target:** Module 17 (Candidate Screening, Qualification & Assessment Rules Engine).

---

### 2.3 Workflow 3: Interview Coordination & Scheduling Workflow

```mermaid
sequenceDiagram
    autonumber
    actor Recruiter as Recruiter
    participant IntCtrl as InterviewController
    participant IntSvc as InterviewServiceImpl
    participant CalSvc as CalendarSyncService
    participant DB as PostgreSQL (interviews)
    actor Interviewer as Interviewer
    actor Candidate as Candidate

    Recruiter->>IntCtrl: POST /api/interviews (Schedule Round)
    IntCtrl->>IntSvc: scheduleInterview(request)
    IntSvc->>IntSvc: Check Double-Booking (Internal)
    Note over IntSvc,CalSvc: GAP: External Google/Outlook calendar conflict check missing
    IntSvc->>DB: INSERT interviews (SCHEDULED)
    IntSvc->>CalSvc: Generate iCal & push calendar invite
    CalSvc-->>Interviewer: Calendar Invite (.ics / Google Cal)
    CalSvc-->>Candidate: Calendar Invite (.ics / Email)
    Note over IntSvc,DB: GAP: searchInterviews hardcodes application.user.id == recruiter.id!
    Recruiter->>IntCtrl: GET /api/interviews (Search upcoming)
    IntCtrl-->>Recruiter: Empty List (CRITICAL BUG AUD-RISK-003)
```

#### End-to-End Trace Verification
1. **Planning & Assignment:** Recruiter selects round type (`TECHNICAL`, `BEHAVIORAL`, `FINAL`) and assigns interviewer.
2. **Double-Booking & Calendar Sync:** Internal HirrApp booking conflicts are rejected. iCal payloads are generated and dispatched.
3. **Discovered Gaps (CRITICAL):**
   - **AUD-RISK-003:** `InterviewServiceImpl.searchInterviews` hardcodes `application.user.id == user.getId()`. Recruiter searches return 0 results!
   - External calendar availability is not joined during conflict checking; interviewers can be double-booked if they have external appointments.
   - Lacks multi-interviewer panel assignment support (only a single interviewer name column exists).
4. **Remediation Target:** Module 20 (Interview Planning & Assignment), Module 21 (Scheduling & Conflict Detection), Module 22 (Calendar Integration).

---

### 2.4 Workflow 4: Evaluation & Hiring Decision Workflow

```mermaid
sequenceDiagram
    autonumber
    actor Interviewer as Interviewer
    participant IntEvalCtrl as InterviewerController
    participant DB as PostgreSQL
    actor HM as Hiring Manager
    participant HMCtrl as HiringManagerController
    participant CollabSvc as HiringCollaborationService

    Interviewer->>IntEvalCtrl: POST /api/interviews/{id}/evaluations (Scorecard)
    IntEvalCtrl->>DB: INSERT interview_evaluations
    Note over HM,HMCtrl: GAP: HM directly mutates status instead of using CollabSvc!
    HM->>HMCtrl: PUT /api/hiring-manager/applications/{id}/decision
    HMCtrl->>DB: UPDATE job_applications SET status = request.status (DIRECT MUTATION)
    Note over HMCtrl,DB: BYPASSES hiring_decisions table! (AUD-RISK-002)
    Note over CollabSvc: (Planned) Persist to hiring_decisions & trigger state machine
```

#### End-to-End Trace Verification
1. **Scorecard Submission:** Interviewer submits technical and cultural scores with feedback.
2. **Consensus & Decision:** Hiring manager evaluates aggregate recommendations and issues a decision.
3. **Discovered Gaps (CRITICAL):**
   - **AUD-RISK-002:** `HiringManagerController.makeHiringDecision()` mutates `JobApplication.status` directly via setter and appends text to `notes`, bypassing `hiring_decisions` table and lifecycle event dispatching.
   - Scorecards lack immutability locking; interviewers can theoretically edit past submitted scores.
   - No blind review protection: interviewers see candidate PII and peer evaluations before submitting.
4. **Remediation Target:** Module 23 (Interview Evaluation & Scorecards Engine) and Module 24 (Hiring Decision & Approval Workflow Engine).

---

### 2.5 Workflow 5: Offer Generation, Delivery & Acceptance Workflow

```mermaid
sequenceDiagram
    autonumber
    actor Recruiter as Recruiter
    participant OfferDomain as (MISSING) JobOfferController & Service
    participant DB as PostgreSQL (MISSING job_offers table)
    actor Executive as Executive Approver
    actor Candidate as Candidate
    participant Workflow as RecruitmentWorkflowService

    Note over Recruiter,Workflow: CRITICAL GAP AUD-RISK-001: ENTIRE WORKFLOW IS MISSING IN CODE!
    Recruiter->>OfferDomain: POST /api/offers (Create Offer Package)
    OfferDomain->>DB: (Target) INSERT job_offers (status = DRAFT)
    OfferDomain->>Executive: Request Compensation Sign-off (if above band)
    Executive-->>OfferDomain: Approve Compensation
    OfferDomain->>Candidate: Deliver Offer Letter (status = OFFERED)
    alt Candidate Accepts
        Candidate->>OfferDomain: Accept Offer & Digital Signature
        OfferDomain->>Workflow: Advance to PRE_HIRE_VERIFICATION
    else Candidate Counter-Offers
        Candidate->>OfferDomain: Propose Counter Terms
        OfferDomain->>DB: Archive v1, Create v2 (Negotiation)
    else Expiration Deadline Reached
        Note over OfferDomain: Cron voids offer (status = EXPIRED)
    end
```

#### End-to-End Trace Verification
1. **Offer Creation:** Recruiter defines base salary, bonuses, equity, and start date.
2. **Approval & Delivery:** Multi-tier sign-off for out-of-band compensation; candidate reviews formal letter.
3. **Candidate Response:** Accept, decline, or counter-propose; automated expiration if deadline lapses.
4. **Discovered Gaps (CRITICAL):**
   - **AUD-RISK-001:** Completely absent from repository. No entity, repository, service, controller, migration, or UI exists.
   - Candidates cannot review or sign offers within HirrApp; recruiters cannot manage offer versions.
5. **Remediation Target:** Module 25 (Offer Generation & Approval Management) and Module 26 (Offer Delivery, Negotiation, Acceptance & Expiration Management).

---

### 2.6 Workflow 6: Multi-Channel Communication & Notification Workflow

```mermaid
sequenceDiagram
    autonumber
    participant Domain as Recruitment Domain Event
    participant Outbox as TransactionalOutboxService
    participant DB as PostgreSQL (outbox_events)
    participant Poller as Outbox Poller / Kafka Publisher
    participant EmailSvc as Outbound Email Service
    participant WSSvc as WebSocket Live Push
    actor Candidate as Candidate / Recruiter

    Domain->>Outbox: publishEvent(EventType, AggregateId, Payload)
    Note over Domain,Outbox: GAP: Recruitment modules currently bypass outbox! (AUD-RISK-004)
    Outbox->>DB: INSERT outbox_events (status = PENDING)
    DB-->>Domain: Commit Transaction Together
    Poller->>DB: Poll PENDING outbox events
    Poller->>EmailSvc: Send Async SMTP Notification
    Poller->>WSSvc: Push Live WebSocket Alert
    EmailSvc-->>Candidate: Email Delivered
    WSSvc-->>Candidate: Live Browser Notification
    Poller->>DB: UPDATE outbox_events SET status = 'PUBLISHED'
```

#### End-to-End Trace Verification
1. **Event Trigger:** Status changes, interview invites, and offer notifications trigger multi-channel alerts.
2. **Reliable Dispatch:** Events written transactionally to outbox; asynchronous background publisher dispatches SMTP and WebSocket updates.
3. **Discovered Gaps:**
   - **AUD-RISK-004:** Recruitment modules currently dispatch notifications synchronously via Spring's in-memory `ApplicationEventPublisher`. If SMTP times out, the user request stalls or fails without an outbox retry record.
4. **Remediation Target:** Module 28 (Communication Management), Module 29 (Transactional Outbox), and Module 34 (Notifications & Background Jobs).

---

### 2.7 Workflow 7: Recruitment Subscription-Entitlement Workflow

```mermaid
sequenceDiagram
    autonumber
    actor Actor as Recruiter / Candidate
    participant SecFilter as Security & Subscription Filter
    participant AccessPolicy as CompanyAccessPolicyService
    participant Entitlement as EntitlementResolver
    participant Controller as Recruitment Controller
    participant DB as PostgreSQL

    Actor->>SecFilter: Request Recruitment Capability
    SecFilter->>AccessPolicy: enforceRecruitmentAccess(companyId, capability)
    AccessPolicy->>Entitlement: Resolve Active Subscription Plan
    alt Entitlement Active & Approved
        Entitlement-->>AccessPolicy: Permitted (e.g. Unlimited Pipelines, Blind Screening)
        AccessPolicy->>Controller: Allow Execution
        Controller->>DB: Execute Query / Mutation
        Controller-->>Actor: HTTP 200 OK
    else Entitlement Exceeded / Inactive
        AccessPolicy-->>Actor: HTTP 402 Payment Required / 403 Forbidden
    end
```

#### End-to-End Trace Verification (Strict Recruitment Scope)
1. **Scope Restriction Adherence:** Analysis strictly evaluates recruitment entitlements:
   - **Candidate-Facing:** Advanced application tracking, career passport export, private offer comparisons.
   - **Company-Facing:** Custom multi-stage pipelines, automated screening rubrics, blind review guardrails, advanced recruitment funnel analytics.
   - **Explicit Exclusion:** Excludes all job-posting quotas, listing boosts, and job advertising subscriptions (owned by separate Jobs roadmap).
2. **Discovered Gaps:**
   - `CompanyAccessPolicyService` verifies company approval status, but granular feature-level entitlement resolution (e.g. verifying whether a company has purchased "Fair Hiring / Blind Screening Mode") is stubbed.
3. **Remediation Target:** Module 09 (Recruitment Security & Tenant Isolation Architecture) and Module 32 (Service Authentication & Access Control).

---

## 3. Workflow Remediation Roadmap Mapping

| Workflow ID | Workflow Name | Critical Gap Identified | Severity | Target Module |
| :--- | :--- | :--- | :--- | :--- |
| **WF-01** | Candidate Application | Unvalidated dynamic form JSON; in-memory events | Medium | Module 13 & 14 |
| **WF-02** | Screening & Qualification | Manual scoring only; dual evaluation models | Medium | Module 17 |
| **WF-03** | Interview Coordination | Recruiter search bug (AUD-RISK-003); single interviewer | **HIGH** | Module 20 & 21 |
| **WF-04** | Evaluation & Hiring | Direct status mutation (AUD-RISK-002); no immutability | **HIGH** | Module 23 & 24 |
| **WF-05** | Offer Management | Entire offer domain missing in code (AUD-RISK-001) | **CRITICAL** | Module 25 & 26 |
| **WF-06** | Communication & Comms | Recruitment events bypass outbox (AUD-RISK-004) | Medium | Module 28 & 29 |
| **WF-07** | Subscription Entitlements | Feature-level recruitment gates stubbed | Low | Module 09 & 32 |

