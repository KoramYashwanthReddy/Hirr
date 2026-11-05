# WS1.2 Application Lifecycle Ownership Review

**Scope:** application submission, candidate withdrawal, status transitions, recruiter pipeline operations, and their interview/event dependencies. Based on current source and repository tests; no production database or traffic was inspected.

## Decision summary

- Application, recruitment pipeline, and interview scheduling are tightly coupled through application status, direct JPA relationships, shared transactions, and synchronous service/event calls. Keep these as modular-monolith capabilities for now.
- `job_applications` and its history/assignment/evaluation records are operated on from multiple service implementations. A single authoritative application lifecycle writer is not enforced by the current package structure.
- **Confirmed authorization defect requiring a narrow code change and regression tests:** authenticated `/api/applications/{id}/status` delegates to `ApplicationPipelineServiceImpl.updateStatus`, which verifies that the application belongs to the current user but applies a transition map containing recruiter-only outcomes (including `HIRED`) without checking actor role. The documented method also allows a user to reject or reopen their own application. No code was changed; the remediation is proposed below for review.
- **Confirmed counter-integrity issue requiring input hardening:** legacy `RecruiterController.createJob` accepts the JPA `JobPosting` entity as the request body and saves it without resetting `applicationsCount`; an authorized company recruiter can submit a forged starting counter. No code was changed; a DTO/server initialization fix is proposed in the counter review.
- Several alternate status routes apply different state rules and emit different history/events/notifications. Consolidate only after role and lifecycle semantics are agreed.

## Workflow inventory

| Capability | State in code | Entry point and implementation | Notes |
|---|---|---|---|
| Candidate job application | Implemented | `JobApplicationController.applyForJob` → `JobApplicationServiceImpl.applyForJob` | Authenticated candidate, ACTIVE/PUBLISHED job, duplicate query, optional dynamic form validation, user-owned resume, writes application/history/job counter. |
| Legacy/free-form application | Implemented | `JobApplicationController.createApplication` → `JobApplicationServiceImpl.createApplication` | Candidate can enter company/job text without a `job_postings` relation; saves application/history and direct notification/domain event; does not increment job counter. |
| Candidate withdrawal | Implemented in two paths | `JobApplicationController.withdrawApplication` → `JobApplicationServiceImpl.withdrawApplication`; `ApplicationPipelineController` also exposes service withdrawal | Own application only in the candidate service; rejects already withdrawn, rejected, hired. Writes status/history/outbox/cache; counter is unchanged. |
| Candidate status update/reopen | Implemented, role policy defective/ambiguous | `ApplicationPipelineController` → `ApplicationPipelineServiceImpl` | Own-record lookup only. Generic update map permits statuses beyond candidate actions. Reopen accepts REJECTED/WITHDRAWN to APPLIED. |
| Recruiter status update | Implemented | `RecruiterJobApplicationController.updateStatus` → `JobApplicationServiceImpl.updateStatusByRecruiter` | Controller allows recruiter, hiring manager, company admin, admin, super-admin (not company owner in class annotation); service checks company membership/access when company ID is present and has a separate transition map. |
| Pipeline stage movement | Implemented | `RecruitmentPipelineController.moveStage` → `RecruitmentPipelineServiceImpl.moveApplicationStage` | Class-level role gate plus company recruitment access, optional expected version, application/history/outbox writes and cache invalidation. Transition validator is less restrictive than the other maps. |
| Admin status operations | Implemented | `AdminJobApplicationController` → `advanceStage`, `rejectApplication`, `updateStatusAdmin`, `deleteApplicationAdmin` | Admin-only controller. Some methods update status without writing history, validating transitions, emitting an event, or updating the counter. |
| Recruiter assignment/evaluation | Implemented | `RecruitmentPipelineServiceImpl.assignRecruiter`, `unassignRecruiter`, `addEvaluation`, `updateEvaluation` | Writes application assignment fields, assignment history/evaluation, outbox records; not a separate aggregate transaction. |
| Interview creation and scheduling | Implemented | `InterviewController` → `InterviewServiceImpl.createInterview` | Requires application status INTERVIEW; interview, history, calendar event/participants and notifications are touched from one transaction path. Meeting link generation may call provider APIs. |
| Interview reschedule/cancel/complete/no-show | Implemented | Corresponding `InterviewServiceImpl` methods | Active-state validation, interview/history changes, calendar-row synchronization; notifications on reschedule/cancel. Completion/no-show have different side effects. |
| Interview feedback | Implemented, transition validation incomplete | `InterviewServiceImpl.submitEvaluation` | Duplicate check is application-level; writes evaluation and sets interview COMPLETED without checking its current status. It records history with `previousStatus=SCHEDULED` even if the persisted interview was RESCHEDULED/CANCELLED/NO_SHOW. Unique DB enforcement was not established. |
| Interview-to-application automatic advancement | Not found in inspected service path | — | Completion emits an interview event but does not directly update `JobApplication.status`; static admin UI text describes automated behavior but is not implementation evidence. |

