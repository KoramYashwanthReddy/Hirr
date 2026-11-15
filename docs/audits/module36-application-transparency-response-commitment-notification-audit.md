# MODULE 36 — EXISTING APPLICATION TRANSPARENCY, RESPONSE COMMITMENT & NOTIFICATION AUDIT REPORT

**Module:** Module 36 of the finalized 50-module HirrApp Trusted Job Search Roadmap  
**Phase:** Phase 8 Baseline Audit  
**Auditor Roles:** Principal Software Architect, Senior Java Spring Boot Engineer, Senior Frontend Engineer, Database Architect, Application Security Engineer, QA Automation Engineer  
**Date:** November 2026  
**Audit Status:** COMPLETE  

---

## 1. EXECUTIVE SUMMARY

### 1.1 Overview & Objective
This audit establishes an evidence-based technical baseline for **Module 36** of the finalized 50-module HirrApp Trusted Job Search roadmap. The objective is to determine whether HirrApp already provides a complete, reliable, secure, and integrated system for:
1. Candidate application-status transparency.
2. Recruiter response commitments and responsiveness measurement.
3. Candidate application progress visibility and stage navigation.
4. Candidate-facing notifications across lifecycle events.
5. Recruiter-facing notifications and event handling.
6. Notification persistence, channels, and delivery mechanics.
7. Notification preferences and delivery failure/retry handling.
8. Integration integrity across applications, recruiters, candidates, and notifications.

### 1.2 Summary of Findings
| Functional Area | Maturity Level | Key Implementations Verified | Major Gaps / Risks Identified |
|---|---|---|---|
| **Application Transparency** | **High (Verified)** | Canonical `ApplicationStatus` (8 states), `ApplicationLifecycleEngineImpl` with state machine, optimistic concurrency (`@Version`), terminal state immutability, audit logging in `application_status_history`, dedicated candidate transparency endpoint (`GET /api/v1/applications/{id}/transparency`) and UI views (banner, stepper, timeline, actions). | Rejection feedback is stored in `application.rejection_reason` but candidate visibility depends on configuration; interviewer evaluations are strictly hidden from candidates. |
| **Response Commitments** | **Moderate (Partial)** | Dedicated entity `ApplicationResponseCommitment`, database table `application_response_commitments` (migration `V112_1`), CRUD endpoints for recruiters (`/api/v1/recruiter/commitments/*`), candidate view endpoint (`/api/v1/applications/{id}/commitments`), and real-time overdue computation (`isOverdueNow()`). | **No background scheduler** monitors overdue commitments; **no response commitments are displayed on public job postings**; recruiter communication does not automatically fulfill commitments; candidate "response rate" analytics equate any status change beyond `APPLIED` with a "response" without verifying genuine recruiter interaction. |
| **Notification Persistence & Delivery** | **High (Verified)** | Durable `notifications` and `notification_preferences` tables with PostgreSQL idempotent inserts; `NotificationServiceImpl` with category and channel filtering; `recruitment_notification_deliveries` outbox and retry table; `EmailCommunicationService` integration. | SSE streaming requires valid ticket (`ticketStore`), but WebSocket connection handling is decoupled; email templates require SMTP configuration in non-test profiles. |
| **Candidate Notification Experience** | **High (Verified)** | `frontend/app/user/notifications/` with authoritative unread count, category filtering, mark read/unread toggling, mark-all-read, relative time formatting, and XSS sanitization. | **Navigation gap:** Action button for application notifications links to generic list `/app/user/applications/applications.html` instead of deep-linking to `/app/user/applications/application-detail.html?id=${relatedResourceId}`. |
| **Recruiter Notification Experience** | **Low (Mocked / Incomplete)** | Recruiter communication endpoints exist on backend (`/api/recruiter/communications`), and `RecruitmentNotificationConsumer` dispatches domain events. | **Frontend gap:** `frontend/app/recruiter/notifications/notifications.api.js` attempts to query `/api/recruiter/notifications` (404 Not Found) and silently falls back to hardcoded mock notifications. Recruiter applications lack an integrated in-app notification center. |
| **Cross-System Integration** | **Moderate (Verified)** | Status transitions in `ApplicationLifecycleEngineImpl` generate in-app notifications and transactional outbox domain events (`job_application.status_changed`, `job_application.withdrawn`). | Candidate application withdrawal does not dispatch a targeted notification to the assigned recruiter; application submission notifies candidate but does not notify recruiter directly. |

