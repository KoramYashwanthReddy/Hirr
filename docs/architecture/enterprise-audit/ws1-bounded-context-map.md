# WS1 Bounded Context and Dependency Map

**Snapshot:** 2026-10-22, branch `main`. This is a source inventory of the current modular monolith. `CONFIRMED` means directly visible in source/configuration; `PARTIALLY CONFIRMED` means package/API exists but call paths, completeness, or runtime behavior need verification; `PROPOSED` means a target ownership recommendation.

Companion documents: [table ownership inventory](ws1-table-ownership-inventory.md), [transaction and tenant policy map](ws1-transaction-and-tenant-policy-map.md), and [decisions and open questions](ws1-decisions-and-open-questions.md).

## Executive summary

HirrApp is one Java 21/Spring Boot application, one Maven artifact, one Spring context, one JPA persistence unit and one datasource. Business packages are useful module candidates, but they are not independently built, secured, deployed or data-owned services. The live roadmap matrix rates 0 PASS, 36 PARTIAL, 2 FAIL and 2 BLOCKED; Modules 06 and 13 remain FAIL.

The most defensible current modules are cohesive subdomains that already own local entities/services and have API/test coverage, particularly dynamic forms, application lifecycle, interview/calendar scheduling, notification delivery, workflow automation, integration/webhook, and billing lifecycle. They still have broad direct imports into `auth`, `company`, `superadmin`, and each other. Keep them as modular-monolith packages while enforcing owner APIs and single-writer rules. Do not split databases or build artifacts yet.

The highest coupling clusters are: (1) auth/company/user/profile/tenant; (2) jobs/application/pipeline/interview/calendar; (3) billing/entitlements/superadmin; (4) automation/eventbus/notification/email/webhook/integration; and (5) analytics/search/recommendation read paths. Lexical package import counts reveal cycles but are not a substitute for method-level dependency/call analysis.

## Current architecture classification

| Capability | Evidence | Classification |
|---|---|---|
| Single application/build | Root `pom.xml` has one artifact, no reactor `<modules>`; `HyrrAppApplication` bootstraps the application. One `Dockerfile` image. | **CONFIRMED** |
| Logical package boundaries | `src/main/java/com/hyrrapp/modules/**` has capability packages; entities/repositories/services remain in the same scan and persistence unit. | **CONFIRMED** packages; **PROPOSED** contexts |
| Database ownership | `application*.yaml`, `schema.sql`, and 66 `db/manual/*.sql` scripts; one datasource and shared JPA. | **CONFIRMED** shared database; per-context write authority **UNKNOWN** |
| Internal HTTP | `common/communication/**` endpoint resolver/client/security; only gateway forwarding consumes client factory and gateway routes default local. | **PARTIALLY CONFIRMED** scaffolding; no deployed remote participant |
| Events | `EnterpriseEventBus`, Spring events, transactional outbox/inbox, and webhook enqueue path exist. | **CONFIRMED** local mechanisms; broker-backed integration absent |
| Tenant/security | JWT filter, tenant context/authorization filter, company membership and method/resource checks are present. Coverage is not uniform by controller or worker. | **PARTIALLY CONFIRMED**; policy audit open |

## Bounded-context catalogue

The catalogue is capability-oriented. Entity names are representative; the exhaustive `@Entity`/repository scan is in [the table ownership inventory](ws1-table-ownership-inventory.md). API route examples are base mappings inspected in controllers, not a complete endpoint contract.