## Application transition rules and route discrepancies

`ApplicationStatus` contains `APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`, and `WITHDRAWN`. These are not controlled by one shared transition policy.

| Path | Observed transition policy | Actor check | Records/effects |
|---|---|---|---|
| Candidate `ApplicationPipelineServiceImpl.updateStatus` | APPLIED→SCREENING/SHORTLISTED/REJECTED/WITHDRAWN; SCREENING→APPLIED/SHORTLISTED/INTERVIEW/REJECTED/WITHDRAWN; SHORTLISTED→SCREENING/INTERVIEW/OFFER/REJECTED/WITHDRAWN; INTERVIEW→SCREENING/SHORTLISTED/OFFER/REJECTED/WITHDRAWN; OFFER→INTERVIEW/HIRED/REJECTED/WITHDRAWN; HIRED→REJECTED; REJECTED/WITHDRAWN terminal. | Requires only authenticated user and `findByIdAndUserId`. No role check. This makes candidate self-promotion through intermediate transitions to HIRED possible. | Saves `job_applications`, `application_status_history`; calls notification and `DomainEventPublisher` synchronously. No counter update. |
| Candidate `reopenApplication` | REJECTED or WITHDRAWN→APPLIED. | Self-owned application only; candidate endpoint. | Saves status/history and event; no counter or cache update observed in this method. Business approval semantics are not established. |
| Recruiter `updateStatusByRecruiter` | APPLIED→SCREENING/SHORTLISTED/REJECTED; SCREENING→APPLIED/SHORTLISTED/INTERVIEW/REJECTED; SHORTLISTED→SCREENING/INTERVIEW/OFFER/REJECTED; INTERVIEW→SCREENING/SHORTLISTED/OFFER/REJECTED; OFFER→INTERVIEW/HIRED/REJECTED; HIRED→REJECTED; REJECTED/WITHDRAWN terminal. | Class-level `@PreAuthorize` and service company access policy. If the application has null `companyId`, the service skips company membership check. | Saves application/history; direct best-effort notification; explicit envelope + legacy domain event; cache eviction. |
| Recruiter `moveApplicationStage` | Rejects moves out of HIRED/WITHDRAWN; rejects target WITHDRAWN; requires reason for REJECTED. It otherwise does not enforce adjacency from a declared transition graph. | Pipeline controller role gate plus `enforceRecruitmentAccess` for application company. | Saves application/history and outbox event; SHORTLISTED emits an additional event; evicts pipeline cache. No direct notification. `expectedVersion` is optional; JPA `@Version` remains enabled on application entity. |
| Admin `advanceStage` / `rejectApplication` / `updateStatusAdmin` | Advance changes APPLIED→SCREENING→INTERVIEW→OFFER; other states stay as-is. Reject/updateStatusAdmin assign the requested state directly. | Admin-only controller. | Saves `job_applications`; reviewed methods do not save status history or publish status event. |

