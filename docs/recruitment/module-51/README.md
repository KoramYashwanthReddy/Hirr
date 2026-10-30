# Module 51 — Candidate Application Priority, Follow-Up & Deadline Planner

## 1. Overview & Purpose
Module 51 provides candidate-controlled application planning, follow-up organization, deadline management, and reminder notifications for the HirrApp recruitment platform.

Candidates applying to multiple enterprise positions often struggle to track critical response deadlines, interview prep milestones, take-home project submissions, and follow-up communications across different companies. 

Module 51 solves this by giving candidates an integrated, private planner workspace where they can:
1. **Assign Personal Priorities**: Classify applications as `LOW`, `NORMAL`, `HIGH`, or `URGENT` with target decision deadlines and confidential personal notes.
2. **Organize Follow-Up & Prep Tasks**: Manage tasks linked to specific job applications or interview rounds across 7 categorized task types (`FOLLOW_UP`, `INTERVIEW_PREP`, `ASSESSMENT_DEADLINE`, `OFFER_REVIEW`, `NETWORKING`, `DOCUMENT_SUBMISSION`, `GENERAL`).
3. **Automate Timely Reminders**: Schedule in-app notifications with offsets (1 hour before, 1 day before, custom intervals) via HirrApp's `NotificationService`.
4. **Enforce Absolute Privacy & Security**: Personal planner metadata is candidate-isolated and never visible to recruiters, employers, or hiring managers. Setting personal priorities or completing tasks does not alter canonical application status or evaluation scorecards.
5. **Subscription-Governed Tier Limits**: Integrated with HirrApp's centralized `FeatureEntitlementMatrixService` (Free tier has 50 active tasks and default notification templates; Pro and Enterprise tiers unlock unlimited tasks, custom reminder times, and advanced priority matrix analytics).
6. **Strict Deterministic Architecture (Zero-AI)**: Follow-up recommendations, deadline notifications, and overdue warnings operate deterministically based on date arithmetic and status intervals, complying with HirrApp's Zero-AI rule.

---

## 2. Directory Structure
```
docs/recruitment/module-51/
├── README.md                                  # This document
├── architecture-and-domain-design.md          # Domain model, entity lifecycle, invariant enforcement
├── api-contracts.md                           # REST endpoint specifications, request/response DTOs
├── database-and-migration-report.md           # Schema, indices, foreign keys, migration V115_1
├── security-and-confidentiality-report.md     # Authorization, tenant isolation, zero recruiter leakage
├── subscription-entitlement-integration.md    # Feature matrix binding, tier quota limits
├── test-plan-and-results.md                   # Backend and frontend automated verification report
└── module-51-completion-report.md             # Defensible audit & sign-off report (PASS status)
```

---

## 3. Key Components
- **Entities**:
  - `CandidateApplicationPriority`: Custom candidate priority level, target decision deadline, and confidential notes.
  - `CandidatePlannerTask`: Task with category, due date, completion status, and optional link to application and interview.
  - `CandidatePlannerReminder`: Scheduled notification with remindAt timestamp, status, and idempotency key.
- **Service**:
  - `CandidatePlannerService` & `CandidatePlannerServiceImpl`: Enforces ownership, quota checks, lifecycle synchronization, and audit logging.
- **Scheduler**:
  - `CandidatePlannerReminderScheduler`: Recurrent background job dispatching due notifications via `NotificationService` and recovering stale processing reminders.
- **Controller**:
  - `CandidatePlannerController`: `/api/v1/candidates/planner` with 14 REST endpoints.
- **Frontend Workspace**:
  - `src/main/resources/static/app/user/planner/` (`planner.html`, `planner.js`, `planner.css`, `planner.api.js`, `index.html`).

