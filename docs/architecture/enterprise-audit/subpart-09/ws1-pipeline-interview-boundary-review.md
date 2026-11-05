# WS1.2 Pipeline and Interview Boundary Review

## Decision

Do not split application lifecycle, recruitment pipeline, interview, and calendar into separate services now. Pipeline transitions mutate `JobApplication`; interviews require the application to be in INTERVIEW status and map directly to it; interview changes also write calendar records and call notification/event services. These records share one datasource and local transactions. At a future design stage, Job Management may be separated from application lifecycle only after the job counter write and candidate submission contract are removed from cross-owner transactions. Pipeline should remain with Application Lifecycle initially. Interview and Calendar should remain together for the first extraction because of bidirectional imports and direct calendar persistence/provider behavior.

## Pipeline lifecycle ownership

`RecruitmentPipelineServiceImpl` operates on `job_applications`, `application_status_history`, `application_assignment_history`, `candidate_evaluations`, and `recruitment_stages`; it also reads `users`, `companies`/membership, interviews and related counts for boards. Mutations are `@Transactional` and use `CompanyAccessPolicyService`.

| Operation | Entry and authorization | Persistence / event behavior |
|---|---|---|
| Board and stage reads | `RecruitmentPipelineController` class requires recruiter/hiring-manager/company-admin/company-owner/admin/super-admin; methods resolve company from membership. | Read-only repository aggregation across applications, stage config, assignments, evaluations, interviews. Cache use is part of board paths; not a source of authority. |
| Configure stage | `configureStage`; company recruitment access. | Writes `recruitment_stages` (company/job stage configuration) transactionally. This is distinct from application status enum; mapping of arbitrary stage names to fixed status enum is only partially coherent. |
| Move candidate | `moveApplicationStage`; company membership/access, optional expected entity version. | Writes application status and history, outbox event; SHORTLISTED emits an additional event; evicts pipeline cache. No direct notification. Expected version is optional, although entity has JPA `@Version`. |
| Assign/unassign recruiter | `assignRecruiter`, `unassignRecruiter`; validates company access; assignee active and membership role checked for assignment. | Writes application assignment columns and `application_assignment_history`, records outbox event, evicts pipeline cache. |
| Evaluation | Add/update evaluation; candidate role denied and company recruitment access enforced. | Writes `candidate_evaluations`, records outbox event; candidate evaluations cascade-delete with application. |
| Legacy candidate pipeline status | `ApplicationPipelineServiceImpl` | Direct self-owned status transition and event/notification path, separate transition map; see confirmed authorization issue in lifecycle review. |
| Recruiter status | `JobApplicationServiceImpl.updateStatusByRecruiter` | Separate map and additional direct notification + outbox/event/cache behavior. |
| Admin shortcuts | `advanceStage`, `rejectApplication`, `updateStatusAdmin` | Direct updates; observed methods omit history/outbox for some state changes. |

The transition validator in `RecruitmentPipelineServiceImpl` checks terminal/withdrawn/rejection conditions but not a full from→to graph. `JobApplicationServiceImpl` and `ApplicationPipelineServiceImpl` each have different explicit maps. A single canonical transition policy is not established.

## Interview lifecycle and calendar integration

`Interview` has a required `ManyToOne` to `JobApplication`; `JobApplication` has a cascading/orphan-removing interview collection. SQL has `interviews.application_id` FK with `ON DELETE CASCADE`. Interview statuses are SCHEDULED, RESCHEDULED, COMPLETED, CANCELLED, NO_SHOW.

| Operation | Preconditions and changes | Transaction, event, calendar and notification behavior |
|---|---|---|
| Create | Application must be INTERVIEW; schedule conflict checked. | Transaction writes interview + history, creates/updates calendar event and participants (best effort), publishes interview-created event synchronously, sends scheduled notification/reminders. Optional meeting generation may call Google/Microsoft APIs inline. |
| Update details | Resolves interview for applicant/interviewer/admin/company member; validates meeting data and conflicts if duration changes. | Transaction updates interview and linked calendar event; event sync exceptions caught/logged. Regenerate meeting can call provider. |
| Reschedule | Only SCHEDULED/RESCHEDULED. Writes RESCHEDULED and history. | Transaction updates calendar event to SCHEDULED, invalidates/recreates reminders, notifies reschedule, publishes event through history helper. |
| Cancel | Only SCHEDULED/RESCHEDULED. Writes CANCELLED and meeting status. | Transaction updates calendar row cancelled, invalidates reminders and notifies; publishes event synchronously. |
| Complete / no-show | Only active statuses; writes COMPLETED or NO_SHOW and history. | Completion syncs calendar; no-show uses calendar cancellation path. Completion event emitted via history helper. |
| Submit feedback | Checks one evaluation by interview/user in application code; computes score, writes evaluation, marks interview COMPLETED without validating its prior status, and records history with a hard-coded previous status of SCHEDULED. | One transaction; event publish. Unique DB constraint for duplicate evaluation was not verified. Feedback submit path does not visibly call calendar completion helper. |