| Candidate context | Responsibility and implementation | Entities / services and API examples | Dependencies and persistence | Events, tenant, tests | Proposed boundary / confidence |
|---|---|---|---|---|---|
| Identity and access management | Authentication, sessions, JWT, OAuth, OTP/2FA, role principals: `modules/auth/**`, `modules/identity/**`. | `User`, `RefreshToken`, `ExternalIdentity`, identity provider configuration; `AuthController` `/api/auth`, `IdentityController` `/api/v1/identity`. | Strong dependency on company/membership for tenant and identity provider scope; Redis token blacklist/config. Shared DB. | Auth/OAuth/role and tenant tests exist. Tenant resolution runs after principal authentication. **No identity domain events identified as an authoritative integration contract.** | **PROPOSED:** keep authentication/identity policy owner separate from company membership. **High** for capability, **medium** for split seam. |
| Company and tenant management | Company registration, membership, ownership, verification workflows, company profile/admin: `modules/company/**`. | `Company`, `CompanyMember`, verification case/document/workflow entities and services; controllers under `/api/company`, `/api/admin/companies`, `/api/v1/company-verifications`. | Central dependency on `auth.User`; imports notifications/email/superadmin/application/interview. Owns many company tables, but `company_id` is referenced throughout other contexts. | `TenantContextAndCrossServiceAuthorizationTest`, registration and verification RBAC tests. Tenant and resource ownership checks are explicit in company security services. | **PROPOSED:** company membership/verification can remain a context; company ID is a shared reference contract, not a cross-context writer. **Medium-high.** |
| Job management and dynamic form engine | Job authoring, lifecycle, application forms/versions: `modules/jobs/**` and `modules/company/**` job-facing APIs. | `JobForm`, `JobFormVersion`, job/form services; `DynamicJobFormController` `/api/company/{companyId}/forms`, `CandidateJobFormController` `/api/jobs/{jobId}/application-form`; job admin in `modules/superadmin`. | Depends on company authorization, auth, application/automation. Jobs may be persisted outside `modules/jobs`; full entity owner must be resolved from inventory and call map. | `JobManagementAndDynamicFormEngineIntegrationTest`; tenant is company-scoped. Publishing event flow not established as the sole integration. | **PROPOSED:** job aggregate + form schema/versioning are one module; preserve application-facing read contract. **Medium.** |
| Candidate profile and resume | Candidate profile, resumes/documents, privacy and lifecycle. Implemented across `modules/candidate/**`, `modules/user/**`, `modules/profile/**`, `modules/auth.User`. | Candidate profile/resume controllers under `/api/v1/candidates`; profile/document/user entities and services. | High coupling to auth.User, user profile and recommendation/search; application reads selected resume/user identity. Some candidate package code has no distinct persistence owner. | Candidate/profile privacy and access tests exist; resume access should be checked at user and tenant scope. | **PROPOSED:** profile/resume data owner distinct from login credential owner. **Medium-low** until entity ownership and privacy deletion map are complete. |
| Job application lifecycle | Apply/withdraw, status transitions/history, evaluation and assignments: `modules/application/**`. | `JobApplication`, `ApplicationStatusHistory`, `ApplicationAssignmentHistory`, `CandidateEvaluation`; `JobApplicationController` `/api/applications`, recruiter and pipeline controllers. | Directly references auth/user and company/job context; imports interview, notification, automation and superadmin. Application methods include atomic status/history and side effects. | `JobApplicationLifecycleIntegrationTest`, `RecruitmentPipelineIntegrationTest`. `JobApplicationServiceImpl` publishes application-created event and synchronously invokes notification service. | **PROPOSED:** application aggregate is a strong module; keep with pipeline until transition and interview read/write contracts are separated. **High** as module, **medium** as future service. |
| Recruitment pipeline and candidate workflow | Stages, movement, assignments, evaluations, recruiter workflow: primarily `modules/application/**`, some `modules/recruiter/**`, `modules/hiringmanager/**`. | `RecruitmentStage`, assignment/evaluation/history; `RecruitmentPipelineController` `/api/recruiter/pipeline`, status APIs. | Application lifecycle and company membership; interview and analytics consume state. | Pipeline tests exist. Stage updates are locally transactional; event publication occurs in workflow paths. | **PROPOSED:** keep pipeline within application context until ownership between application status and company-configured stage is decided. **Medium.** |
| Interview scheduling and calendar | Interview lifecycle/evaluation plus calendar availability, provider sync and meeting logistics: `modules/interview/**`, `modules/calendar/**`, `modules/interviewer/**`. | Interview entities reference application/interviewer; calendar entities include event, attendance, connection/sync; `/api/interviews`, `/api/v1/calendar*`, `/api/v1/availability`. | Confirmed cycle: interview imports calendar and calendar imports interview; both depend on auth/company; calendar uses automation/notifications. External calendar providers introduce side effects. | Interview/calendar integration tests exist. Tenant checks apply to company events; user-level availability is separately scoped. | **PROPOSED:** interview scheduling and calendar integration may be separate modules behind contracts, but retain together for first extraction because of direct cycle and shared workflow. **High** coupling, **medium** boundary. |
| Notifications and delivery | In-app preferences/notifications and email delivery: `modules/notification/**`, `modules/email/**`, parts of `modules/communications/**`. | `Notification`, `NotificationPreference`; `/api/notifications`, preferences and admin delivery routes. | Depends on auth/user; automation and calendar enqueue; email module delivery. | `NotificationEventConsumer` uses Spring `@EventListener`; `NotificationDeliveryWorkflowIntegrationTest`. Tenant/user ownership varies by notification kind. | **PROPOSED:** separate delivery channel from domain notification policy; queue consumers must retain user/tenant and authorization provenance. **Medium.** |
| Search and job discovery | Search endpoints, filters, suggestions and application/interview searches: `modules/search/**`. | Search services/specifications; `/api/v1/jobs`, `/api/v1/search`, `/api/applications/search`, `/api/interviews/search`. | Imports auth, application, interview, user and recommendation; likely reads source repositories rather than a separately owned index. | Job/application/interview search tests exist. Tenant visibility must match source authorization and company visibility. | **PROPOSED:** read-only projection/index module. Do not migrate until all repository reads and freshness semantics are mapped. **Medium-low.** |
| Recommendations | Matching, career intelligence, hiring actions, analytics, experiments and async refresh: `modules/recommendation/**`. | `RecruiterTask`, user interest/profile, experiment/variant/exposure/task entities; `/api/v1/recommendations/**`. | Very high import coupling to auth, user, company, application, interview, follow, superadmin, automation and feature flags. Redis cache/invalidation. | Recommendation service/security tests exist. Tenant-scoped recommendations and candidate privacy require consistent source policy. | **PROPOSED:** compute/read-model boundary is plausible; avoid authoritative writes to profile/application. **Medium** capability, **low-medium** extraction confidence. |
| Recruitment communication and workflow automation | Workflow definitions, triggers, executions, delivery actions and outbox dispatch: `modules/automation/**`, `modules/eventbus/**`, communications. | `AutomationRule`, `AutomationExecution`, `OutboxEvent`, `ConsumerInboxEntity`; `/api/v1/workflows`, admin automation APIs. | Depends on application/interview/company/calendar/auth/notification/email/webhook. Spring event bus plus DB outbox; no independent broker. | `EventBusAndMessagingPlatformTest`, `TransactionalOutboxAndInboxReliabilityTest`. Tenant ID is captured in event envelope where supplied; every producer path needs audit. | **PROPOSED:** keep workflow definition/execution separate from event transport; stable event contracts before splitting. **Medium.** |
| Subscription and entitlement management | Plan catalog, subscriptions, entitlements, quotas, feature access, overrides: `modules/billing/**`. | Subscription, plan/feature/entitlement and override entities/services; `/api/v1/subscriptions`, `/api/v1/billing/account`, admin plans. | Depends heavily on auth/company/superadmin and feature flags; Redis invalidation. Shared DB and local transactions. | Extensive billing tests, including security and lifecycle. Tenant owner differs: personal vs company subscription. | **PROPOSED:** subscription/entitlement policy is a coherent module; define account/tenant subject and ownership explicitly. **Medium-high** capability, **medium** service seam. |
| Payments, invoices and reconciliation | Checkout, provider payment, invoices, refunds, ledger and reconciliation within `modules/billing/**`. | Payment/checkout/invoice/ledger entities and provider services; `/api/v1/payments`, `/api/v1/billing/checkouts`. | Entitlement activation, billing audit, email/provider integrations; external payment calls cannot be part of a DB atomic transaction. | Payment/reconciliation/idempotency tests exist, but provider/PostgreSQL production behavior not verified. Tenant/account scope and idempotency keys are critical. | **PROPOSED:** keep financial ledger and reconciliation in a tightly controlled billing boundary; external call state machine + outbox/idempotency. **High risk / medium confidence.** |
| Platform administration and governance | Superadmin controls for platform, plan publishing, moderation, operations: `modules/superadmin/**`, plus admin code elsewhere. | Governance/operation entities and controllers `/api/super-admin/**`, `/api/v1/admin/**`. | Imports auth, billing, automation, integration, application and interview. Many business modules also import superadmin: cycle/high coupling. | Module30 governance tests; `SUPER_ADMIN`, `ADMIN`, `MODERATOR` appear in guards. Global admin bypass must remain explicit. | **PROPOSED:** admin UI/API is a cross-cutting adapter; business rules/data should remain with domain owners, not move wholesale into this package. **High.** |
| Audit, compliance and security events | Audit records distributed across auth/company/billing/superadmin/integration; compliance workflows in company. | Audit entity families in billing/company/superadmin; canonical audit routes `/api/v1/audit/events`. | Cross-context consumers and policies; not one single audit owner. Sensitive data access/deletion and retention are unresolved. | Module31 and company audit tests exist. Tenant and global audit access have role-specific checks. | **PROPOSED:** define append-only event schema/retention centrally, but domain audit writers remain owner-local. **Medium-low.** |
| External integrations and webhooks | Provider configuration, credentials, consent, versioning, inbound events, outbound webhook deliveries: `modules/integration/**`, `modules/webhook/**`, calendar provider adapters. | Integration instance/config/credential and inbound event entities; webhook endpoint/delivery/recovery; `/api/v1/integrations/**`, `/api/webhooks/**`. | Imports auth/company/automation/webhook/notification; outbound delivery and inbound adapter boundaries. Credentials/vault need strict ownership and no cross-tenant leakage. | Webhook delivery/recovery tests, integration versioning/security tests. Inbound/outbound signatures and idempotency are locally handled. | **PROPOSED:** integration control plane vs delivery runtime split only after secret/consent/tenant contract review. **Medium.** |
| Analytics, reporting and usage metering | Dashboard/reporting, billing and recommendation analytics, usage metering: `modules/analytics/**` plus billing/superadmin reporting. | Primarily query services and report/export; `/api/v1/analytics`, `/api/reports`; snapshots exist in recommendation/billing. | Reads application/interview/auth/company/billing. Import graph shows many cross-context reads; query ownership/data lineage unverified. | Analytics integration tests exist. Must preserve row-level tenant filtering and metric definitions. | **PROPOSED:** read model/reporting boundary; asynchronous projections after owner/event contracts exist. **Medium-low.** |

