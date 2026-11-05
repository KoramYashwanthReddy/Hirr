# HirrApp — Module 04 Deliverable C: Cross-Layer Dependency Map

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 04 — Recruitment Requirements Gap Analysis & Traceability Matrix
- **Deliverable:** Deliverable C — Cross-Layer Dependency Map
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Roles:** Principal Software Architect, Database Architect, Frontend Architect
- **Status:** APPROVED / CANONICAL AUDIT EVIDENCE

### Executive Overview
This document models the cross-layer dependency graph connecting business decisions (from Module 02), domain models, database schemas, API contracts, frontend interfaces, security gates, external integrations, and automated test suites across all 50 roadmap modules.

It eliminates implementation-order anomalies, detects circular dependencies, and identifies clear independent execution tracks for development teams.

---

## 2. Upstream Business Decision Prerequisite Mapping

All 8 canonical business decisions finalized in Module 02 serve as foundational architectural invariants:

| Decision ID | Canonical Decision Name | Core Invariant Established | Direct Downstream Requirements |
| :--- | :--- | :--- | :--- |
| **REC-001** | Reapplication Window & Cooldown | 180-day mandatory cooldown for terminal rejections | `REQ-FUNC-003`, `REQ-FUNC-001` |
| **REC-002** | Terminal State Mutability | Terminal states (`HIRED`, `REJECTED`, `WITHDRAWN`) immutable | `REQ-FUNC-005`, `REQ-FUNC-004` |
| **REC-003** | Stage Skipping & Acceleration | Linear progression enforced; Fast-Track requires reason | `REQ-FUNC-005`, `REQ-FUNC-007` |
| **REC-004** | Hiring Manager Authority vs Committee | Multi-signer consensus required for offer extension | `REQ-FUNC-018`, `REQ-FUNC-019` |
| **REC-005** | Canonical `HIRED` Definition | Candidate transitions to `HIRED` only after pre-hire clearance | `REQ-FUNC-024`, `REQ-FUNC-025` |
| **REC-006** | Scorecard Immutability & Blind Review | Independent scorecards locked upon submission; blind until all submit | `REQ-FUNC-010`, `REQ-FUNC-016`, `REQ-FUNC-017` |
| **REC-007** | Offer Expiration & Negotiation | Counter-offers generate new versions; expiration voids token | `REQ-FUNC-020`, `REQ-FUNC-022`, `REQ-FUNC-023` |
| **REC-008** | Inactive Job Ingestion Policy | Submissions to closed/paused jobs rejected with 422 | `REQ-FUNC-001`, `REQ-FUNC-003` |

---

## 3. Comprehensive Cross-Layer Dependency Matrix