**Confirmed defect proposal (not applied):** add actor-aware authorization to the candidate status endpoint/service. Candidate actions should use the existing withdrawal endpoint and any explicitly approved candidate-only transitions; recruiter/admin transitions must require their current role and company access policy. Add controller/service tests proving a candidate cannot set SCREENING, SHORTLISTED, INTERVIEW, OFFER, HIRED, or REJECTED, while self-withdrawal remains available and authorized recruiter transitions still work. Confirm whether candidate reopening is a product requirement before retaining it. Do not rely solely on `@PreAuthorize` on the generic controller if the service is callable from other paths.

For the separate job counter input issue, proposed narrow remediation is to stop binding `JobPosting` directly for job creation and/or force server-owned counter fields to zero; add a test that attempts to submit a nonzero count. That change is documented in [the counter review](ws1-job-counter-consistency-review.md) and is not applied here.

## Data ownership and transaction map

| Method / path | Reads | Writes | Transaction | Tenant/actor check | Side effects |
|---|---|---|---|---|---|
| `JobApplicationServiceImpl.applyForJob` | `users`, `job_postings`, `job_applications`, optional `job_forms`/`job_form_versions`, `user_documents` | `job_applications`, `application_status_history`, `job_postings.applications_count`, optionally notification/outbox/webhook delivery | `@Transactional` | Authenticated candidate identity; resume constrained to candidate; job company ID loaded from persisted job. | Notification, envelope, legacy event, webhook enqueue, cache eviction. |
| `JobApplicationServiceImpl.withdrawApplication` | `users`, owned `job_applications` | `job_applications`, `application_status_history`, outbox records | `@Transactional` | `findByIdAndUserId` | Envelope plus legacy event; cache eviction. No counter decrement. |
| `JobApplicationServiceImpl.updateStatusByRecruiter` | `users`, application, membership/access policy | `job_applications`, `application_status_history`, notifications, outbox, webhook delivery | `@Transactional` | Company checks conditional on non-null application company ID; role at controller | Direct notification caught/logged; synchronous event; cache eviction. |
| `ApplicationPipelineServiceImpl.updateStatus` / `withdrawApplication` / `reopenApplication` | `users`, candidate-owned application | `job_applications`, `application_status_history`, notifications for updateStatus; domain-event/outbox records | `@Transactional` | Candidate ownership only; no role check on updateStatus | Synchronous event publisher, notification on updateStatus; no explicit counter/cache action. |
| `RecruitmentPipelineServiceImpl.moveApplicationStage` | user, application, company membership/access policy | `job_applications`, `application_status_history`, `outbox_events` | `@Transactional` | Explicit company recruitment permission | Stage event(s), pipeline cache eviction. |
| Interview lifecycle methods | user, application, interview, status history, evaluations, conflict/calendar/availability data | `interviews`, `interview_status_history`, `interview_evaluations`, `calendars`, `calendar_events`, `calendar_participants`, notifications/reminders as applicable, outbox/webhook | `@Transactional` per mutating service method | Principal user plus applicant/interviewer/admin/company-member logic; company-member matching in helper uses company name and active membership, not a shared company-ID policy. | Synchronous domain events, DB calendar sync, reminder/notification calls, optional provider API call. |

## Notification, event, cache and failure behavior

- Application status flows are inconsistent: some notify directly, some only publish an event, and pipeline stage movement records outbox events without a direct notification.
- `DomainEventPublisherImpl.publish` is `@Transactional`, saves an outbox row, enqueues webhook delivery, then synchronously publishes a Spring event. `NotificationEventConsumer` is a synchronous `@EventListener`, not an after-commit listener. A listener/transport side effect can run before the outer transaction commits.
- The reliable outbox worker polls pending events and retries/dead-letters locally; it does not prove exactly-once external delivery. Consumers must tolerate replay. `TransactionalOutboxService.recordEnvelope` maps unknown event names to `SCHEDULED`; `job_application.submitted`/`withdrawn` therefore need event-type contract verification.
- Direct notification and event-driven notification can both happen in some paths. Notification errors are caught by callers, but nested REQUIRED transactional exceptions can still mark the shared transaction rollback-only. “Caught” is not proof of transaction isolation.
- Interview calendar synchronization writes calendar rows in the same transaction and catches exceptions. Provider-generated meeting calls may perform external work within the interview transaction and cannot be undone by a database rollback. Failure/retry reconciliation is not established.
- Application cache evictions occur after writes without a durable retry record. Interview-specific cache interactions were not found in the traced lifecycle methods.