### Event and test evidence across the catalogue

Source-confirmed business event paths include application-created/status events from application services, interview events from interview services, the transactional outbox/webhook enqueue implementation, and `NotificationEventConsumer` mapping selected event types to notifications. The event bus supports local subscribers. This does not prove every context has an event contract, that each event has a registered consumer, or that publication occurs after transaction commit. For contexts not named here, an authoritative producer/consumer pair was not established in this WS1 pass; mark that integration **UNKNOWN**, not absent.

Representative existing tests include `AuthControllerIntegrationTest`, `TenantContextAndCrossServiceAuthorizationTest`, `JobManagementAndDynamicFormEngineIntegrationTest`, `JobApplicationLifecycleIntegrationTest`, `RecruitmentPipelineIntegrationTest`, `RecruiterInterviewWorkflowIntegrationTest`, `NotificationDeliveryWorkflowIntegrationTest`, `JobSearchServiceTest`, `UnifiedRecommendationRankingServiceTest`, billing lifecycle/reconciliation suites, `Module30PlatformGovernanceIntegrationTest`, `Module31AuditAndComplianceIntegrationTest`, webhook delivery/recovery tests, and the focused event/outbox/saga architecture tests. They support selected behavior and do not certify independent boundaries.

## Directed dependency diagram

The edges show source-level imports/relationships and known invocation paths, not remote-service calls. A cycle means source packages depend on each other somewhere; it does not imply every listed path is on a single request.