| Req ID | Prerequisite Decision | Domain Dependency | Database Dependency | API Dependency | Frontend Dependency | Security Dependency | Integration Dependency | Test Dependency | Target Module | Blockers / Pre-conditions |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **REQ-FUNC-001** | REC-001, REC-008 | `application`, `jobs` | `job_applications`, `job_postings` | `POST /api/applications` | Dynamic Form UI | `ROLE_USER` principal | Resume storage (S3/local) | Form validation unit test | Module 13 | Module 11 (Schema base) |
| **REQ-FUNC-002** | None | `application` | `job_application_submission_ledger` | `Idempotency-Key` filter | Client UUID header | User ID binding | None | Duplicate replay test | Module 13 | None (V74_1 present) |
| **REQ-FUNC-003** | REC-001 | `application` | `idx_unique_active_app` | 409 Conflict contract | "Already Applied" state | User ID binding | None | Reapplication cooldown test | Module 13 | REC-001 |
| **REQ-FUNC-004** | REC-002 | `application` | `job_applications.withdrawn_at` | `PUT /api/applications/{id}/withdraw` | Withdrawal modal | Candidate owner match | Outbox event dispatch | Withdrawal lifecycle test | Module 14 | REC-002 |
| **REQ-FUNC-005** | REC-002, REC-003 | `recruitment`, `application` | `job_applications.status` | `/api/recruitment/workflow` | Drag & Drop Kanban | Recruiter/HM role check | Transactional Outbox | Transition guard test | Module 14 | REC-002, REC-003 |
| **REQ-FUNC-006** | None | `application` | `job_applications.version` | 409 Conflict contract | Auto-refresh on conflict | None | None | Concurrency clash test | Module 11 | None (V68_1 present) |
| **REQ-FUNC-007** | REC-003 | `recruiter`, `application` | `recruitment_stages` | `/api/applications/pipeline` | Recruiter Kanban Board | `ROLE_RECRUITER` | WebSocket topic push | Pipeline drag-drop test | Module 15 | Module 14 (State machine) |
| **REQ-FUNC-008** | None | `company`, `application` | `recruitment_stages.company_id` | `/api/applications/stages` | Company Stage Settings | `ROLE_COMPANY_ADMIN` | None | Tenant stage isolation test | Module 15 | None (V69_1 present) |
| **REQ-FUNC-009** | None | `recruitment` | `job_screening_criteria` | `/api/recruitment/screening-criteria` | Rubric Creator Modal | Recruiter/Admin role | None | Rubric calculation test | Module 17 | None (V88_1 present) |
| **REQ-FUNC-010** | REC-006 | `recruitment` | `candidate_evaluations` | `/api/recruitment/collaboration` | Scorecard Drawer | Peer isolation rule | None | Blind review access test | Module 17 | REC-006 |
| **REQ-FUNC-011** | None | `recruitment` | `recruitment_task_assignments` | `/api/recruitment/tasks` | Task Drawer UI | Assigned user check | Background SLA cron | SLA breach alert test | Module 18 | None (V88_1 present) |
| **REQ-FUNC-012** | None | `interview` | `interviews.round_type` | `POST /api/interviews` | Round Setup Modal | `ROLE_RECRUITER` | None | Round sequence test | Module 20 | Module 14 |
| **REQ-FUNC-013** | None | `interview`, `interviewer` | Target `interview_panelists` | `/api/interviews/panel` | Multi-panelist picker | Membership verify | Calendar sync API | Panel assignment test | Module 20 | Schema update |
| **REQ-FUNC-014** | None | `interview`, `calendar` | `interviews.scheduled_start` | Slot validation API | Time picker UI | None | Google/Outlook FreeBusy | Double-booking race test | Module 21 | Module 20 |
| **REQ-FUNC-015** | None | `calendar` | `calendar_sync_events` | Calendar webhook API | iCal download button | OAuth token decrypt | Google/Outlook Webhook | Webhook replay test | Module 22 | Module 21 |
| **REQ-FUNC-016** | REC-006 | `interview`, `interviewer` | `interview_evaluations` | `/api/interviews/{id}/evaluations` | Interviewer Scorecard | Assigned interviewer | Outbox event dispatch | Scorecard validation test | Module 23 | REC-006, Module 20 |
| **REQ-FUNC-017** | REC-006 | `interviewer` | `interview_evaluations.is_locked` | Submission lock API | Locked Scorecard View | Immutability guard | None | Tamper attempt test | Module 23 | REC-006 |
| **REQ-FUNC-018** | REC-004 | `hiringmanager`, `recruitment` | `hiring_decisions` | Committee summary API | HM Decision Dashboard | `ROLE_HIRING_MANAGER` | None | Composite score test | Module 24 | REC-004, Module 23 |
| **REQ-FUNC-019** | REC-004 | `hiringmanager` | `hiring_decisions` | Formal decision API | Approval Signature Modal | Multi-signer gate | Outbox event dispatch | Approval chain test | Module 24 | REC-004 |
| **REQ-FUNC-020** | None | `offer` *(NEW)* | Target `job_offers` *(V91_1)* | `/api/offers` | Offer Creation Wizard | `ROLE_RECRUITER`, `ROLE_ADMIN` | PDF Letter Generator | Compensation band test | Module 25 | **BLOCKER: V91_1 migration** |
| **REQ-FUNC-021** | None | `offer`, `recruitment` | `job_offers.approval_tier` | Escalation API | Executive Approval View | Executive role check | Outbox alert email | Salary threshold test | Module 25 | Module 25 (Offer base) |
| **REQ-FUNC-022** | REC-007 | `offer`, `candidate` | `job_offers.version` | Counter-offer API | Candidate Offer Portal | Candidate owner match | Outbox event dispatch | Version increment test | Module 26 | REC-007, Module 25 |
| **REQ-FUNC-023** | None | `offer`, `automation` | `job_offers.expires_at` | Void offer API | Expiration Timer Badge | System cron identity | Email alert dispatcher | Expiration cron test | Module 26 | Module 25 |
| **REQ-FUNC-024** | REC-005 | `prehire` *(NEW)* | Target `pre_hire_verifications` | `/api/prehire` | Verification Checklist | Admin / Recruiter check | 3P Background API stub | Clearance guard test | Module 27 | REC-005, Module 26 |
| **REQ-FUNC-025** | REC-005 | `recruitment`, `jobs` | `job_postings.openings` | Final hire API | Requisition Closing View | Company Owner / Admin | Requisition decrement | Atomic hire-to-close test | Module 27 | REC-005, Module 24, 26 |
| **REQ-FUNC-026** | None | `communications` | `recruitment_messages` | In-app messaging API | Contextual Chat Drawer | Application participant | SMTP Mail queue | Threaded messaging test | Module 28 | Module 14 |
| **REQ-FUNC-027** | None | `analytics` | Summary rollup cache | `/api/recruitment/analytics` | Analytics Funnel UI | `ROLE_COMPANY_ADMIN` | Redis Cache TTL | Analytics performance test | Module 35 | Module 14, 27 |
| **REQ-FUNC-028** | REC-006 | `candidate`, `recruitment` | `jobs.is_blind_screening` | Anonymized DTO filter | Redacted Profile View | Blind reviewer rule | None | Zero-PII serialization test | Module 49 | REC-006, Module 17 |
| **REQ-FUNC-029** | None | `candidate` | `jobs.response_sla_days` | SLA tracker API | Commitment Badge UI | Candidate owner match | None | SLA tracking test | Module 48 | Module 15 |
| **REQ-FUNC-030** | None | `candidate` | `career_passports` | Passport export API | Career Kit Builder | Candidate owner match | Verified credential stub | Reusable kit apply test | Module 50 | Module 13 |

---

## 4. Phase-by-Phase Execution Order & Critical Path Analysis

### Critical Path Sequence
```
Phase 1 (Mod 01-10: Architecture & Foundations)
  └── Phase 2 (Mod 11-19: Core Domain & Applications)
        └── Phase 3 (Mod 20-27: Interviews, Evaluations, Decisions & Offers)
              └── Phase 4 (Mod 28-36: Reliability, Outbox & Analytics)
                    └── Phase 5 (Mod 37-45: Verification, Concurrency & Acceptance)
                          └── Phase 6 (Mod 46-50: Differentiated Adoption Features)
```

### Key Architectural Unblockers
1. **Module 11 Unblocks Phase 2:** Must establish core entity cleanups and forward migration `V91_1` (creating `job_offers` and adding `company_id` to `interviews`).
2. **Module 14 Unblocks Phase 3:** Must centralize the application lifecycle state machine, terminating direct status mutations.
3. **Module 25 Unblocks Module 26 & 27:** Must deliver the `JobOffer` entity and compensation structuring before offer delivery and pre-hire verification can proceed.
4. **Module 29 Unblocks Enterprise Reliability:** Must hook all state transitions into `TransactionalOutboxService` to guarantee reliable asynchronous event publishing.