Calendar synchronization is not event-driven in these methods: `InterviewServiceImpl` directly saves `CalendarEvent` and participants. Calendar sync helper catches exceptions and returns, which looks best-effort, but a persistence error can mark a joined transaction rollback-only. The entity-level interview/calendar association and V29 schema should be checked for exact uniqueness and delete rules before moving either side.

`CalendarMeetingServiceImpl` can create real Google Calendar/Meet or Microsoft Teams resources when connected provider credentials/config are active. These network calls are not rolled back with the database. Provider request IDs are randomized in the observed Google call; retry idempotency and cleanup after local rollback are not proven.

## Notifications, event delivery, retries

- Interview `recordHistory` saves history and calls `DomainEventPublisher` within the service transaction. `DomainEventPublisherImpl` saves outbox + webhook delivery and synchronously publishes Spring event; notification listener runs synchronously and catches its own failures.
- Calendar notifications create notifications through `NotificationService`; methods are transactional. Reminders are persisted/scheduled via calendar reminder data and background schedulers. Mail/provider transport may happen through notification/email code outside the domain DB's rollback guarantees.
- `ReliableOutboxEventPublisher` is a scheduled local relay with claim/retry behavior; it does not create a process boundary or guarantee exactly-once consumer side effects.
- Interview create/reschedule/cancel/completion does not update the parent application status in the inspected service methods. There is no confirmed post-commit automation that advances it.

## Boundary candidates

| Candidate | Current authoritative data | Cross-boundary reads/writes today | Boundary recommendation/prerequisites |
|---|---|---|---|
| Job Management | `job_postings`, forms/versions are plausible records, but `JobPosting` entity/repository currently under superadmin and written by company, recruiter, superadmin, moderation, verification and application code. | Application transaction reads job and increments its counter; company/admin controllers and analytics/search/recommendation read job. | Do not split until one owner controls every `job_postings` write, application submit no longer performs a cross-owner count write, job visibility/tenant APIs and versioned contracts exist, and cache/read projections are specified. |
| Application Lifecycle | `job_applications`, status/assignment history, evaluations are plausible aggregates. | Reads `users`, jobs, forms, resumes; shares atomic updates with history and job count; interview FK/cascade and analytics queries. | Keep pipeline with it initially. Define canonical actor-aware state machine, DB duplicate/idempotency policy, query/event contracts, retention and FK/cutover plan. |
| Recruitment Pipeline | Stages/assignment/evaluation processes, some own tables. | Directly mutates application status and reads/writes application aggregates. | Keep inside application boundary until status owner and history/event policy are canonical. Separate configurable stage definitions only if a real owner/API need is established. |
| Interview and Calendar | Interview/status/evaluation; calendar event/reminder/participant/provider connection data. | Interview references application and calendar directly; calendar code references interview. User/company membership, notification and provider dependencies. | Keep together initially. A later split requires stable application read/API contract, idempotent schedule/reschedule/cancel commands, durable provider reconciliation and compensation, tenant-aware participant authorization. |
| Notifications / event delivery | Notification records/preferences; outbox/event delivery has separate tables. | Synchronous notifications and events are called from application/pipeline/interview transactions. | Delivery can become an asynchronous service only after event schema, outbox ownership, post-commit/replay semantics, idempotency and PII limits are agreed. |

## Evidence still required

- Product owner decision on candidate status update/reopen permissions and canonical application transition graph.
- Company/recruiter/interviewer authorization matrix and tenant-safe ID-based ownership in interview access helpers.
- Full repository/query and endpoint consumer map for pipeline/interview/calendar data; deployed FK/index catalog and unique constraints.
- PostgreSQL concurrency, transaction rollback, and outbox replay tests; calendar provider sandbox tests with retry and cleanup.
- Confirmed production event handlers, webhook delivery contracts, reminder schedulers, external provider config and failure monitoring.
- Named owner, retention/privacy policy, API compatibility contract, independent deploy/backup/rollback process before Module 06.

Source references include `RecruitmentPipelineServiceImpl`, `JobApplicationServiceImpl`, `ApplicationPipelineServiceImpl`, `InterviewServiceImpl`, `InterviewController`, `CalendarMeetingServiceImpl`, `CalendarNotificationServiceImpl`, `DomainEventPublisherImpl`, `ReliableOutboxEventPublisher`, entities `JobApplication`/`Interview`/`CalendarEvent`, SQL `schema.sql`, V29, V68 and V69; see lifecycle and counter review for detailed method and test paths.