```mermaid
flowchart LR
  IAM[Auth and Identity]
  CO[Company and Tenant]
  USER[User and Candidate Profile]
  JOB[Jobs and Forms]
  APP[Applications and Pipeline]
  INT[Interview and Calendar]
  BILL[Subscription, Entitlement and Payments]
  ADMIN[Platform Admin and Audit]
  REC[Recommendations and Search]
  AUTO[Automation and Event Bus]
  DEL[Notifications and Email]
  EXT[Integrations and Webhooks]
  ANA[Analytics and Reporting]
  IAM <--> CO
  IAM <--> USER
  CO --> JOB
  CO --> APP
  JOB --> APP
  APP <--> INT
  INT --> AUTO
  APP --> AUTO
  AUTO <--> DEL
  AUTO --> EXT
  BILL <--> ADMIN
  BILL --> CO
  BILL --> IAM
  REC --> USER
  REC --> APP
  REC --> INT
  REC --> CO
  REC --> AUTO
  ANA --> APP
  ANA --> INT
  ANA --> BILL
  EXT --> CO
  EXT --> AUTO
```

The import scan found strong reverse dependencies/cycles: application↔interview, billing↔superadmin, automation↔notification, auth↔company, and user↔company. High cross-package import counts include company→auth (141), recommendation→auth (114), integration→auth (96), user→auth (85), calendar→auth (78), billing→auth (74), and billing→company (49). Counts are source import occurrences, not runtime call frequency.

