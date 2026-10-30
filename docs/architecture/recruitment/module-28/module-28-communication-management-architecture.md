# Module 28: Candidate, Recruiter & Interview Communication Management
## Communication Management Architecture

### 1. High-Level Architectural Overview
The Module 28 Communication Management Engine provides a centralized, multi-channel, event-driven communication backbone across all recruitment phases in HirrApp. It links candidates, recruiters, hiring managers, and interviewers into coherent, auditable message threads.

```
                          ┌─────────────────────────────────────┐
                          │     Recruitment Lifecycle Events    │
                          │ (Interview Scheduled, Rescheduled,  │
                          │   Offer Delivered, Pre-Hire, etc.)  │
                          └──────────────────┬──────────────────┘
                                             │
                                             ▼
                          ┌─────────────────────────────────────┐
                          │   RecruitmentCommunicationService   │
                          │   (Orchestrator & Thread Manager)   │
                          └──────┬───────────┬────────────┬─────┘
                                 │           │            │
            ┌────────────────────┘           │            └────────────────────┐
            ▼                                ▼                                 ▼
┌───────────────────────┐        ┌───────────────────────┐         ┌───────────────────────┐
│ RecruitmentTemplate   │        │ NotificationPreference│         │  Delivery Attempt     │
│       Engine          │        │      Validator        │         │   Tracker & Logger    │
│ (XSS Escaping & Seed) │        │ (Mandatory Safeguards)│         │ (Multi-Channel Audit) │
└───────────────────────┘        └───────────────────────┘         └───────────────────────┘
                                             │
                         ┌───────────────────┴───────────────────┐
                         ▼                                       ▼
            ┌─────────────────────────┐             ┌─────────────────────────┐
            │   NotificationService   │             │EmailCommunicationService│
            │   (In-App Notification) │             │ (External Email Sender) │
            └─────────────────────────┘             └─────────────────────────┘
```

---

### 2. Core Architectural Pillars

#### 2.1. Unified Multi-Channel Dispatch
The engine supports three delivery channels: `IN_APP`, `EMAIL`, and `BOTH`. When a communication is dispatched:
1. Candidate preference opt-outs are checked.
2. Mandatory compliance notices (formal offers, hiring confirmation, interview changes, pre-hire background checks) bypass opt-outs.
3. In-App notifications are created via `NotificationService`.
4. Email messages are formatted and sent via `EmailCommunicationService`.
5. Every channel attempt is recorded in `recruitment_communication_delivery_attempts` with provider responses and failure telemetry.

#### 2.2. Decoupled Resilience
Recruitment transactions (such as scheduling an interview or accepting an offer) are never rolled back or aborted if an external email SMTP provider or notification channel experiences transient failure. The communication record captures failure states (`FAILED`, `RETRY_SCHEDULED`) without corrupting business workflows.

#### 2.3. Safe Placeholder Substitution
The `RecruitmentTemplateEngine` performs deterministic `{{placeholder}}` token substitution. All user-supplied variables are HTML-escaped via `HtmlUtils.htmlEscape` before interpolation, strictly preventing template injection and Cross-Site Scripting (XSS).

#### 2.4. Explicit Recruiter Resend & Retry Policies
Failed deliveries can be retried automatically with exponential backoff (up to 3 retries) or explicitly resent by an authorized recruiter (`POST /api/v1/recruitment/communications/{id}/resend`). Each resend creates an explicit audit attempt with `is_resend = true`.

#### 2.5. Bidirectional Candidate Portal Threading
Candidates can review incoming communications in their portal (`GET /api/v1/candidate/communications/my`), acknowledge receipt (`POST /{id}/read`), and submit threaded replies (`POST /{id}/reply`), which notify recruiters and establish conversation continuity.