## Authorization and tenant findings

- `/api/applications/**` is authenticated; the candidate-owned application controller passes principal email. The candidate generic status endpoint has the authorization defect described above.
- Recruiter and pipeline controllers have class-level role gates. The recruiter controller's role set differs from pipeline (company owner omitted in recruiter applications class), while service access-policy checks vary.
- `TenantContextFilter` does not require a company tenant for all `/api/applications` and `/api/interviews` requests. Recruiter operations should derive company scope from the resource and validate active membership; do not rely on a nullable tenant guard.
- `InterviewServiceImpl.findApplicationByIdAndUser`/`findInterviewByIdAndUser` permits direct applicant, assigned interviewer (interview), global admin, or any active member whose company name matches the application company name. Name matching is not a stable tenant key and member role is not filtered in that helper. Confirm intended candidate/recruiter/interviewer visibility before hardening.

## Evidence references

- `src/main/java/com/hyrrapp/modules/application/controller/ApplicationPipelineController.java`, `JobApplicationController.java`, `RecruiterJobApplicationController.java`, `RecruitmentPipelineController.java`, `AdminJobApplicationController.java`.
- `src/main/java/com/hyrrapp/modules/application/service/impl/ApplicationPipelineServiceImpl.java`, `JobApplicationServiceImpl.java`, `RecruitmentPipelineServiceImpl.java`.
- `src/main/java/com/hyrrapp/modules/application/entity/JobApplication.java`, `ApplicationStatus.java`, `ApplicationStatusHistory.java`, `RecruitmentStage.java`, `CandidateEvaluation.java`.
- `src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java`, `src/main/java/com/hyrrapp/modules/interview/service/impl/InterviewServiceImpl.java`, `src/main/java/com/hyrrapp/modules/interview/entity/Interview.java`, `InterviewStatusHistory.java`, `InterviewEvaluation.java`.
- `src/main/java/com/hyrrapp/modules/automation/event/impl/DomainEventPublisherImpl.java`, `modules/automation/service/TransactionalOutboxService.java`, `ReliableOutboxEventPublisher.java`, `modules/notification/service/NotificationEventConsumer.java`.
- Tests: `src/test/java/com/hyrrapp/modules/application/JobApplicationLifecycleIntegrationTest.java`, `RecruitmentPipelineIntegrationTest.java`, `src/test/java/com/hyrrapp/modules/application/service/ApplicationPipelineServiceTest.java`, `src/test/java/com/hyrrapp/modules/interview/service/InterviewServiceTest.java`, `src/test/java/com/hyrrapp/modules/interview/RecruiterInterviewWorkflowIntegrationTest.java`.

## Existing test coverage and execution

- `ApplicationPipelineServiceTest` and `RecruitmentPipelineIntegrationTest` exercise allowed/invalid service transitions, optimistic-lock failure and pipeline role/business cases. They do not establish HTTP role authorization for the generic candidate status route.
- `JobApplicationLifecycleIntegrationTest` covers apply validation, duplicate sequential check, job availability, dynamic form and resume ownership using test doubles; it does not exercise concurrent submissions or database counter consistency.
- `InterviewServiceTest` covers application INTERVIEW prerequisite, scheduling conflict and interview status operations. `RecruiterInterviewWorkflowIntegrationTest` includes tenant access and schedule/reschedule/cancel/complete workflow cases. Neither proves external provider rollback or PostgreSQL concurrency.
- Focused Maven test execution was attempted, but Maven stopped before test discovery because it could not create `C:\.m2\repository` (`LocalRepositoryNotAccessibleException`). No tests ran. No PostgreSQL/Redis/provider environment was exercised.

## Limits

This review did not inspect a live PostgreSQL catalog, production tenant configuration, provider accounts, or production events. The working tree is already dirty on branch `main`; starting `git status --short --untracked-files=all` returned 1,016 entries. This task made documentation changes only. No production behavior or runtime deployment is inferred from tests alone.
