# WS1 Workflow Ownership Trace: Candidate Job Application

**Chosen workflow:** `POST /api/applications/jobs/{jobId}/apply` (also `/api/applications/v1/jobs/{jobId}/apply`). It is a high-value boundary probe because a single service transaction reads user, job, form and resume data; writes application, history and job counters; then touches notification, outbox/domain event and cache systems.

## End-to-end path

`SecurityConfig` requires authentication for `/api/applications/**`. `JobApplicationController.applyForJob` obtains `UserPrincipal.getUsername()` and passes it with the job ID and request to `JobApplicationService.applyForJob`. The principal is the candidate identity; the request cannot choose another user ID. The method in `JobApplicationServiceImpl` is `@Transactional`.

| Order / method | Repository/table activity | Transaction | Tenant / authorization | Side effects and dependencies |
|---|---|---|---|---|
| Controller `applyForJob` | None. | Enters proxied service transaction. | Authenticated principal required; username passed as identity. Company tenant membership is not required for candidate submission. | Returns HTTP 201 response. |
| `findUserByEmail(userEmail)` | Reads `users` through user repository. | Same transaction. | Resolves candidate from authenticated username/email. | Supplies canonical user ID. |
| `jobPostingRepository.findById(jobId)` and eligibility checks | Reads `job_postings`. | Same transaction. | Job is authoritative for company ID and displayed snapshot; accepts `ACTIVE`/`PUBLISHED`, rejects expired parseable deadline. | No direct guard call. Candidate may apply across companies to published jobs by design. |
| Duplicate check | Reads `job_applications` by job, user, and status excluding withdrawn/rejected. | Same transaction. | Candidate ID comes from principal. | Check-then-insert. V68 creates `idx_job_applications_active_dup` on `(job_id,user_id)` with a partial status predicate, but it is a non-unique index, not a DB uniqueness invariant. Concurrent duplicate behavior remains possible absent another constraint/isolation mechanism. |
| Dynamic form lookup/validation (optional provider) | Reads `job_forms` and `job_form_versions` through `DynamicJobFormServiceImpl`. | Read-only service methods join the active transaction. | Resolves published form for the job; validates and sanitizes answers. | If the optional provider is absent, validation is skipped; confirm bean/profile policy before treating it as a guaranteed invariant. |
| Resume lookup | Reads `user_documents` by document ID + user ID + active flag, or candidate primary active document. | Same transaction. | Prevents selecting another user's resume. A resume is required only if the job says so. | Stores resume document ID, not document contents. |
| Application save | Writes `job_applications`; stores user relation, job/company scalar IDs and snapshots, status, resume/form references and answers. | Same transaction. | `company_id` is copied from persisted job, not request. | Entity also maps status history, evaluation and interview collections with cascade/orphan removal; interview lifecycle is structurally coupled. |
| Status history save | Writes `application_status_history`, linked to application and candidate user. | Same transaction. | Actor role `CANDIDATE`. | Initial `APPLIED` history row. |
| Job count update | Updates `job_postings.applications_count` via `JobPostingRepository.save`. | Same transaction as application and history. | Cross-context write by application service to job-posting record. | `JobPosting` has no observed `@Version`; concurrent increment/lost update behavior is a risk requiring focused concurrency and schema review. |
| Direct notification | `NotificationServiceImpl.createNotification` reads user/preferences and may write `notifications`. | `REQUIRED` by default joins the caller transaction; call is caught by the application service. | Recipient is the authenticated candidate. | Error is swallowed/logged, so notification is best-effort. Email preference branch can dispatch email; external durability/transaction timing requires separate tracing. |
| Transactional outbox envelope | Writes `outbox_events` through `TransactionalOutboxService.recordEnvelope`, which is `REQUIRED`. | Joins application transaction. | Envelope tenant ID is copied from `app.companyId`; global event consumer still receives candidate PII fields. | Payload contains candidate email/name, resume ID, job and company data. Outbox is atomic with DB commit when service is available. Provider is optional. |
| Legacy domain event | `domainEventPublisher.publish(APPLICATION_STATUS_CHANGED, ...)`; `DomainEventPublisherImpl` persists a second `outbox_events` row, enqueues webhook delivery, then synchronously publishes Spring `DomainEvent`. `NotificationEventConsumer` listens synchronously and calls notification service with an idempotency key. | Publisher's transactional work joins current transaction if invoked through its Spring proxy. | Payload includes the same application data; event type is status-changed for submission. | Failure is caught/logged by application service. Separate explicit envelope and legacy event are both produced when providers exist. `ReliableOutboxEventPublisher` also polls pending rows every five seconds and dispatches them to configured local transports; it is not a broker. Direct notification plus event-driven notification may both occur, with only the latter using event-derived idempotency. |
| Cache eviction | Evicts application and dashboard keys through Spring `CacheManager`. | Not part of relational transaction. | Keys include candidate, company and job IDs. | Cache eviction failure is not compensated by DB rollback; stale-cache window is possible. |