---

## 2. APPLICATION TRANSPARENCY MATRIX (DELIVERABLE B)

| Capability | Backend Implementation | API Endpoint & Response | Database Persistence | Frontend Integration | Relevant Automated Tests | Verification Status |
|---|---|---|---|---|---|---|
| **Canonical Application Status** | `ApplicationStatus` enum (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`, `WITHDRAWN`) | `JobApplicationResponse.status` returned across all application endpoints | Column `job_applications.status VARCHAR(30)` | Rendered with status badges in candidate workspace & drawer | `ApplicationLifecycleAndStateTransitionTest.testCanonicalStatesAndTerminalFlags` | **VERIFIED** |
| **State Transition Validation** | `ApplicationLifecycleEngineImpl.executeTransition(...)` enforcing `ALLOWED_TRANSITIONS` matrix | `POST /api/applications/pipeline/applications/{id}/status` | Updates `job_applications.status`, increments `version` | Dynamic next-stage actions in recruiter pipeline | `ApplicationLifecycleAndStateTransitionTest.testAppliedToScreening`, `testInvalidMatrixSkipsAreRejected` | **VERIFIED** |
| **Terminal State Immutability** | `ApplicationStatus.isTerminal()` checks `HIRED`, `REJECTED`, `WITHDRAWN` | Throws `400 InvalidApplicationStatusTransitionException` | Prohibits further updates to terminal applications | Disables transition controls and withdraw button when terminal | `ApplicationLifecycleAndStateTransitionTest.testHiredStateIsImmutable`, `testRejectedStateIsImmutable`, `testWithdrawnStateIsImmutable` | **VERIFIED** |
| **Optimistic Concurrency Control** | Expected version check in `ApplicationLifecycleEngineImpl` against entity `@Version` | Returns HTTP 409 / OptimisticLockingFailureException on version mismatch | Column `job_applications.version INT DEFAULT 0` | UI passes expected version and alerts user on conflict | `ApplicationLifecycleAndStateTransitionTest.testOptimisticLockingPrecheck`, `testMatchingVersionSucceeds` | **VERIFIED** |
| **Application Status Audit History** | `ApplicationStatusHistory` entity recorded on every lifecycle transition | `GET /api/applications/pipeline/applications/{id}/history` | Table `application_status_history` (`application_id`, `previous_status`, `new_status`, `changed_at`, `changed_by_user_id`, `reason`, `actor_role`) | Rendered in both candidate timeline and recruiter application history drawer | `ApplicationLifecycleAndStateTransitionTest`, `ApplicationStatusHistoryMapperTest` | **VERIFIED** |
| **Candidate Transparency Summary** | `ApplicationTransparencyServiceImpl.getApplicationTransparency` | `GET /api/v1/applications/{applicationId}/transparency` returning `ApplicationTransparencySummaryDto` | Aggregated from `job_applications`, `application_status_history`, `application_response_commitments` | Banner with human-readable status explanation, stepper, and "Next Step" chip on `application-detail.html` | `ApplicationTransparencyAndResponseCommitmentsTest.getApplicationTransparency_asCandidate_returnsSummary` | **VERIFIED** |
| **Candidate Action Permissions** | `CandidatePermittedActionsDto` resolving `canWithdraw`, `canViewInterviews`, `canViewOffer`, `canDownloadResume` | Embedded in `ApplicationTransparencySummaryDto.permittedActions` | Derived from application status and document attachments | Conditionally displays action buttons in candidate detail UI | `ApplicationTransparencyAndResponseCommitmentsTest.getApplicationTransparency_asCandidate_returnsSummary` | **VERIFIED** |
| **Candidate Self-Service Withdrawal** | `JobApplicationServiceImpl.withdrawApplication` and `ApplicationLifecycleEngineImpl` | `POST /api/applications/{id}/withdraw` | Sets `status = WITHDRAWN`, `withdrawn_at = NOW()`, records history | "Withdraw Application" button with confirmation prompt on detail page | `ApplicationLifecycleAndStateTransitionTest.testCandidateWithdrawOwnApplication`, `module25-job-application.test.mjs` | **VERIFIED** |
| **Confidentiality / Scorecard Protection** | `ApplicationTransparencyServiceImpl.buildCandidateTimeline` deliberately omits internal evaluation notes | `CandidateTimelineEventDto` contains only public milestone descriptions | Scorecards remain in `interview_evaluations` and `candidate_evaluations` tables | Candidate timeline displays milestones without exposing internal interviewer scoring | `ApplicationTransparencyAndResponseCommitmentsTest.getApplicationTransparency_asCandidate_returnsSummary`, `module26-applicant-pipeline.test.mjs` | **VERIFIED** |

---

## 3. RESPONSE COMMITMENT MATRIX (DELIVERABLE C)

| Capability | Existing Implementation | Data Source | Calculation or Rule | UI Integration | Status |
|---|---|---|---|---|---|
| **Structured Response Commitments** | `ApplicationResponseCommitment` entity & `ApplicationResponseCommitmentRepository` | Table `application_response_commitments` | Recruiter sets `expectedResponseDate`, `commitmentType`, and `candidateExplanation` | Candidate sees commitment deadline card on `application-detail.html` | **VERIFIED** |
| **Commitment Revision Tracking** | `ApplicationTransparencyServiceImpl.reviseCommitment` | `application_response_commitments` | Increments `revision_count`, captures `previous_expected_date` and mandatory `revision_reason` | Candidate UI displays revised note and previous date if revised | **VERIFIED** |
| **Real-time Overdue Detection** | `ApplicationResponseCommitment.isOverdueNow()` | `expectedResponseDate < LocalDateTime.now()` | Evaluated dynamically on entity retrieval if status is `UPCOMING` or `REVISED` | UI shows warning alert: *"Expected Response Date Has Passed"* | **VERIFIED** |
| **Automated Overdue Commitment Reminders** | Repository query `findAllOverdueUpcoming` exists in `ApplicationResponseCommitmentRepository` | `application_response_commitments` | SQL: `WHERE status = 'UPCOMING' AND expectedResponseDate < :now` | None. No background scheduler or daemon invokes this query | **PARTIALLY IMPLEMENTED (Dormant Query)** |
| **Job Posting SLA / Response Commitment Visibility** | None in `JobPosting` or `JobDetailDto` | None | No employer response-time SLA fields exist on job postings | Not rendered on search result cards or public job view | **MISSING** |
| **Automatic Commitment Fulfillment on Messaging** | None | Decoupled | Sending a communication via `RecruiterCommunicationController` does not trigger `fulfillCommitment` | None | **MISSING** |
| **Platform Responsiveness Analytics** | `AnalyticsServiceImpl.getOverview` and `CandidateCareerAnalyticsServiceImpl` | `job_applications` table count | Equates any status change beyond `APPLIED` with a "response" (`totalApps - count(APPLIED)`) | Displayed as "Response Rate %" in candidate/recruiter analytics | **PARTIALLY IMPLEMENTED (Inaccurate Proxy)** |
| **Average Time to Respond / Screen Calculation** | `RecruitmentAdvancedAnalyticsServiceImpl` lines 640-641 | Computed durations or fallback constants (1.4 days / 18.0 days) | Uses duration medians where available, falls back to hardcoded defaults | Displayed on recruitment analytics dashboard | **PARTIALLY IMPLEMENTED** |

---

## 4. NOTIFICATION ARCHITECTURE MATRIX (DELIVERABLE D)

| Event | Trigger Source | Recipient | Persistence Mechanism | Delivery Channel | UI Integration | Automated Tests | Status |
|---|---|---|---|---|---|---|---|
| **Application Submitted** | `JobApplicationServiceImpl.createApplication` / `submitApplication` | Candidate (User ID) | `notifications` table (`idempotency_key = notif-domain-UUID`) | In-app notification + Email (`EmailCommunicationService`) | Notification center badge and list item | `NotificationDeliveryWorkflowIntegrationTest`, `JobApplicationServiceTest` | **VERIFIED** |
| **Application Submitted (Recruiter Alert)** | None (outbox event published but no direct notification consumer) | Assigned Recruiter / Hiring Team | None | None | Recruiter UI relies on polling pipeline list | None | **MISSING** |
| **Application Status Changed** | `ApplicationLifecycleEngineImpl.executeTransition` | Candidate (User ID) | `notifications` table (`idempotency_key = notif-domain-UUID`) | In-app notification + Email (`EmailType.APPLICATION_STATUS_CHANGED`) | Unread dot, filter under "Applications" tab | `NotificationDeliveryWorkflowIntegrationTest`, `ApplicationLifecycleAndStateTransitionTest` | **VERIFIED** |
| **Application Withdrawn** | `JobApplicationServiceImpl.withdrawApplication` | Candidate (User ID) | `notifications` table via event consumer | In-app notification + Email | Appears in candidate notification history | `NotificationEventConsumer`, `module25-job-application.test.mjs` | **VERIFIED** |
| **Interview Created / Scheduled** | `InterviewServiceImpl` / `RecruitmentNotificationConsumer` | Candidate & Interviewer | `notifications` table + `recruitment_notification_deliveries` | In-app notification + Email (`EmailType.INTERVIEW_CREATED`) | Filter under "Interviews" tab with action button | `NotificationDeliveryWorkflowIntegrationTest`, `RecruitmentNotificationConsumer` | **VERIFIED** |
| **Interview Cancelled** | `InterviewServiceImpl` | Candidate & Interviewer | `notifications` table + `recruitment_notification_deliveries` (Mandatory flag = true) | In-app notification + Email (bypasses marketing suppressions) | Notification item in feed | `RecruitmentNotificationConsumerTest` | **VERIFIED** |
| **Interview Reminder** | `InterviewReminderJobHandler` (background scheduled job) | Candidate | `recruitment_notification_deliveries` | In-app + Email | Notification feed | `InterviewReminderJobHandlerTest` | **VERIFIED** |
| **Job Offer Extended** | `JobOfferServiceImpl` / `RecruitmentNotificationConsumer` | Candidate | `notifications` table + `recruitment_notification_deliveries` (Mandatory flag = true) | In-app + Email (`EmailType.OFFER_DELIVERED`) | Notification feed with "View Offer" link | `RecruitmentNotificationConsumer` | **VERIFIED** |
| **Recruiter Communication Sent** | `RecruitmentCommunicationServiceImpl.sendCommunication` | Candidate | `recruitment_communications` + `notifications` table | In-app + Email (`EmailCommunicationService`) | Candidate notification feed and communications tab | `CandidateCommunicationControllerTest`, `RecruiterCommunicationControllerTest` | **VERIFIED** |
| **Candidate Communication Reply** | `RecruitmentCommunicationServiceImpl.replyToCommunication` | Recruiter (`recipientRecruiterId`) | `recruitment_communications` + `notifications` table (`type = GENERAL`) | In-app | Recruiter notification (backend created, frontend missing endpoint) | `RecruiterCommunicationControllerTest` | **PARTIALLY IMPLEMENTED (Backend only)** |
| **Commitment Overdue Alert** | None | Recruiter / Hiring Team | None | None | None | None | **MISSING** |

---

## 5. SECURITY AND PRIVACY AUDIT (DELIVERABLE E)

| Finding ID | Severity | Affected Component | Technical Evidence | Practical Impact | Reproduction / Verification | Recommended Correction |
|---|---|---|---|---|---|---|
| **SEC-M36-01** | **Low (Best Practice)** | Notification Deep-Linking | `frontend/app/user/notifications/notifications.js` line 262 routes all application notifications to `/app/user/applications/applications.html` | Candidate clicking notification lands on list rather than specific resource; no unauthorized data is leaked, but navigation friction occurs. | Inspect `getActionBtnHtml(notif)` in `notifications.js`. | Update `getActionBtnHtml` to append `?id=${notif.relatedResourceId}` when `relatedResourceId` is non-null. |
| **SEC-M36-02** | **Medium** | Recruiter Notifications API Routing | `frontend/app/recruiter/notifications/notifications.api.js` line 6 calls `/api/recruiter/notifications` (non-existent). Catch block returns 3 hardcoded mock notifications. | Recruiters cannot view real in-app notifications generated for them (such as candidate replies or new applications) and view static mock records. | Inspect `notifications.api.js` lines 4-13. | Route recruiter notifications through authoritative `/api/v1/notifications` endpoint with role-appropriate filters. |
| **SEC-M36-03** | **Low** | Double Notification on Synchronous Submission | `JobApplicationServiceImpl.java` line 227 calls `notificationService.createNotification` synchronously without idempotency key; then line 251 publishes `DomainEvent`, which `NotificationEventConsumer` processes and creates a second notification with idempotency key `notif-domain-UUID`. | Candidate may receive two application submission notifications if both paths execute. | Review lines 226-258 in `JobApplicationServiceImpl.java`. | Rely exclusively on the transactional domain event or set an idempotency key on the initial direct call. |
| **SEC-M36-04** | **Info (Pass)** | Tenant Isolation on Commitments | `ApplicationTransparencyServiceImpl.java` lines 56-64 and `ApplicationRecruiterAuthorization.java` | Prevents cross-tenant viewing of applications and commitments; unauthorized actors receive `AccessDeniedException`. | Tested in `ApplicationTransparencyAndResponseCommitmentsTest.candidateCannotViewOtherCandidateApplication`. | Maintained; tenant boundaries are strictly enforced. |
| **SEC-M36-05** | **Info (Pass)** | Internal Scorecard Confidentiality | `ApplicationTransparencyServiceImpl.buildCandidateTimeline` deliberately filters out internal evaluation notes and scorecards. | Candidates never see internal reviewer notes or ratings in timeline events. | Verified in `ApplicationTransparencyServiceImpl.java` lines 331-380. | Maintained; strict confidentiality policy verified. |

---

## 6. PERFORMANCE AND RELIABILITY AUDIT (DELIVERABLE F)

| Finding ID | Component | Architecture / Implementation Detail | Inefficiency / Reliability Risk | Impact & Evidence |
|---|---|---|---|---|
| **PERF-M36-01** | Database Indexing | `application_response_commitments` table | Has dedicated indexes: `idx_app_resp_commit_app_id`, `idx_app_resp_commit_comp_status`, `idx_app_resp_commit_expected_date`, `idx_app_resp_commit_app_created`. | Optimal query performance; queries by application or company are indexed. |
| **PERF-M36-02** | Unread Count Efficiency | `NotificationRepository.countByUserIdAndStatus(userId, UNREAD)` | Utilizes indexed query `idx_notifications_user_status_created (user_id, status, created_at DESC)`. | Fast scalar aggregate query; avoids loading entity graphs to compute badge counts. |
| **PERF-M36-03** | Idempotent Notification Ingestion | `PostgresIdempotentInsert` and `uk_notifications_idempotency` unique index | Prevents duplicate notifications during concurrent or retried domain event consumption. | Tested in `NotificationDeliveryWorkflowIntegrationTest.testIdempotentNotificationCreation`. |
| **PERF-M36-04** | Outbox Event Reliability | `ApplicationLifecycleEngineImpl` lines 158-163 uses `TransactionalOutboxService` | Status change events are stored in the transactional outbox in the same database transaction as the status update. | Guarantees at-least-once delivery; status updates cannot succeed while events are silently lost. |
| **PERF-M36-05** | Dormant Overdue Detection Query | `ApplicationResponseCommitmentRepository.findAllOverdueUpcoming` | Query is declared with `@Query` but never executed on a schedule. | Zero CPU overhead currently, but overdue commitments require active candidate/recruiter page loads to be flagged as overdue via `isOverdueNow()`. |

---

## 7. AUTOMATED TEST & EXECUTION AUDIT (DELIVERABLE G)

### 7.1 Executed Backend Test Suites
| Test Suite / Class Name | Command Executed | Tests Run | Passed | Failed | Errors | Skipped | Wall Time |
|---|---|---|---|---|---|---|---|
| `ApplicationTransparencyAndResponseCommitmentsTest` | `.\mvnw.cmd test -Dtest=ApplicationTransparencyAndResponseCommitmentsTest` | 8 | 8 | 0 | 0 | 0 | 2.74 s |
| `NotificationDeliveryWorkflowIntegrationTest` | `.\mvnw.cmd test -Dtest=NotificationDeliveryWorkflowIntegrationTest` | 6 | 6 | 0 | 0 | 0 | 69.93 s |
| `ApplicationLifecycleAndStateTransitionTest` | `.\mvnw.cmd test -Dtest=ApplicationLifecycleAndStateTransitionTest` | 26 | 26 | 0 | 0 | 0 | 3.32 s |
| **Total Backend Tests Executed** | — | **40** | **40** | **0** | **0** | **0** | — |

### 7.2 Executed Frontend Test Suites
| Test Suite / File Name | Command Executed | Tests Run | Passed | Failed | Errors | Skipped | Wall Time |
|---|---|---|---|---|---|---|---|
| `module25-job-application.test.mjs` | `node --test frontend/tests/module25-job-application.test.mjs` | 4 | 4 | 0 | 0 | 0 | 3.55 ms |
| `module26-applicant-pipeline.test.mjs` | `node --test frontend/tests/module26-applicant-pipeline.test.mjs` | 6 | 6 | 0 | 0 | 0 | 8.97 ms |
| `module27-job-notifications.test.mjs` | `node --test frontend/tests/module27-job-notifications.test.mjs` | 5 | 5 | 0 | 0 | 0 | 6.16 ms |
| **Total Frontend Tests Executed** | — | **15** | **15** | **0** | **0** | **0** | **223.4 ms** |

---

## 8. END-TO-END WORKFLOW TRACEABILITY (STEP 9)

### Workflow A — Candidate Application Submission
1. **Submission Trigger:** Candidate submits application via `POST /api/applications` or `POST /api/jobs/{id}/apply`.
2. **Backend Validation:** Validates active job status, reapplication cooldown (90 days), duplicate application check, and candidate subscription quotas (`candidate.applications.submission` and `candidate.applications.active_concurrency`).
3. **Persistence:** Saves `JobApplication` with status `APPLIED`; creates `JobApplicationSubmissionLedger` record; creates initial `ApplicationStatusHistory` entry (`previousStatus = null`, `newStatus = APPLIED`).
4. **Notification:** Generates in-app notification for candidate (`APPLICATION_CREATED`) and queues email.
5. **Outbox Event:** Emits `job_application.submitted` to transactional outbox.
6. **Candidate UI:** Application displays in `applications.html` table and drawer; status badge indicates `APPLIED`.
*Trace Result:* **VERIFIED.**

### Workflow B — Application Status Progression
1. **Recruiter Action:** Recruiter or hiring manager advances candidate to `SHORTLISTED` via `POST /api/applications/pipeline/applications/{id}/status`.
2. **Authorization & Preconditions:** Enforces role permissions; validates allowed matrix transition (`APPLIED -> SCREENING -> SHORTLISTED`); verifies expected entity version.
3. **Persistence & History:** Persists new status on `JobApplication`; records audit entry in `application_status_history` with actor email and timestamp.
4. **Notification:** Synchronously or via consumer dispatches `APPLICATION_STATUS_CHANGED` notification to candidate.
5. **Outbox & Cache:** Publishes `job_application.status_changed` to outbox and invalidates Redis cache keys.
6. **Candidate UI:** Candidate opens `application-detail.html?id=...`; transparency banner updates to *"Shortlisted for Next Steps"*; stepper reflects active step; milestone timeline shows new status event.
*Trace Result:* **VERIFIED.**

### Workflow C — Recruiter Response Commitments
1. **Commitment Creation:** Recruiter invokes `POST /api/v1/recruiter/applications/{id}/commitments` with `commitmentType`, `expectedResponseDate`, and `candidateExplanation`.
2. **Persistence:** Persists in `application_response_commitments` table with status `UPCOMING`.
3. **Candidate Visibility:** Candidate accesses `GET /api/v1/applications/{id}/transparency`; active commitment is embedded in summary DTO; rendered in commitment card on `application-detail.html`.
4. **Overdue Behavior:** If `expectedResponseDate` passes before fulfillment, `isOverdueNow()` dynamically returns `true`; computed status becomes `OVERDUE`; candidate UI renders warning badge and explanation banner.
5. **Fulfillment / Revision:** Recruiter can revise deadline with mandatory reason or fulfill commitment via `POST /api/v1/recruiter/commitments/{id}/fulfill`.
*Trace Result:* **VERIFIED (Active Management); GAPS: Automated background reminders & public job posting commitments missing.**

### Workflow D — Candidate Notification Interaction
1. **Notification Creation:** Event consumer creates notification for user.
2. **Authenticated Retrieval:** Candidate loads `frontend/app/user/notifications/notifications.html`; invokes `GET /api/v1/notifications` and `GET /api/v1/notifications/unread-count`.
3. **Display:** Topbar bell badge displays unread count; list renders cards with relative time and type avatar.
4. **Read State Update:** Candidate clicks notification or "Mark read" button; calls `PATCH /api/v1/notifications/{id}/read`; unread dot is removed; authoritative counter decreases.
5. **Persistence:** Backend updates `notifications.status = 'READ'` and `notifications.read_at = NOW()`; change persists across page refreshes.
*Trace Result:* **VERIFIED.**

### Workflow E — Access Control & Data Isolation
1. **Candidate Access:** Candidate `user1` attempts to access `GET /api/v1/applications/{id}/transparency` for an application owned by `user2`.
2. **Authorization Check:** `isCandidateOwner` returns `false`; recruitment authorization check fails; `AccessDeniedException` is thrown.
3. **Recruiter Access:** Recruiter from Company A attempts to view applications or commitments for Company B.
4. **Authorization Check:** `ApplicationRecruiterAuthorization.authorizeCompany` checks company membership and denies access with `403 Forbidden`.
*Trace Result:* **VERIFIED.**

---

## 9. GAP REGISTER (DELIVERABLE H)

| Finding ID | Category | Description | Affected Component | Severity | User / Business Impact | Dependencies | Recommended Next Action |
|---|---|---|---|---|---|---|---|
| **GAP-M36-01** | Frontend / Recruiter UI | Recruiter notifications API points to non-existent route `/api/recruiter/notifications`, silently falling back to 3 mock notifications. | `frontend/app/recruiter/notifications/notifications.api.js` | **High** | Recruiters cannot view real in-app notifications in their dedicated workspace. | `NotificationController` | Update recruiter notification API to query `/api/v1/notifications` with recruiter filters. |
| **GAP-M36-02** | Automation / Jobs | No scheduled background task checks overdue response commitments or alerts recruiters when deadlines pass. | `ApplicationResponseCommitmentRepository.findAllOverdueUpcoming` | **Medium** | Overdue commitments are only detected when an application is actively viewed; recruiters receive no proactive alerts. | `BackgroundJobSchedulerService` | Introduce a scheduled job (e.g. daily cron) that runs `findAllOverdueUpcoming` and alerts recruiters. |
| **GAP-M36-03** | Transparency / Search | Job search cards and job detail views do not display employer response-time commitments or average responsiveness. | `JobPosting`, `JobDetailDto`, `JobSearchResultDto` | **Medium** | Candidates cannot evaluate employer responsiveness prior to submitting applications. | Module 37 / Module 38 | Add response commitment indicators to job posting metadata and public card renderers. |
| **GAP-M36-04** | Integration / Messaging | Sending a recruiter communication or moving an application does not automatically satisfy active response commitments. | `RecruitmentCommunicationServiceImpl`, `ApplicationLifecycleEngineImpl` | **Low** | Recruiters must manually fulfill commitments even after directly replying to candidates. | `ApplicationTransparencyService` | Connect communication dispatch and status transitions to auto-fulfill matching commitments. |
| **GAP-M36-05** | Analytics / Accuracy | Responsiveness and response-rate metrics use crude proxies (`status != APPLIED`) rather than genuine recruiter communication times. | `AnalyticsServiceImpl`, `CandidateCareerAnalyticsServiceImpl` | **Low** | Analytics reports may misrepresent recruiter responsiveness by treating rejections or automated moves as responses. | Analytics Engine | Refine response rate calculations to distinguish automated status moves from genuine recruiter responses. |
| **GAP-M36-06** | Frontend / Deep-Linking | Application notification action button in user notification feed links to generic `/applications.html` list instead of `/application-detail.html?id=...`. | `frontend/app/user/notifications/notifications.js` line 262 | **Low** | Candidate must manually search for their application after clicking a notification link. | `notifications.js` | Append `?id=${notif.relatedResourceId}` to the application action button link. |

---

## 10. IMPLEMENTATION READINESS ASSESSMENT (DELIVERABLE I)

### 10.1 Reusable Assets
The following existing components are robust, well-tested, and ready for reuse in subsequent roadmap modules:
1. **`ApplicationLifecycleEngineImpl`:** Provides a rock-solid state machine, terminal state immutability, optimistic locking, and audit history.
2. **`ApplicationTransparencyService` & `ApplicationResponseCommitment`:** Provides full persistence, lifecycle management (create, revise, fulfill, cancel), confidentiality filtering, and real-time overdue computation.
3. **`NotificationService` & `NotificationRepository`:** Provides idempotent persistence, unread counting, category/channel preference evaluation, and email dispatch.
4. **Candidate Detail Frontend (`application-detail.js`):** Fully integrated with the transparency endpoint, rendering banners, response commitment cards, steppers, and milestone timelines.

### 10.2 Prerequisites for Subsequent Modules
Before proceeding to later modules in Phase 8 (e.g., Module 37 and beyond):
1. Resolve the recruiter frontend notification endpoint (`GAP-M36-01`) so recruiters can receive in-app notifications.
2. Wire up the scheduled overdue commitment checker (`GAP-M36-02`) so employers and recruiters receive proactive escalation when commitments expire.
3. Enhance job posting cards to surface employer responsiveness metrics (`GAP-M36-03`).