## Direct dependencies and cycles

| Dependency | Type / timing | Transaction and tenant | Evidence and migration impact |
|---|---|---|---|
| Application → auth/user, company, interview | Direct Java calls/imports; shared JPA entities and repositories. Synchronous. | `createApplication` is transactional; same DB manager. User and company identity drive authorization. | `JobApplicationServiceImpl`, `JobApplication`, `InterviewRepository` JPQL. Extraction would replace object graph/repository calls with IDs/contracts and possibly async updates. |
| Interview ↔ calendar; interview → application | Direct synchronous service/entity relationship; provider API calls also exist. | Interview operations are `@Transactional`; calendar provider side effects require post-commit/idempotent treatment. | `InterviewServiceImpl`, `Interview` joins `application_id`, `InterviewRepository`; cycle blocks safe split today. |
| Company ↔ auth; company/billing ↔ superadmin | Direct imports, shared `User`/`Company` identity, admin controllers/services. | Shared tenant/resource authorization; local DB transaction. | `CompanyRegistrationWorkflowService`, company security services, billing/admin services. Keep rules with data owners; admin façade must not become a competing writer. |
| Automation ↔ notification, integration, webhook | Direct publisher/consumer calls and Spring event listeners; outbox row stored synchronously with business transaction where producer shares transaction manager. | Same persistence context; publication to Spring listeners is synchronous by default unless executor is explicitly used. Failure handling differs by pathway. | `DomainEventPublisherImpl.publish`, `NotificationEventConsumer`, `ReliableOutboxEventPublisher`; no cross-process guarantee. |
| Recommendation/search/analytics → operational contexts | Direct reads/repositories/JPQL and imports, mostly query-oriented. | Tenant filtering must be retained; transaction often read-only but data lineage not centrally mapped. | `modules/recommendation/**`, `modules/search/**`, `modules/analytics/**`; extraction would need projections or API contracts. |

### Event integration reality

Event class existence alone is not counted as integration. Confirmed paths include application/interview publishers calling `DomainEventPublisher`, which saves an `OutboxEvent` and webhook delivery registration under `@Transactional`, then calls Spring `ApplicationEventPublisher`. `NotificationEventConsumer` subscribes with `@EventListener`. `ReliableOutboxEventPublisher` claims persisted records, then publishes to Spring listeners. This is a useful same-process + database mechanism. No broker transport or independent consumer/deployment was found; exact event list/schema compatibility and all producer/subscriber pairs remain incomplete.

## Context integration recommendations

1. Keep all current boundaries as in-process modules; enforce domain-owned services/facades and forbid new cross-module repository access after an owner map is accepted.
2. Preserve identity/company tenant authority; downstream modules receive validated user/company IDs and explicit permission decisions, not caller-selected tenant headers.
3. Co-locate job → application → pipeline → interview scheduling until status, stage and interview ownership plus transaction invariants are mapped. Calendar provider integration is a plausible later adapter boundary.
4. Keep billing ledger/subscription state owner-local; publish stable post-commit facts for reporting. No billing/event extraction before idempotency and reconciliation rehearsal.
5. Keep events in-process until a real second process exists. If extracted, write owner transaction plus outbox atomically; consumers use inbox/idempotency and tenant metadata.
6. Keep search/recommendation/analytics read-only with explicit projections and freshness/SLO definitions.

## Confidence and review decisions

- **High confidence:** one app/build/db; annotated entity and repository counts; major import cycles; application/interview/calendar coupling; event/outbox code behavior described above.
- **Medium confidence:** candidate context boundaries and service ownership proposals; event producer/consumer completeness; role coverage across all controllers.
- **Low / UNKNOWN:** every table's authoritative writer, every native-query dependency, all API producer/consumer compatibility, transaction write sets, production tenant correctness and workload-based extraction justification.

Decisions requiring product/security/data-owner review are in [WS1 decisions and open questions](ws1-decisions-and-open-questions.md). The evidence is **not strong enough to proceed to Module 06**: choose a candidate only after read/write, transaction, tenant and migration mappings are signed off.