## Tables and ownership evidence

| Table | Use in this workflow | Observed model/writer relationship |
|---|---|---|
| `users` | Read candidate; FK target for application/history/notification. | Auth/user authority is outside application module. |
| `job_postings` | Read job and write application count. | `JobPosting` entity is under `modules/superadmin`; company and super-admin services also write it. This is a demonstrated multi-context table. |
| `job_forms`, `job_form_versions` | Optional reads and validation. | Job form module. |
| `user_documents` | Read candidate-owned resume. | User module. |
| `job_applications` | Insert application. | Application lifecycle module; `job_id`, `company_id`, `resume_document_id`, `form_version_id` are scalar columns in entity. |
| `application_status_history` | Insert initial history. | Application lifecycle module; FK to `job_applications` and `users`. |
| `notifications` | Best-effort insert. | Notification module. |
| `outbox_events` | Insert envelope and potentially legacy domain event. | Automation/event infrastructure. |

`schema.sql` also shows an FK from `interviews.application_id` to `job_applications.id` with `ON DELETE CASCADE`. This is a direct relational coupling for later application/interview lifecycle and deletion semantics, even though this submission path does not insert interviews.

## Method-level ownership summary

| Method | Reads | Writes | Transaction boundary | Tenant check | Side effects / dependencies |
|---|---|---|---|---|---|
| `JobApplicationController.applyForJob` | None directly. | None directly. | No method transaction; calls proxied service. | Authenticated principal is required by security config; candidate company membership is not required. | Forwards principal username and request. |
| `JobApplicationServiceImpl.applyForJob` | `users`, `job_postings`, `job_applications`, optional `job_forms`/`job_form_versions`, `user_documents`. | `job_applications`, `application_status_history`, `job_postings`; delegates `notifications`, one explicit outbox envelope, legacy domain event/outbox and webhook enqueue. | `@Transactional`; delegated default `REQUIRED` services join unless they explicitly change propagation. | No `TenantDataIsolationGuard`; candidate identity and owned resume are checked; company ID from job row. | Notification, Spring event/listener, webhook enqueue, outbox, cache invalidation. |
| `findUserByEmail` (service helper) | `users`. | None. | Called inside apply transaction. | Uses principal-derived email. | Establishes canonical candidate entity. |
| `DynamicJobFormServiceImpl.getPublishedVersionForJob` | `job_forms`, `job_form_versions`. | None. | `@Transactional(readOnly = true)`; joins outer transaction under default REQUIRED. | Form version resolved for target job. | Optional provider means absence bypasses form validation. |
| `DynamicJobFormServiceImpl.validateSubmission` | Version/form/question definitions. | None. | `@Transactional(readOnly = true)`; joins outer transaction by default. | Validates submitted answers against published version. | Returns sanitized answer map; serialization errors in caller become `{}`. |
| `NotificationServiceImpl.createNotification` | `users`, preferences, existing idempotency key when supplied. | `notifications`; may call email delivery pathway. | `@Transactional` default REQUIRED; invoked inside apply transaction and exceptions are caught by caller. | Recipient user ID is candidate ID from service. | Direct call has no idempotency key; event-consumer notification does. |
| `TransactionalOutboxService.recordEnvelope` | None material to business path. | `outbox_events`. | `Propagation.REQUIRED`. | Envelope tenant ID is job company ID copied from application. | Durable row for scheduled local outbox publisher. |
| `DomainEventPublisherImpl.publish` | None material to business path. | `outbox_events`; webhook delivery rows via enqueuer. | `@Transactional` default REQUIRED. | Legacy event carries event tenant metadata if set; this call populates payload but does not set tenant explicitly in shown builder. | Synchronously publishes Spring event; synchronous notification listener can execute before outer commit. |
| `NotificationEventConsumer.handleDomainEvent` | Event payload only; delegated notification service reads DB. | Delegated `notifications`. | Listener method has no transaction annotation; service method opens/joins transaction depending on event call context. | Uses event `userId`; no tenant guard. | Synchronous `@EventListener`, catches/logs notification exceptions. |
| `JobApplicationServiceImpl.evictApplicationCaches` | Cache manager/cache handles. | Cache evictions only. | Not a relational transaction participant. | Cache keys include candidate/company/job. | Cache invalidation after writes; no durable retry is shown here. |

Direct effects are observed in source. Exact transaction joining, email transport behavior, listener registration order and deployed outbox worker configuration still require runtime verification.

## Atomicity and externally visible behavior

Within the local relational transaction, application insert, initial history, job counter update, explicit `REQUIRED` envelope, and legacy event/outbox registration are intended to commit or roll back together. The two outbox producer paths can create two rows per submit. Notification creation also normally joins the transaction, but its exception is swallowed; a database error can still mark a joined transaction rollback-only depending on exception/transaction behavior. `dispatchEmailNotification` is called synchronously by notification creation; inspect its implementation/transport configuration before assuming an email is transactionally reversible. Cache eviction is outside the DB transaction. Synchronous Spring listeners and webhook delivery registration are not external email delivery, but any transport invoked inline can outlive a DB rollback.

The repository test `JobApplicationLifecycleIntegrationTest` covers successful service call, duplicate validation, job status/deadline, form validation and foreign-resume rejection. It mocks dependencies and directly calls the service; it does not prove PostgreSQL constraints, concurrent submission behavior, HTTP security filtering or rollback atomicity. Tests were not run for this documentation-only review.

## Source locations

- `src/main/java/com/hyrrapp/config/SecurityConfig.java` — `/api/applications/**` authenticated rule.
- `src/main/java/com/hyrrapp/modules/application/controller/JobApplicationController.java` — route and principal forwarding.
- `src/main/java/com/hyrrapp/modules/application/service/impl/JobApplicationServiceImpl.java` — `applyForJob`, `publishApplicationOutboxEvent`, `evictApplicationCaches`.
- `src/main/java/com/hyrrapp/modules/application/entity/JobApplication.java` — application entity and interview/history/evaluation mappings.
- `src/main/java/com/hyrrapp/modules/superadmin/entity/JobPosting.java` and `src/main/java/com/hyrrapp/modules/company/service/impl/CompanyJobServiceImpl.java` — shared job row and additional writers.
- `src/main/java/com/hyrrapp/modules/automation/service/TransactionalOutboxService.java`, `src/main/java/com/hyrrapp/modules/notification/service/impl/NotificationServiceImpl.java`, `src/main/java/com/hyrrapp/modules/jobs/form/service/impl/DynamicJobFormServiceImpl.java`.
- `src/main/java/com/hyrrapp/modules/automation/event/impl/DomainEventPublisherImpl.java`, `src/main/java/com/hyrrapp/modules/automation/service/ReliableOutboxEventPublisher.java`, `src/main/java/com/hyrrapp/modules/notification/service/NotificationEventConsumer.java` — local event and outbox delivery path.
- `src/main/resources/schema.sql` — application/history/interview/notification/outbox/job/document table declarations; `src/main/resources/db/manual/V66_1__job_management_dynamic_form_engine.sql` — form DDL; `src/main/resources/db/manual/V68_1__job_application_lifecycle_enhancements.sql` — application columns, FKs and non-unique active-duplicate index.
- `src/test/java/com/hyrrapp/modules/application/JobApplicationLifecycleIntegrationTest.java` — service-level test boundaries.
