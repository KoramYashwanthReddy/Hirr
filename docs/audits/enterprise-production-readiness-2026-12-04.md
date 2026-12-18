# HirrApp enterprise production readiness and delivery plan

**Audit date:** 2026-12-04 (Asia/Calcutta)  
**Status:** Static source audit and planning estimate; no production certification  
**Scope:** Core Spring Boot application, both browser surfaces, 15-module service reactor, data migrations, deployment manifests, and CI definitions in the current working tree.  
**Intended use:** Copy Markdown tables into a spreadsheet. Task IDs and effort fields are stable planning keys; re-estimate after verification.

## How to read this report

- **Observed** means a cited file or configuration was inspected. **Unverified** means behavior, deployment, coverage, or production state was not established by this read-only audit. **Proposed** means a product or engineering recommendation; it is not a claim that the capability is absent.
- P0 blocks a launch involving the affected workflow; P1 is required for broad general availability; P2 is operational and product hardening. A low rating can reflect insufficient proof rather than defective code.
- Effort is in **person-days** (one engineer-day). Backlog totals are planning ranges with overlapping work; do not sum every module row and every backlog row. Timelines assume a four-person delivery team (backend/security, backend/data, frontend, QA/platform), ten working days per sprint, and parallelizable work. Re-estimate after P0 discovery.
- Relative `file:line` references target this checkout. The working tree has substantial changes; line numbers can move when those changes are committed.

## 1. Executive scorecard and launch readiness

### Rating rubric and calculation

1–3 = stub or critical gap; 4–5 = partial or unverified; 6–7 = solid pre-production foundation; 8–9 = verified enterprise readiness; 10 = sustained production proof with rollback and service-level compliance. Artifact and test-file counts alone do not earn an 8.

**Overall weighted readiness: 4.6/10** (unrounded 4.55). The weights below total 100%; they represent launch impact rather than code size.

| Dimension | Weight % | Rating /10 | Weighted points | Primary evidence |
|---|---:|---:|---:|---|
| Product breadth and core journeys | 8 | 5 | 0.40 | `src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:152`; `frontend/src/app/routes.tsx:215` |
| Backend architecture and ownership | 8 | 6 | 0.48 | `src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:63` |
| Authentication and token lifecycle | 10 | 6 | 0.60 | `src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:163` |
| Authorization, RBAC and tenants | 12 | 4 | 0.48 | `src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:109` |
| Database and migrations | 10 | 5 | 0.50 | `src/main/resources/application.yaml:54`; `src/test/resources/application.yaml:22` |
| Financial concurrency and idempotency | 12 | 4 | 0.48 | `src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutOrchestrationServiceImpl.java:541` |
| Frontend architecture and parity | 8 | 5 | 0.40 | `frontend/src/app/routes.tsx:614`; `frontend/nginx.conf:116` |
| UX, accessibility and API states | 7 | 4 | 0.28 | `frontend/js[api-route-redacted]:101` |
| Automated tests and release gates | 10 | 4 | 0.40 | `.github/workflows/ci-cd.yml:55`; `.github/workflows/microservices-release.yml:58` |
| Service decomposition and contracts | 7 | 3 | 0.21 | `services/pom.xml:31`; `docker-compose.microservices.yml:118` |
| Operations, telemetry and recovery | 5 | 4 | 0.20 | `deploy/k8s/11-backup-cronjob.yaml:1` |
| Documentation and source of truth | 3 | 4 | 0.12 | `docs/README.md:1`; `services/DATABASE_MIGRATION_GOVERNANCE.md:11` |

### Deployment shape

| Shape | Current status | Evidence | Launch decision |
|---|---|---|---|
| Core modular application | Substantial source and a configured PostgreSQL/Flyway path; current checkout unverified | `src/main/resources/application.yaml:54`; `src/main/resources/application-prod.yaml:21`; `.github/workflows/ci-cd.yml:55` | Candidate for **controlled beta only after P0 exit gates** |
| Extracted services | 15 reactor modules, but Compose runs gateway, core, notification, billing and search; release matrix names four services | `services/pom.xml:31`; `docker-compose.microservices.yml:118`; `.github/workflows/microservices-release.yml:50` | Do not assume reactor membership means production deployment |

### Launch estimates

| Work package | Priority | Person-days, range | Main exit gate |
|---|---|---:|---|
| Tenant isolation, financial correctness, migration rehearsal, CI/release controls | P0 | 35–65 | Negative tenant tests, PostgreSQL concurrency tests, full required CI and targeted release run pass |
| Role route/API parity, auth/CSP hardening, service ownership | P1 | 55–95 | End-to-end journeys pass on the chosen profile and each enabled service has one writer |
| Recovery, load, alerting and documentation | P2 | 30–55 | Restore and rollback evidence, measured capacity, synchronized documentation |
| **Planning envelope** | | **120–215** | Includes dependencies and some parallel work; excludes unexpected production data repair |

| Scenario | Elapsed estimate | Scope and assumptions | Go/no-go evidence |
|---|---|---|---|
| MVP / controlled beta | 6–10 sprint weeks | Core profile; limited tenants, transactions and features; hands-on support | All P0 gates and scoped candidate/recruiter/owner journeys pass |
| Full B2B SaaS GA | 12–20 sprint weeks | P0 and P1; all launch personas and billing/support paths | Security, migrations, browser parity, operations and rollback signed off |
| Full microservices scale-out | 20–32 sprint weeks | Independently owned and deployed services, contracts and data migration | Every routed service has CI, ownership, migration, observability and rollback proof |

**Dependencies:** P0 migration validation precedes financial and service cutovers; tenant resolution precedes role browser sign-off; route parity precedes retiring legacy pages. A failed gate resets the affected scenario estimate.

## 2. Application-level enterprise assessment

| Dimension | Current Rating (/10) | Target (/10) | Current State & Code Evidence (File:Line) | Key Gaps & Risks | Exact Fix / Remediation Action | Priority (P0/P1/P2) | Est. Effort (Days) |
|---|---:|---:|---|---|---|---|---:|
| Product breadth and journeys | 5 | 8 | Role and checkout endpoints exist: `src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:152`; `src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutCustomerController.java:1` | E2E success and failure paths unverified; browser CI invokes one script at `.github/workflows/ci-cd.yml:221` | Trace register→post→apply→interview→pay/refund per launch persona | P1 | 12 |
| Backend architecture and ownership | 6 | 8 | Large role controller accesses repositories: `src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:63`, `:269` | Cross-domain/tenant enforcement is harder to review | Move mutations behind tenant-aware services and add architecture checks | P1 | 10 |
| Authentication and session lifecycle | 6 | 8 | Cookie refresh and rotation: `src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:163`, `:181`; revocation: `:223` | Cookie/body refresh, replay, logout and CSRF need HTTP proof | Test parallel refresh, replay, expiry, CSRF and logout | P0 | 7 |
| Authorization, RBAC and isolation | 4 | 9 | Membership check: `src/main/java/com/hyrrapp/common/tenant/TenantAuthorizationServiceImpl.java:199`; first-company fallback: `src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:117` | Implicit admin context and unscoped ID lookups can obscure ownership | Use explicit authorized company context; two-tenant read/write denial matrix | P0 | 18 |
| Database and PostgreSQL integrity | 5 | 9 | Flyway: `src/main/resources/application.yaml:54`; prod validate: `src/main/resources/application-prod.yaml:21`; H2 test create/drop: `src/test/resources/application.yaml:22` | PostgreSQL-only constraints, upgrades and current untracked migrations unverified | Clean/upgrade rehearsal and entity validation on isolated PostgreSQL | P0 | 12 |
| Financial concurrency and ledger | 4 | 9 | Checkout lock: `src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutOrchestrationServiceImpl.java:541`; refund lock: `src/main/java/com/hyrrapp/modules/billing/refund/RefundOrchestrationServiceImpl.java:157` | Duplicate, reordered and simultaneous effects unproven here | Migration-backed payment, refund, quota and credit race tests | P0 | 16 |
| Frontend architecture and parity | 5 | 8 | Owner aliases: `frontend/src/app/routes.tsx:614`; SPA fallback: `frontend/nginx.conf:116` | Deleted legacy owner files and untracked React replacements need built-route proof | Route-by-route URL, role, state and API contract parity | P1 | 18 |
| UI/UX and accessibility | 4 | 8 | Shared 401 handling and correlation: `frontend/js[api-route-redacted]:101`, `:140` | No blanket proof of loading, empty, 403, outage or accessible recovery on all screens | Test ten required UI states and WCAG 2.2 AA on launch routes | P1 | 15 |
| Tests and CI gates | 4 | 9 | Core CI names a small Java subset: `.github/workflows/ci-cd.yml:55`; selected PostgreSQL set: `.github/workflows/postgres-verification.yml:83` | Current worktree was not run; release filter does not stop later steps: `.github/workflows/microservices-release.yml:58`, `:77` | Make full required matrix and selected release behavior enforceable | P0 | 10 |
| Services and events | 3 | 8 | Reactor modules: `services/pom.xml:31`; Compose subset: `docker-compose.microservices.yml:118` | Deployed/routed/published set differs; shared PostgreSQL host configured for several apps: `docker-compose.microservices.yml:160`, `:189` | Decide single writer and rollout gate for each intended service | P1 | 20 |
| Operations and recovery | 4 | 8 | Backup CronJob definition: `deploy/k8s/11-backup-cronjob.yaml:1`; smoke stage: `.github/workflows/ci-cd.yml:125` | No restore, load, outage or rollback result from this audit | Measure RPO/RTO, load capacity, alert response and rollback | P2 | 20 |
| Documentation | 4 | 8 | Dated inventory: `docs/README.md:1`; partial ownership matrix: `services/DATABASE_MIGRATION_GOVERNANCE.md:11` | Historical audit findings may be stale against current source | Regenerate inventories and label verified vs proposed | P2 | 8 |

## 3. Complete core modules audit (46 immediate packages)

**Scope notation:** `C/S/E/T` = counts of controller-named files, service-named files, files under `entity/`, and Java tests under matching module paths. Counts are inventory, not test coverage. Rows are ordered by rating and then name. A stated need for proof means the inspected release gate does not demonstrate that specific behavior; it does not prove no test exists. The shared release-gate evidence is `.github/workflows/ci-cd.yml:55`–`:61`.

| Module Name | Package Path | Rating (/10) | Implementation Scope (Controllers/Services/Entities/Tests) | Primary Technical & Security Gaps | Exact Fix Required | Priority | Est. Effort (Days) |
|---|---|---:|---|---|---|---|---:|
| Recruiter | `src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:63` | 3 | 1/0/0/0 | First-company admin fallback `:109`–`:118`; direct repository operations `:269` | Require validated company context; tenant-scoped service and denial tests | P0 | 5 |
| Telemetry | `src/main/java/com/hyrrapp/modules/telemetry/controller/TelemetryController.java:24` | 3 | 1/0/0/1 | Error intake protection and PII filtering unverified | Test auth, rate limit, redaction and failure recovery | P1 | 2 |
| Communications | `src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:1` | 4 | 1/1/3/0 | No matching module Java test in inventory | Test permission, recipient scope and provider failure | P1 | 3 |
| Dashboard | `src/main/java/com/hyrrapp/modules/dashboard/controller/DashboardController.java:1` | 4 | 1/1/0/2 | Aggregate scope and scale unverified | Tenant/user filter and pagination tests | P1 | 2 |
| Duplicate detection | `src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:1` | 4 | 1/1/3/2 | False-positive handling and privacy unverified | Appeal/override and PII-safe audit tests | P1 | 3 |
| Evaluation | `src/main/java/com/hyrrapp/modules/evaluation/controller/InterviewEvaluationController.java:1` | 4 | 3/2/7/2 | Scorecard confidentiality unverified | Assigned-reviewer and cross-company denial tests | P0 | 3 |
| Event bus | `src/main/java/com/hyrrapp/modules/eventbus/EventBusController.java:21` | 4 | 1/1/0/3 | History endpoint `:32` needs tenant/replay proof | Test tenant-scoped history and durable replay | P1 | 3 |
| Hiring manager | `src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:44` | 4 | 1/2/4/3 | First-company fallback `:70`–`:79`; ID lookup `:514` | Authorized company context and tenant-scoped lookup | P0 | 5 |
| Identity | `src/main/java/com/hyrrapp/modules/identity/controller/IdentityController.java:13` | 4 | 1/1/2/0 | No matching module Java test in inventory | HTTP authentication and identity boundary tests | P0 | 3 |
| Interviewer | `src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:47` | 4 | 1/1/0/3 | `findAll()` filtering `:100`, `:207`; ID lookup `:315` | DB-scoped assignment query and cross-tenant tests | P0 | 4 |
| Cache | `src/main/java/com/hyrrapp/modules/cache/distributed/controller/SuperAdminDistributedCacheController.java:1` | 4 | 1/3/2/1 | Cache tenant scope and post-commit consistency unverified | Test key scope, TTL, rollback and eviction | P1 | 3 |
| Velocity controls | `src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:1` | 4 | 1/1/3/2 | Concurrent window enforcement unverified | PostgreSQL limit-race tests | P1 | 3 |
| Analytics | `src/main/java/com/hyrrapp/modules/analytics/controller/AnalyticsController.java:1` | 5 | 3/4/0/5 | Aggregate disclosure and query cost unverified | Tenant scope, small-cohort and query-plan tests | P1 | 4 |
| Anomaly detection | `src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:1` | 5 | 1/1/3/4 | False-positive review and appeal unverified | Tenant scope, review and audit tests | P1 | 3 |
| Applications | `src/main/java/com/hyrrapp/modules/application/controller/AdminJobApplicationController.java:1` | 5 | 7/6/13/24 | Stage races and cross-tenant access unverified | PostgreSQL transition and IDOR tests | P0 | 5 |
| Automation | `src/main/java/com/hyrrapp/modules/automation/controller/AdminAutomationController.java:1` | 5 | 2/7/6/11 | Duplicate action and retry behavior unverified | Idempotent job/dead-letter/permission tests | P1 | 4 |
| Billing and subscriptions | `src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutOrchestrationServiceImpl.java:541` | 5 | 72/110/92/133 | Broad financial surface; concurrency proof missing from this audit | Migration-backed payment/refund/entitlement invariant tests | P0 | 12 |
| Calendar | `src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAdminController.java:1` | 5 | 17/25/49/37 | Booking collision and provider-outage proof needed | Parallel booking and sync recovery tests | P1 | 6 |
| Candidate | `src/main/java/com/hyrrapp/modules/candidate/analytics/controller/CandidateCareerAnalyticsController.java:1` | 5 | 7/8/22/13 | Resume/profile privacy E2E proof needed | Owner-only document and erasure tests | P0 | 4 |
| Company and verification | `src/main/java/com/hyrrapp/modules/company/controller/AdminCompanyController.java:1` | 5 | 24/44/72/73 | Company membership and verification boundary proof needed | Two-tenant test for each company ID entry point | P0 | 8 |
| Customer success | `src/main/java/com/hyrrapp/modules/customersuccess/controller/CompanyOnboardingController.java:1` | 5 | 2/12/17/2 | Onboarding state transitions lightly tested by inventory | Membership and transition tests | P1 | 4 |
| Email | `src/main/java/com/hyrrapp/modules/email/controller/EmailController.java:1` | 5 | 2/2/3/5 | Timeout/retry and recipient permission proof needed | Provider failure and scope tests | P1 | 3 |
| Feature flags | `src/main/java/com/hyrrapp/modules/featureflag/controller/CompanyFeatureAnalyticsController.java:1` | 5 | 13/13/32/31 | Tenant visibility and cache rollback proof needed | Scope and stale-cache tests | P1 | 4 |
| Follow | `src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java:1` | 5 | 2/4/3/10 | Privacy and fan-out proof needed | Visibility, duplicate and retry tests | P1 | 3 |
| Fraud governance | `src/main/java/com/hyrrapp/modules/fraudgovernance/controller/FraudRuleGovernanceController.java:1` | 5 | 1/1/7/2 | Rule-change dual control unverified | Role/approval and immutable-audit tests | P1 | 3 |
| Fraud queue | `src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:1` | 5 | 1/1/6/2 | Competing reviewer claim unverified | Parallel claim and decision-audit tests | P1 | 3 |
| Fraud ring | `src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:1` | 5 | 1/1/5/3 | Sensitive linkage and appeal scope unverified | Investigator and tenant denial tests | P1 | 3 |
| Integration platform | `src/main/java/com/hyrrapp/modules/integration/ai/OpenAiScreeningController.java:1` | 5 | 28/43/29/75 | External provider/PII/outage matrix unverified | SSRF, credential, timeout and minimization tests | P1 | 7 |
| Interviews | `src/main/java/com/hyrrapp/modules/interview/controller/AdminInterviewController.java:1` | 5 | 5/5/13/9 | Scheduling and scorecard company boundary unverified | Booking collision and reviewer visibility tests | P0 | 5 |
| Jobs | `src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:1` | 5 | 29/43/30/50 | Requisition quota and ownership race proof needed | Tenant mutation and concurrent quota tests | P0 | 6 |
| Messaging | `src/main/java/com/hyrrapp/modules/messaging/reliability/controller/SuperAdminMessagingReliabilityController.java:1` | 5 | 1/5/3/1 | Conversation privacy and delivery recovery unverified | Access, retry and deduplication tests | P1 | 4 |
| Notification | `src/main/java/com/hyrrapp/modules/notification/controller/AdminNotificationDeliveryController.java:1` | 5 | 3/1/5/7 | Core/service ownership and duplicate delivery unverified | Assign writer; outbox/inbox replay test | P1 | 4 |
| Persistence infrastructure | `src/main/java/com/hyrrapp/modules/persistence/migration/DataReconciliationService.java:1` | 5 | 0/1/1/10 | Upgrade/reconciliation on production-like data unverified | Restart, mismatch and reconciliation rehearsal | P0 | 4 |
| Preferences | `src/main/java/com/hyrrapp/modules/preference/controller/UserPreferenceController.java:1` | 5 | 1/1/5/3 | Consent propagation unverified | Email/notification enforcement tests | P1 | 2 |
| Recommendations | `src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:1` | 5 | 26/34/23/80 | Tenant-filter and stale-index behavior unverified | Scope and index-outage fallback tests | P1 | 6 |
| Recruitment | `src/main/java/com/hyrrapp/modules/recruitment/analytics/controller/RecruitmentAnalyticsController.java:1` | 5 | 21/20/50/31 | Pipeline event consistency unverified | Stage/event replay journey | P1 | 6 |
| Referrals | `src/main/java/com/hyrrapp/modules/referral/ledger/service/impl/ReferralLedgerServiceImpl.java:1` | 5 | 92/85/140/207 | Balanced duplicate-free posting needs PostgreSQL proof | Concurrent funding/reversal/payout invariant tests | P0 | 10 |
| Resume intelligence | `src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/controller/ResumeJobAlignmentController.java:1` | 5 | 9/25/28/44 | Document privacy and parser failure proof needed | Malformed-file, retention and scope tests | P1 | 5 |
| Screening | `src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:1` | 5 | 1/1/3/3 | Appeal and lockout proof needed | Policy transition and audit tests | P1 | 3 |
| Search | `src/main/java/com/hyrrapp/modules/search/abuse/controller/SearchAbuseProtectionController.java:1` | 5 | 24/22/14/29 | Index lag, tenant filtering and rate limits unverified | DB/index parity and fail-closed scope tests | P1 | 6 |
| Superadmin | `src/main/java/com/hyrrapp/modules/superadmin/controller/ApiDocsController.java:1` | 5 | 18/17/20/6 | Privileged mutation breadth needs review | Mutation inventory and role denial tests | P0 | 6 |
| Support | `src/main/java/com/hyrrapp/modules/support/admin/controller/SupportAdminConfigurationController.java:1` | 5 | 170/225/317/183 | Broad PII/finance/admin surface; complete role matrix unverified | Ticket, financial, privacy and admin denial tests | P0 | 12 |
| User | `src/main/java/com/hyrrapp/modules/user/controller/AdminAuditLogController.java:1` | 5 | 13/13/41/8 | Self-service vs admin and audit access proof needed | Boundary and retention tests | P1 | 4 |
| Webhooks | `src/main/java/com/hyrrapp/modules/webhook/controller/WebhookEndpointController.java:1` | 5 | 3/3/0/9 | SSRF, replay and recovery proof needed | Destination, signature and duplicate callback tests | P0 | 4 |
| WebSocket | `src/main/java/com/hyrrapp/modules/websocket/config/WebSocketConfig.java:1` | 5 | 0/0/0/6 | Tenant channel and expired-session proof needed | Cross-tenant subscription and reconnect tests | P1 | 4 |
| Authentication | `src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:163` | 6 | 4/12/7/17 | Browser/body refresh and replay need HTTP proof | Rotation, CSRF, expiry and logout tests | P0 | 5 |

**Cross-cutting packages:** `common`, `config`, and `gateway` also exist under `src/main/java/com/hyrrapp/`; they are infrastructure, not additional `modules/` domains. Their critical controls are assessed in Sections 2 and 6 (for example `src/main/java/com/hyrrapp/config/SecurityConfig.java:65` and `src/main/java/com/hyrrapp/common/tenant/TenantContextFilter.java:50`).

## 4. Extracted services and shared library (all 15 reactor modules)

`In CI` means explicitly listed in the microservices CI test matrix at `.github/workflows/microservices-ci.yml:69`–`:83`; another workflow or Maven reactor dependency does not imply a dedicated matrix job. The reactor list is `services/pom.xml:31`–`:45`.

| Service / Module | In Compose? (Y/N) | In CI? (Y/N) | Rating (/10) | Ownership & Data Boundary Status | Contract / Sync / Migration Gaps | Exact Fix Required | Priority | Est. Effort (Days) |
|---|---|---|---:|---|---|---|---|---:|
| Gateway | Y | Y | 5 | Stateless edge at `docker-compose.microservices.yml:118` | Only configured subset routed at `:129`–`:133` | Test auth, route and outage parity | P1 | 4 |
| Notification | Y | Y | 5 | Own migration baseline at `services/hyrrapp-notification-service/src/main/resources/db/migration/V1__notification_service_baseline_schema.sql:7` | Base profile defaults to `ddl-auto: update` at `services/hyrrapp-notification-service/src/main/resources/application.yaml:26` | Enforce migration/validation; replay test | P0 | 5 |
| Billing | Y | Y | 4 | Service schema at `services/hyrrapp-billing-service/src/main/resources/db/schema.sql:1` | Base `ddl-auto: update` at `services/hyrrapp-billing-service/src/main/resources/application.yaml:23`; shared database config at `docker-compose.microservices.yml:217` | Version upgrades, verify one writer | P0 | 8 |
| Search | Y | Y | 5 | PostgreSQL/Kafka/OpenSearch at `docker-compose.microservices.yml:245`–`:253` | Reindex/lag/outage proof needed | Rebuild and tenant-filtered degraded-mode tests | P1 | 6 |
| Identity | N | N | 3 | Reactor `services/pom.xml:35` | No dedicated Compose/CI route in inspected matrices | Add ownership, migration, CI and route before use | P1 | 7 |
| Company | N | N | 3 | Reactor `services/pom.xml:37`; core transitional owner `services/DATABASE_MIGRATION_GOVERNANCE.md:15` | Single-writer cutover undefined | Document writer, backfill and rollback | P1 | 8 |
| Jobs | N | N | 3 | Reactor `services/pom.xml:44`; core owner `services/DATABASE_MIGRATION_GOVERNANCE.md:15` | Sync and cutover proof needed | Contract and atomic ownership cutover | P1 | 8 |
| Applications | N | N | 3 | Reactor `services/pom.xml:45`; core owner `services/DATABASE_MIGRATION_GOVERNANCE.md:15` | Tenant and stage-event parity unverified | Migration, contract and rollback test | P1 | 8 |
| Interview | N | N | 3 | Reactor `services/pom.xml:38` | Scheduling and event ordering unverified | API parity and event-order tests | P1 | 7 |
| Profile | N | N | 3 | Reactor `services/pom.xml:36` | PII ownership and migration unverified | Define data owner and access tests | P1 | 7 |
| Messaging | N | N | 3 | Reactor `services/pom.xml:40` | Delivery/replay and route unverified | Durable handoff and CI | P1 | 6 |
| Recommendation | N | N | 3 | Reactor `services/pom.xml:41` | Feature/index parity unverified | Rebuild/lag/API parity tests | P1 | 6 |
| Governance | N | N | 3 | Reactor `services/pom.xml:43` | Privileged authorization parity unverified | Denial matrix and deployment path | P1 | 7 |
| Social | N | N | 3 | Reactor `services/pom.xml:39` | Privacy/ownership parity unverified | Tenant contract before routing | P1 | 5 |
| Shared library | N | Y | 5 | `hyrrapp-common` at `services/pom.xml:31`; CI `.github/workflows/microservices-ci.yml:71` | Consumer version compatibility unverified | Backward contract gate for 14 consumers | P1 | 5 |

## 5. Persona and end-to-end workflow matrix

`Role` has **33 enum values**, including `CANDIDATE` and specialist support/admin roles (`src/main/java/com/hyrrapp/modules/auth/entity/Role.java:3`–`:43`). It has **no literal HR role**; whether HR is a company role, a recruiter specialization, or a new persona is a product decision, not an assumed missing implementation.

| Role / Persona | Core E2E Workflow | Backend Coverage Rating (/10) | Frontend Coverage Rating (/10) | Security / Cross-Tenant Risk | Missing Screens / Broken API Contracts | Exact Fix Required |
|---|---|---:|---:|---|---|---|
| Candidate | Register→profile→search→apply→track | 5 | 5 | Document ownership needs proof at `src/main/java/com/hyrrapp/modules/candidate/analytics/controller/CandidateCareerAnalyticsController.java:1` | Route/API parity unexecuted at `frontend/src/app/routes.tsx:215` | Two-account browser and IDOR tests |
| Recruiter | Company jobs→pipeline→interviews | 4 | 5 | First-company fallback `src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:109` | Legacy redirect `frontend/app/recruiter/index.html:8`; parity unexecuted | Explicit tenant and workflow test |
| Hiring manager | Review→approve→evaluate | 4 | 5 | Fallback and ID lookup `src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:70`, `:514` | Workspace redirect `frontend/app/hiring-manager/index.html:9`; parity unexecuted | Tenant-scoped review tests |
| Interviewer | Assignment→interview→scorecard | 4 | 5 | `findAll()` filtering `src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:100` | Redirect `frontend/app/interviewer/index.html:8`; errors unexecuted | DB-scoped assignments and denial test |
| HR | Recruitment/people operations to be defined | 2 | 2 | No literal enum role `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:3`–`:43` | No separate HR route established in inspected map `frontend/src/app/routes.tsx:609` | Decide mapping, then test permissions and UI |
| Company admin | Members→jobs→billing | 5 | 5 | Membership boundary `src/main/java/com/hyrrapp/common/tenant/TenantAuthorizationServiceImpl.java:199` | React route at `frontend/src/app/routes.tsx:710`; journey unexecuted | Two-company member/billing test |
| Company owner | Organization→finance→governance | 5 | 4 | Financial breadth and owner route migration `frontend/src/app/routes.tsx:614`–`:707` | Legacy owner pages deleted in working tree; replacements untracked | Build every owner URL and contract |
| Support agent | Ticket→triage→escalate | 5 | 5 | Broad authenticated support route patterns `src/main/java/com/hyrrapp/config/SecurityConfig.java:353`–`:438` | Support routes `frontend/src/app/routes.tsx:772`; denial unexecuted | Least-privilege support matrix |
| Superadmin | Governance→audit→operations | 5 | 5 | Privileged route breadth `src/main/java/com/hyrrapp/config/SecurityConfig.java:349` | Console route `frontend/src/app/routes.tsx:387`; outcome unexecuted | Mutation/dual-control/audit tests |

**Launch journey acceptance matrix:** Each persona above needs success, empty, invalid input, 401, 403, network failure, retry, partial failure, duplicate submit and accessibility checks. Backend tests must assert resource ownership; UI guards are not an authorization control (`rules/ui/rules.md`, Standard 4).

## 6. Security, financial and data integrity deep dive

### Security and tenant checklist

| Check | Evidence and assessment | Remediation / exit criterion |
|---|---|
| Security chain / CSRF | Cookie CSRF repository and stateless session at `src/main/java/com/hyrrapp/config/SecurityConfig.java:65`–`:87`; cookie setup `:509` | HTTP test every browser mutation and refresh path; confirm cookie attributes in production profile |
| CSP | `script-src 'unsafe-inline'` at `src/main/java/com/hyrrapp/config/SecurityConfig.java:78` | Remove inline allowance after inventory and payment/legacy compatibility test |
| Tenant context | Membership validation at `src/main/java/com/hyrrapp/common/tenant/TenantAuthorizationServiceImpl.java:199`; filter clears context at `src/main/java/com/hyrrapp/common/tenant/TenantContextFilter.java:58` | Negative two-company tests for API, background task and cache access |
| Implicit admin company | First-company selection at `src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:117` and `src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:78` | Require explicit server-authorized company selection |
| IDOR and method security | Broad `.authenticated()` support patterns at `src/main/java/com/hyrrapp/config/SecurityConfig.java:353`–`:438`; interviewer fetch then verifies at `src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:315`–`:318` | Inventory all privileged mutations, scope at query and assert 403/404 from a second tenant |
| Audit/PII | Sensitive domains include resume, support, billing and fraud; sample anchors `src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/controller/ResumeJobAlignmentController.java:1` and `src/main/java/com/hyrrapp/modules/support/admin/controller/SupportAdminConfigurationController.java:1` | Verify redaction, retention, append-only audit and least privilege; no PII in test fixtures |

### Financial and data invariants

| Flow | Evidence | Invariant to prove on PostgreSQL |
|---|---|---|
| Checkout | Row lock at `src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutOrchestrationServiceImpl.java:541`; unique index at `src/main/resources/db/migration/V1_39__enforce_checkout_session_idempotency.sql:4` | At most one live session/payment effect per authorized key and account |
| Invoice | Unique indexes at `src/main/resources/db/migration/V1_40__enforce_invoice_generation_idempotency.sql:4`, `:8` | One invoice per event/key; retry returns stable result |
| Refund | Transaction lock at `src/main/java/com/hyrrapp/modules/billing/refund/RefundOrchestrationServiceImpl.java:157`; scoped unique index at `src/main/resources/db/migration/V1_44__scope_refund_request_idempotency_to_transaction.sql:5` | Sum of completed refunds never exceeds captured amount; duplicate callback does not double-post |
| Payment webhook | Raw Razorpay ingress at `src/main/java/com/hyrrapp/modules/billing/controller/PaymentWebhookController.java:32`; fail-closed adapter contract at `src/main/java/com/hyrrapp/modules/billing/payment/PaymentProviderAdapter.java:65` | Invalid signature rejected; repeated/out-of-order events converge to one ledger effect |
| Credits/referrals | Ledger implementation at `src/main/java/com/hyrrapp/modules/referral/ledger/service/impl/ReferralLedgerServiceImpl.java:1` | Balanced entries, no negative available balance, atomic funding/reversal/payout |
| Quotas/subscription | Entitlement service at `src/main/java/com/hyrrapp/modules/billing/service/EntitlementService.java:1` | Concurrent consumption cannot exceed active plan limit |

### Migrations and operational data

- Core Flyway scans `classpath:db/migration`, baselines existing nonempty schemas and validates migrations (`src/main/resources/application.yaml:54`–`:60`). Historical `db/manual/` is not runtime-scanned (`src/main/resources/db/README.md:5`). Test **clean install and upgrade**; a clean baseline is not evidence that an existing database can upgrade.
- H2 uses create/drop in the test profile (`src/test/resources/application.yaml:22`), so it cannot verify PostgreSQL locking, partial indexes and all DDL. The dedicated PostgreSQL CI workflow selects named classes (`.github/workflows/postgres-verification.yml:83`–`:95`); expand required checks for finance and current migrations.
- The service Compose profile points core, notification and billing at the same database host/name (`docker-compose.microservices.yml:160`, `:189`, `:217`). The ownership policy requires one writer (`services/DATABASE_MIGRATION_GOVERNANCE.md:5`). Verify actual DB privileges and writers before service scale-out.
- Base notification and billing configurations default to Hibernate `ddl-auto: update` (`services/hyrrapp-notification-service/src/main/resources/application.yaml:26`; `services/hyrrapp-billing-service/src/main/resources/application.yaml:23`). Production overrides must be verified, then runtime DDL should be removed from release deployment.
- No rollback safety is established by a SQL file alone. Rehearse forward compensation, old/new application compatibility, backup restore and idempotent retry on isolated PostgreSQL (`services/DATABASE_MIGRATION_GOVERNANCE.md:69`).

## 7. Master prioritized remediation backlog (spreadsheet-ready)

**Import guidance:** Preserve `Task ID` as the stable key; `Dependencies` contains task IDs; `Effort` is a planning midpoint, not an additive project total. Section 3 provides the module-specific child test scopes. Every item below has a file/line source or an explicit planning status.

| Task ID | Priority | Category | Module / Service | Issue Summary | Exact File & Line Reference | Step-by-Step Fix Specification | Verification / Exit Criteria (Definition of Done) | Est. Effort (Days) | Dependencies |
|---|---|---|---|---|---|---|---|---:|---|
| P0-01 | P0 | Tenant | Recruiter/hiring manager | Implicit company selection | `src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:109`; `src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:70` | Require explicit company; validate actor membership/authority; remove fallback; scope queries | Two-company read/write denial passes | 10 | — |
| P0-02 | P0 | Authorization | Support/superadmin/interviewer/applications | Broad privileged surface and ID lookups | `src/main/java/com/hyrrapp/config/SecurityConfig.java:353`; `src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:315` | Inventory endpoints; add ownership/method checks; tenant-scope repository queries | Persona-resource denial matrix passes | 18 | P0-01 |
| P0-03 | P0 | Data | Core migrations | Upgrade and constraint behavior unproven | `src/main/resources/application.yaml:54`; `src/test/resources/application.yaml:22` | Rehearse clean and upgrade paths on isolated PostgreSQL; validate entities and checksums | Repeatable migration and `ddl-auto: validate` pass | 12 | — |
| P0-04 | P0 | Finance | Checkout/invoice/refund | New idempotency indexes unverified | `src/main/resources/db/migration/V1_39__enforce_checkout_session_idempotency.sql:4`; `V1_40__enforce_invoice_generation_idempotency.sql:4`; `V1_44__scope_refund_request_idempotency_to_transaction.sql:5` | Apply migration; concurrent duplicate/retry tests; stable conflict mapping | One financial effect per key; no over-refund | 10 | P0-03 |
| P0-05 | P0 | Finance | Referral/entitlement | Ledger and quota races unproven | `src/main/java/com/hyrrapp/modules/referral/ledger/service/impl/ReferralLedgerServiceImpl.java:1`; `src/main/java/com/hyrrapp/modules/billing/service/EntitlementService.java:1` | Define invariants; test concurrent funding, redemption, reversals, quota | Balanced ledger, nonnegative balances, bounded usage | 12 | P0-03 |
| P0-06 | P0 | Release | Microservices | Service filter step does not stop following steps | `.github/workflows/microservices-release.yml:58`–`:78` | Filter at job/matrix level or guard every later step | Selected-service dispatch publishes only selection | 2 | — |
| P0-07 | P0 | CI | Core | Named fast subset is not a full release gate | `.github/workflows/ci-cd.yml:55`–`:65` | Add mandatory full/targeted suite, PG migrations, browser build; enforce no unintended skip | Required checks pass for commit used to release | 6 | P0-03 |
| P0-08 | P0 | Auth | Authentication/identity | Cookie/body refresh and replay need proof | `src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:163`; `src/main/java/com/hyrrapp/config/SecurityConfig.java:66` | Test CSRF, parallel refresh, expiry, logout, replay | Invalid/reused credential denied; browser flows pass | 7 | — |
| P0-09 | P0 | Webhook | Billing/integration | Signature and ordering proof needed | `src/main/java/com/hyrrapp/modules/billing/controller/PaymentWebhookController.java:32`; `src/main/java/com/hyrrapp/modules/billing/payment/PaymentProviderAdapter.java:65` | Invalid signature, duplicate, reordered, outage test | No unauthorized or duplicate posting | 7 | P0-04 |
| P0-10 | P0 | Privacy | Candidate/support | Sensitive document and case access | `src/main/java/com/hyrrapp/modules/candidate/analytics/controller/CandidateCareerAnalyticsController.java:1`; `src/main/java/com/hyrrapp/modules/support/admin/controller/SupportAdminConfigurationController.java:1` | Inventory sensitive reads; require owner/role; test cross-tenant denial | No unauthorized PII response or log | 8 | P0-02 |
| P1-01 | P1 | Frontend | Company owner | Legacy pages deleted; replacement parity unverified | `frontend/src/app/routes.tsx:614`; `frontend/nginx.conf:116` | Map old URLs; complete React pages; compare API/role/states | Built owner journeys pass all aliases | 18 | P0-01 |
| P1-02 | P1 | Security | CSP | Inline script allowance | `src/main/java/com/hyrrapp/config/SecurityConfig.java:78` | Inventory inline code; externalize/hash/nonce; test checkout | CSP blocks injection without breaking payment/UI | 8 | P1-01 |
| P1-03 | P1 | UI/contracts | All launch personas | Ten UI states and DTO parity unverified | `frontend/js[api-route-redacted]:101`; `frontend/src/app/routes.tsx:215` | Route-endpoint matrix; loading/empty/403/network/retry tests; accessibility pass | All launch screens meet contract and state checklist | 15 | P1-01 |
| P1-04 | P1 | Services | Undeployed reactor domains | Reactor exceeds deployed/routed set | `services/pom.xml:35`–`:45`; `docker-compose.microservices.yml:118` | Decide core vs extracted writer; add migration, route, CI, observability one service at a time | Enabled service independently deployable and reversible | 35 | P0-03 |
| P1-05 | P1 | Data | Billing/notification service | Base profiles allow `ddl-auto: update` | `services/hyrrapp-billing-service/src/main/resources/application.yaml:23`; `services/hyrrapp-notification-service/src/main/resources/application.yaml:26` | Make migration/validation path explicit per environment | No runtime DDL in production; drift fails startup | 8 | P0-03 |
| P1-06 | P1 | Performance | Interviewer/search/analytics | In-memory filtering and scale risk | `src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:100`; `src/main/java/com/hyrrapp/modules/search/abuse/controller/SearchAbuseProtectionController.java:1` | DB tenant predicates, paging, query plans and load data | No tenant leakage; latency within chosen SLO | 10 | P0-01 |
| P1-07 | P1 | Roles | HR | Persona mapping undefined | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:3`–`:43` | Decide existing-company-role mapping or authorize new role; update UI/API tests | Explicit HR scope and journey | 5 | P0-02 |
| P1-08 | P1 | Reliability | Eventbus/automation/webhooks | Duplicate/replay semantics unverified | `src/main/java/com/hyrrapp/modules/eventbus/EventBusController.java:32`; `src/main/java/com/hyrrapp/modules/webhook/controller/WebhookEndpointController.java:1` | Crash, retry, duplicate and dead-letter tests | Exactly-once business effect where required; recoverable delivery | 8 | P0-03 |
| P2-01 | P2 | Operations | Core/services | Restore and rollback proof absent | `deploy/k8s/11-backup-cronjob.yaml:1`; `services/DATABASE_MIGRATION_GOVERNANCE.md:69` | Restore isolated backup; integrity check; rollback drill | Measured RPO/RTO and signed evidence | 15 | P0-03 |
| P2-02 | P2 | Capacity | Core/search/services | Sustained load/outage proof absent | `docker-compose.microservices.yml:55`; `.github/workflows/ci-cd.yml:125` | Representative load and dependency outage tests; tune alerts | Documented capacity and incident thresholds | 12 | P1-04 |
| P2-03 | P2 | Docs | Architecture/operations | Inventories may lag current worktree | `docs/README.md:1`; `services/DATABASE_MIGRATION_GOVERNANCE.md:11` | Reconcile API, route, table, CI and ownership source | Source-backed docs at release commit | 8 | P1-01, P1-04 |

### Launch gates as spreadsheet checkboxes

| Gate ID | Required for | Pass condition | Evidence owner |
|---|---|---|---|
| G-01 | Beta/GA | P0-01/P0-02 two-company denial matrix passes | Security/backend |
| G-02 | Beta/GA | Core and enabled-service migrations pass clean and upgrade rehearsal | Data/platform |
| G-03 | Beta/GA | Financial concurrency, idempotency and webhook tests pass on PostgreSQL | Billing/QA |
| G-04 | Beta/GA | Required CI checks green on release commit; no unintended skips | Release engineering |
| G-05 | Beta/GA | Candidate, recruiter, owner and support launch paths pass built-browser E2E | Frontend/QA |
| G-06 | GA | Restore and rollback drill meets agreed RPO/RTO | Operations |
| G-07 | Scale-out | Each enabled service has unique writer, route, migration, CI, telemetry and reversal plan | Architecture/platform |

## 8. Verification boundary and audit metadata

| Item | Current observation and limit |
|---|---|
| Source inventory | 10,733 Java files under `src/main/java`; 1,349 under `src/test/java`; 46 immediate `modules/` packages; 15 reactor modules. Filename counts do not prove runtime behavior. |
| SQL inventory | 46 core Flyway SQL files, 384 historical core manual SQL files, 40 service SQL schema/migration files. A line-anchored scan of the core Flyway baseline found 505 `CREATE TABLE` statements and 493 distinct simple table identifiers. These are source counts, not a live-table count. `src/main/resources/db/migration/V1__core_schema_baseline.sql:1` is source evidence only. |
| Frontend inventory | 765 literal `<Route path=` occurrences in `frontend/src/app/routes.tsx:215` onward; mapped aliases add routes beyond that literal count. 490 HTML files under `frontend/app/` and `frontend/auth/`. |
| Working tree at audit | `git status --short`: 267 modified, 150 deleted, 75 untracked status entries **before this report was added**. Many include owner-page migration and billing changes. Existing changes were not altered. |
| Files/directories inspected | `AGENTS.md`; `rules/ui/rules.md`; `rules/backend/rules.md`; `rules/db/rules.md`; `README.md`; `docs/README.md`; `docs/audits/README.md`; `docs/audits/phase-1-table-reduction.md`; `src/main/resources/db/README.md`; `services/DATABASE_MIGRATION_GOVERNANCE.md`; `pom.xml`; `services/pom.xml`; `frontend/package.json`; representative paths cited in Sections 1–7; `src/main/resources/application*.yaml`; `src/test/resources/application.yaml`; core/service migration inventories; `docker-compose*.yml`; `frontend/nginx.conf`; `frontend/src/app/routes.tsx`; `.github/workflows/*.yml`; `deploy/k8s/` inventory. |
| Not executed | No Maven, npm, Docker, database migration, live query, browser test or service startup was run for this report. No `.env` file was opened. Test/build/deployment outcome on this checkout remains unverified. |
| Audit depth | Complete immediate module and reactor inventory plus targeted high-risk code inspection. This is **not** a line-by-line review of all 10,733 main Java files or a table-by-table audit of a live database. Revisit ratings when executed evidence is available. |

## 9. Product and platform feature roadmap (proposals)

These are **new or completed capabilities to consider**, separate from defects. Confirm customer need and whether a similar capability already exists before implementation. Do not add dependencies just to match a target standard in `rules/ui/rules.md`; `frontend/package.json:19` shows the installed baseline.

| Feature ID | Recommendation | Why / user outcome | Current evidence or uncertainty | Priority | Estimated days | Prerequisite and acceptance criterion |
|---|---|---|---|---|---:|---|
| F-01 | Explicit company-context selector with clear active-company indicator | Prevent ambiguous admin/company actions | Implicit first-company choice `src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:117`; tenant header resolution `src/main/java/com/hyrrapp/common/tenant/TenantAuthorizationServiceImpl.java:227` | P0 | 7 | P0-01; switch validates membership, updates UI context and cannot expose another tenant |
| F-02 | User-visible session/device management and forced re-auth on revocation | Give users control after compromise | Revocation API `src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:223`; UI completeness unverified | P1 | 7 | P0-08; revoked session immediately loses protected access |
| F-03 | Billing transaction and refund status timeline | Explain pending, failed and reconciled financial actions | Checkout/refund services exist `src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutOrchestrationServiceImpl.java:541`; `src/main/java/com/hyrrapp/modules/billing/refund/RefundOrchestrationServiceImpl.java:157` | P1 | 10 | P0-04; customer sees authoritative state and correlation ID, no duplicate action |
| F-04 | Tenant-scoped operational replay and reconciliation console | Allow safe recovery of failed events/webhooks | Event history API `src/main/java/com/hyrrapp/modules/eventbus/EventBusController.java:32`; recovery path `src/main/java/com/hyrrapp/modules/webhook/recovery/WebhookRecoveryServiceImpl.java:1` | P1 | 12 | P1-08; bounded replay, role approval and immutable audit |
| F-05 | Candidate privacy/export/deletion status page | Make data handling visible and accountable | Candidate/resume modules exist `src/main/java/com/hyrrapp/modules/candidate/analytics/controller/CandidateCareerAnalyticsController.java:1`; `src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/controller/ResumeJobAlignmentController.java:1` | P1 | 12 | P0-10; state matches retention/legal-hold rules and tests |
| F-06 | Support-side tenant and permission explanation panel | Reduce wrong-tenant support actions | Broad support routes `src/main/java/com/hyrrapp/config/SecurityConfig.java:353`–`:438` | P1 | 8 | P0-02; shows why an action is permitted without revealing PII |
| F-07 | Migration and deployment readiness dashboard | Make release gates visible to operators | CI/migration definitions `.github/workflows/ci-cd.yml:55`; `src/main/resources/application.yaml:54` | P2 | 10 | G-01–G-07 automated evidence links; no manual “green” claims |
| F-08 | Saved search and recommendations quality controls | Improve matching after core journeys are stable | Search/recommendation controllers exist `src/main/java/com/hyrrapp/modules/search/abuse/controller/SearchAbuseProtectionController.java:1`; `src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:1` | P2 | 12 | P1-06; tenant-safe results, opt-out and measured relevance |

**Defer until after GA:** further AI screening, fraud visualization and additional admin dashboards without validated customer demand. The repository already has large integration, fraud, recommendation and support surfaces (`src/main/java/com/hyrrapp/modules/integration/ai/OpenAiScreeningController.java:1`; `src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:1`; `src/main/java/com/hyrrapp/modules/support/admin/controller/SupportAdminConfigurationController.java:1`). A feature count increase is not a release gate.

## 10. What to reduce, simplify or retire

No deletion is approved by this report. These are **candidate reductions** with explicit safeguards.

| Reduction ID | Candidate | Why | Evidence | Safe sequence and exit criterion | Priority | Est. Days |
|---|---|---|---|---|---|---:|
| R-01 | Retire duplicate legacy owner URLs/assets only after parity | Two maintained browser surfaces increase regression scope | React aliases `frontend/src/app/routes.tsx:614`; static fallback `frontend/nginx.conf:116`; deleted files in current `git status --short` | Inventory links and users; prove parity and redirects; remove only after deployment telemetry shows no breakage | P1 | 8 |
| R-02 | Reduce overly large role controllers | Local repository access and business logic multiply ownership checks | `src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:63`, `:269` | Extract service methods behind stable API; preserve endpoints; security tests before/after | P1 | 12 |
| R-03 | Reduce redundant aliases and support/admin navigation after usage study | 765 literal React routes and many support workspaces raise maintenance cost | `frontend/src/app/routes.tsx:215`, `:772`; 490 legacy HTML files | Map canonical URL, preserve redirects and bookmarks, deprecate with telemetry | P2 | 10 |
| R-04 | Consolidate migrations and schema ownership documentation, not live tables by name | Shared database and multiple baselines make ownership hard to audit | `src/main/resources/db/README.md:3`; `services/DATABASE_MIGRATION_GOVERNANCE.md:11`; `docker-compose.microservices.yml:160` | Assign table owners and validate live usage before any merge; follow `docs/audits/phase-1-table-reduction.md:1` | P1 | 12 |
| R-05 | Remove runtime schema update in service production paths | Prevent unexpected DDL at startup | `services/hyrrapp-billing-service/src/main/resources/application.yaml:23`; `services/hyrrapp-notification-service/src/main/resources/application.yaml:26` | Version migration, rehearsal, `validate`; check actual prod override before changing | P0 | 8 |
| R-06 | Simplify CI and release selection | Multiple partial matrices can hide untested services | `.github/workflows/ci-cd.yml:55`; `.github/workflows/microservices-ci.yml:69`; `.github/workflows/microservices-release.yml:50` | One required-test manifest per deployment shape; targeted release dry run | P0 | 6 |
| R-07 | Prune unneeded service extraction plans, not reactor source blindly | Only a subset is deployed; each new service adds contracts, DB, CI and on-call load | `services/pom.xml:31`–`:45`; `docker-compose.microservices.yml:118`–`:235` | Decide “core-owned”, “candidate”, or “active” per service; postpone extraction without independent scale need | P1 | 5 |

**Database reduction rule:** A prior table-reduction study reports a historical live count, but its snapshot is not current proof (`docs/audits/phase-1-table-reduction.md:1`). Do not drop or merge a table based on a similar name, zero scan counter, empty estimate, or missing repository reference. Require owner, exact rows, FK/dependency graph, retention/legal hold, read/write observation window, backup and rollback before any destructive migration.

## 11. Delivery sequence and staffing model

| Phase | Sprint weeks | Primary work | Checkpoint |
|---|---|---|---|
| 0. Freeze and baseline | 0–1 | Stabilize current working tree, select deployment profile, capture current CI and schema state | Release candidate commit identified; no invented test results |
| 1. P0 isolation and finance | 1–4 | P0-01–P0-10, PostgreSQL rehearsal, release filter correction | G-01–G-04 pass |
| 2. Controlled beta | 5–10 | Candidate/recruiter/owner/support journeys, scoped tenants, monitoring and support playbook | G-05; rollback and manual incident path ready |
| 3. GA hardening | 7–20 | P1 route parity, CSP, full roles, service ownership, support and operational drills | G-06; measured SLO and recovery evidence |
| 4. Service scale-out | 14–32 | One service at a time with contract/migration/observability/cutover | G-07 per service; no dual writer |

| Capacity assumption | Planning effect |
|---|---|
| Four dedicated contributors | Ranges above; work on DB, security, frontend and QA can overlap after shared contracts stabilize |
| Two dedicated contributors | Approximately 1.5–2× elapsed range; P0 and browser validation compete for the same people |
| External payment, email, SSO or cloud approval delays | Add calendar time; not included in person-days |
| Unexpected legacy data repair or production migration drift | Re-plan after isolated snapshot rehearsal; no fixed estimate is defensible before inventory |

## 12. Spreadsheet columns and maintenance instructions

Suggested workbook sheets: **Scorecard**, **Dimensions**, **Core Modules**, **Services**, **Personas**, **Security & Data**, **Backlog**, **Features**, **Reduction Candidates**, **Launch Gates**, **Timeline**, and **Evidence**. Use `Task ID`, `Feature ID`, `Reduction ID`, and `Gate ID` as unique keys. Add owner, target sprint, status (`proposed`, `in progress`, `blocked`, `verified`), actual effort, verification link, and decision date columns when importing. Keep **source evidence**, **test result**, and **production observation** in separate columns so a file citation is never treated as a passed release gate.

Update this report after the current uncommitted changes are committed and CI has run. Until then, use the ratings and dates for prioritization only.

## Appendix A. Core baseline table declaration inventory

This is a source declaration inventory from the clean-install Flyway baseline, not a live PostgreSQL inventory or approval to remove tables. Repeated declarations are counted in the `Statements` column; the first line is cited.

| Table identifier | Statements | First source declaration |
|---|---:|---|
| `admin_incident_timeline` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14114` |
| `admin_incidents` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14080` |
| `api_idempotency_records` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4364` |
| `api_integration_configs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8477` |
| `application_assignment_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8307` |
| `application_collaboration_comments` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:12846` |
| `application_documents` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10110` |
| `application_followup_tasks` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:12868` |
| `application_response_commitments` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11080` |
| `application_screening_assessments` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:9788` |
| `application_screening_item_assessments` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:9821` |
| `application_status_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:51` |
| `auth_refresh_tokens` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8112` |
| `automation_executions` | 2 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:330` |
| `automation_rules` | 2 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:308` |
| `availability_slots` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4707` |
| `background_job_definitions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7092` |
| `background_job_executions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7076` |
| `background_jobs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7037` |
| `billing_account_credit_balances` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5999` |
| `billing_accounts` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1350` |
| `billing_addon_products` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1626` |
| `billing_addon_purchases` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1952` |
| `billing_audit_integrity_runs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7321` |
| `billing_audit_logs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1931` |
| `billing_cache_generations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7124` |
| `billing_cache_invalidation_events` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7135` |
| `billing_checkout_sessions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1571` |
| `billing_coupon_redemptions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1519` |
| `billing_coupons` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1486` |
| `billing_credit_ledger` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1969` |
| `billing_entitlement_definitions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6042` |
| `billing_entitlement_evaluations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6059` |
| `billing_entitlement_overrides` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2081` |
| `billing_feature_audit_events` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6159` |
| `billing_feature_catalog` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11825` |
| `billing_feature_dependencies` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6146` |
| `billing_financial_adjustments` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6016` |
| `billing_financial_ledger_entries` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5970` |
| `billing_idempotency_records` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2025` |
| `billing_invoice_deliveries` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5744` |
| `billing_invoice_delivery_attempts` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5772` |
| `billing_invoice_documents` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5718` |
| `billing_invoice_lines` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2440` |
| `billing_invoice_sequences` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2480` |
| `billing_invoices` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1740` |
| `billing_organization_profiles` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6517` |
| `billing_overage_policies` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6426` |
| `billing_ownership_transfers` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6545` |
| `billing_payment_allocations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15067` |
| `billing_payment_recovery_attempts` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2207` |
| `billing_payment_recovery_cases` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2160` |
| `billing_payment_transactions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1687` |
| `billing_permission_assignments` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6653` |
| `billing_permission_audit_logs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6677` |
| `billing_plan_capabilities` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6125` |
| `billing_plan_change_operations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1443` |
| `billing_plan_price_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1321` |
| `billing_plan_versions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1276` |
| `billing_quota_policies` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6290` |
| `billing_quota_reservations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6315` |
| `billing_reconciliation_discrepancies` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2316` |
| `billing_reconciliation_runs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2288` |
| `billing_refunds` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1845` |
| `billing_retention_snapshots` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7399` |
| `billing_revenue_snapshots` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7372` |
| `billing_risk_assessments` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7208` |
| `billing_risk_case_events` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7272` |
| `billing_risk_cases` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7249` |
| `billing_risk_policies` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7188` |
| `billing_risk_signals` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7235` |
| `billing_security_authorization_audits` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7161` |
| `billing_security_incidents` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15017` |
| `billing_settings` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1916` |
| `billing_subscription_cancellations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2236` |
| `billing_subscription_entitlements` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2055` |
| `billing_subscription_lifecycle_events` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2266` |
| `billing_subscription_plans` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1246` |
| `billing_subscription_reconciliation_audits` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:13853` |
| `billing_subscription_renewals` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2110` |
| `billing_subscriptions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1653` |
| `billing_tax_calculation_records` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5883` |
| `billing_tax_categories` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5809` |
| `billing_tax_jurisdictions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5791` |
| `billing_tax_profiles` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5854` |
| `billing_tax_rule_components` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5842` |
| `billing_tax_rules` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5818` |
| `billing_temporary_restrictions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15044` |
| `billing_tenant_diagnostics_logs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6567` |
| `billing_trial_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1397` |
| `billing_usage_adjustments` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6239` |
| `billing_usage_metrics` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6192` |
| `billing_usage_overages` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6454` |
| `billing_usage_period_summaries` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6373` |
| `billing_usage_reconciliation_logs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6479` |
| `billing_usage_records` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6210` |
| `billing_usage_rollovers` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6405` |
| `billing_webhook_events` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1985` |
| `blocks` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2923` |
| `bulk_job_batches` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:9651` |
| `bulk_job_row_results` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:9687` |
| `calendar_audit_logs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4925` |
| `calendar_connections` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:211` |
| `calendar_event_reschedule_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4743` |
| `calendar_events` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4564` |
| `calendar_participants` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4616` |
| `calendar_permissions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4639` |
| `calendar_privacy_requests` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5124` |
| `calendar_reminders` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4859` |
| `calendar_security_settings` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5107` |
| `calendar_sync_conflicts` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5050` |
| `calendar_sync_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4836` |
| `calendar_user_preferences` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4968` |
| `calendar_webhook_deliveries` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10223` |
| `calendars` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4539` |
| `calibration_action_items` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11783` |
| `calibration_consensus_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11805` |
| `calibration_discussion_comments` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11769` |
| `calibration_discussion_topics` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11745` |
| `candidate_analytics_preferences` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11577` |
| `candidate_application_priorities` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11249` |
| `candidate_cover_letters` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11208` |
| `candidate_evaluations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8285` |
| `candidate_interview_practice_sessions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11438` |
| `candidate_interview_prep_checklist_items` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11357` |
| `candidate_interview_prep_plans` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11330` |
| `candidate_interview_prep_templates` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11463` |
| `candidate_interview_private_notes` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11414` |
| `candidate_job_matches` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5483` |
| `candidate_planner_reminders` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11296` |
| `candidate_planner_tasks` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11268` |
| `candidate_prep_resource_bookmarks` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11400` |
| `candidate_reconciliation_audits` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15963` |
| `candidate_reusable_answers` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11222` |
| `candidate_saved_comparisons` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11055` |
| `communication_messages` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8587` |
| `companies` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:355` |
| `company_activity_logs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8635` |
| `company_change_requests` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8656` |
| `company_documents` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8674` |
| `company_duplicate_investigations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4384` |
| `company_holidays` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5005` |
| `company_invitations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:715` |
| `company_media` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7864` |
| `company_members` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:416` |
| `company_onboardings` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:751` |
| `company_ownership_transfers` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:767` |
| `company_policy_override_audits` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:13901` |
| `company_policy_overrides` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:13878` |
| `company_registration_drafts` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1184` |
| `company_registration_email_verifications` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1221` |
| `company_requisition_workflow_templates` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:12635` |
| `company_role_permissions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8689` |
| `company_scheduling_policies` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5018` |
| `company_seat_allocation_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6629` |
| `company_seat_allocations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6603` |
| `company_seat_policies` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6590` |
| `company_verification_cases` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1025` |
| `company_verification_sync_events` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1056` |
| `company_verifications` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:674` |
| `customer_support_preferences` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16397` |
| `dead_letter_messages` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14153` |
| `departments` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:489` |
| `distributed_cache_invalidation_events` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14257` |
| `distributed_cache_policies` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14241` |
| `duplicate_detection_cases` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15931` |
| `email_messages` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:176` |
| `email_templates` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8509` |
| `employer_verification_requests` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:9603` |
| `enterprise_contract_approval_records` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6785` |
| `enterprise_contract_documents` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6817` |
| `enterprise_contract_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6800` |
| `enterprise_contract_versions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6752` |
| `enterprise_contracts` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6698` |
| `environments` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2528` |
| `event_attendance_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4795` |
| `event_attendances` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4766` |
| `event_reconciliation_items` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14214` |
| `event_reconciliation_runs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14189` |
| `external_calendar_events` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:242` |
| `external_identities` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8701` |
| `fair_hiring_audit_logs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11177` |
| `fair_hiring_configurations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11131` |
| `fair_hiring_reveal_events` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11157` |
| `feature_audit_events` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3397` |
| `feature_audit_logs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2870` |
| `feature_evaluation_daily_aggregates` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2843` |
| `feature_evaluation_events` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2815` |
| `feature_flag_company_override_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2715` |
| `feature_flag_company_overrides` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2683` |
| `feature_flag_dependencies` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2772` |
| `feature_flag_dependency_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2794` |
| `feature_flag_environment_configs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2547` |
| `feature_flag_rollouts` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2599` |
| `feature_flag_schedule_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2664` |
| `feature_flag_schedules` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2630` |
| `feature_flag_targeting_rules` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2569` |
| `feature_flags` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2497` |
| `final_hiring_confirmations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10659` |
| `follows` | 2 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2740` |
| `generated_reports` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8524` |
| `global_referral_policies` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16053` |
| `global_referral_policy_audits` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16117` |
| `global_referral_policy_versions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16071` |
| `hiring_calibration_workspaces` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11718` |
| `hiring_decision_actions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10369` |
| `hiring_decisions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:9834` |
| `identity_login_states` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:613` |
| `identity_provider_configurations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:591` |
| `inbound_webhook_events` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8382` |
| `individual_poster_verifications` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:9155` |
| `integration_activity_logs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3020` |
| `integration_alert_incidents` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3661` |
| `integration_alert_notification_logs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3694` |
| `integration_alert_rules` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3643` |
| `integration_audit_runs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2940` |
| `integration_compliance_policies` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3914` |
| `integration_config_approvals` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3854` |
| `integration_config_audits` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3813` |
| `integration_config_promotions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3790` |
| `integration_config_validations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3774` |
| `integration_consent_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3265` |
| `integration_consents` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3224` |
| `integration_credentials` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3103` |
| `integration_deliveries` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3039` |
| `integration_environment_configs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3738` |
| `integration_environments` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3712` |
| `integration_external_accounts` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3163` |
| `integration_external_resource_mappings` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3339` |
| `integration_governance_audit_logs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3882` |
| `integration_import_items` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3358` |
| `integration_instances` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2988` |
| `integration_integrity_verification_runs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3952` |
| `integration_logs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8544` |
| `integration_oauth_transactions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3134` |
| `integration_providers` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:2959` |
| `integration_retention_executions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3934` |
| `integration_sync_checkpoints` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3321` |
| `integration_sync_runs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3285` |
| `integration_wizard_sessions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3063` |
| `interview_assignments` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10184` |
| `interview_evaluation_drafts` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8962` |
| `interview_evaluation_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10310` |
| `interview_evaluations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:635` |
| `interview_notes` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8976` |
| `interview_plan_rounds` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10166` |
| `interview_plans` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10148` |
| `interview_prep_checklists` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5556` |
| `interview_prep_resources` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11380` |
| `interview_status_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:106` |
| `interviews` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:67` |
| `job_alert_deliveries` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:9135` |
| `job_alerts` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7813` |
| `job_application_submission_ledger` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8321` |
| `job_applications` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:26` |
| `job_categories` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:9255` |
| `job_collection_items` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:9090` |
| `job_collections` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:9075` |
| `job_feedbacks` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:9104` |
| `job_form_versions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8222` |
| `job_forms` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8207` |
| `job_fraud_reports` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:9578` |
| `job_offer_actions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10444` |
| `job_offers` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:9983` |
| `job_posting_quotas` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8849` |
| `job_postings` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5155` |
| `job_promotions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:9036` |
| `job_quota_usage_ledger` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8998` |
| `job_requisition_audits` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8938` |
| `job_requisitions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8892` |
| `job_risk_assessments` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:9554` |
| `job_screening_criteria` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:9750` |
| `job_screening_criterion_items` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:9771` |
| `job_stars` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8836` |
| `job_syndication_publications` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:9711` |
| `location_references` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:9299` |
| `migration_ledger_records` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8788` |
| `moderation_reports` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8556` |
| `moderation_settings` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8576` |
| `notification_preferences` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:149` |
| `notification_settings` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8610` |
| `notifications` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:122` |
| `oauth_states` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:268` |
| `offer_delivery_attempts` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10509` |
| `offer_negotiations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10041` |
| `offer_terms` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10027` |
| `outbox_consumer_inbox` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6994` |
| `outbox_events` | 2 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:284` |
| `platform_api_keys` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3190` |
| `platform_assets` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8438` |
| `platform_configuration_changes` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14125` |
| `platform_operations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8420` |
| `platform_reset_requests` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8453` |
| `platform_settings` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8469` |
| `pre_hire_evidence_submissions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10636` |
| `pre_hire_requirement_templates` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10539` |
| `pre_hire_verification_cases` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10598` |
| `pre_hire_workflows` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10563` |
| `profile_enrichment_audit_events` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15810` |
| `profile_enrichment_conflicts` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15784` |
| `profile_enrichment_field_changes` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15764` |
| `profile_enrichment_operations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15732` |
| `recommendation_activities` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5345` |
| `recommendation_background_tasks` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5442` |
| `recommendation_configs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5271` |
| `recommendation_evaluation_runs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:13925` |
| `recommendation_experiment_assignments` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5661` |
| `recommendation_experiment_audit_logs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5693` |
| `recommendation_experiment_exposures` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5675` |
| `recommendation_experiment_variants` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5641` |
| `recommendation_experiments` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5610` |
| `recommendation_fairness_assessments` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:13986` |
| `recommendation_feedback` | 2 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5219` |
| `recommendation_governance_audits` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14011` |
| `recommendation_governance_findings` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:13958` |
| `recommendation_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5321` |
| `recommendation_impressions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5243` |
| `recommendation_metric_snapshots` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5576` |
| `recruiter_candidate_notes` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11666` |
| `recruiter_tasks` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5527` |
| `recruitment_analytics_daily_metrics` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10976` |
| `recruitment_audit_logs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10838` |
| `recruitment_communication_delivery_attempts` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10765` |
| `recruitment_communication_templates` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10690` |
| `recruitment_communications` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10715` |
| `recruitment_enforcement_audits` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:13825` |
| `recruitment_idempotency_records` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:13811` |
| `recruitment_legal_holds` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10913` |
| `recruitment_notification_deliveries` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10933` |
| `recruitment_privacy_requests` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10874` |
| `recruitment_quota_reservations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:13769` |
| `recruitment_reconciliation_logs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10813` |
| `recruitment_retention_policies` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10896` |
| `recruitment_stages` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8266` |
| `recruitment_task_assignments` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:9870` |
| `recruitment_usage_ledgers` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:13793` |
| `recruitment_usage_periods` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:13746` |
| `referral_audit_findings` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16013` |
| `referral_audit_histories` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16037` |
| `referral_emergency_control_audits` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16162` |
| `referral_emergency_controls` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16137` |
| `requisition_approval_stages` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:12608` |
| `resume_contact_extractions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15275` |
| `resume_employment_timelines` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15497` |
| `resume_experience_extractions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15321` |
| `resume_extraction_provenances` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15564` |
| `resume_extraction_results` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15134` |
| `resume_extraction_stagings` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15676` |
| `resume_layout_adaptations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15212` |
| `resume_parsing_quota_audit_events` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15893` |
| `resume_parsing_quota_ledgers` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15847` |
| `resume_parsing_results` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15164` |
| `resume_parsing_usage_operations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15869` |
| `resume_processing_attempts` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15653` |
| `resume_processing_jobs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15598` |
| `resume_processing_stages` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15632` |
| `resume_qualification_extractions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15347` |
| `resume_quality_assessments` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15529` |
| `resume_review_audit_events` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15705` |
| `resume_section_recognitions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15243` |
| `resume_skill_canonicalizations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15393` |
| `resume_version_audits` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15188` |
| `resume_versions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15102` |
| `role_activation_profiles` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:998` |
| `saga_execution_events` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8179` |
| `saga_instances` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8136` |
| `saga_step_executions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8160` |
| `saved_candidate_cohorts` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11684` |
| `scorecard_criteria` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10264` |
| `scorecards` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:10244` |
| `search_alert_deliveries` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14403` |
| `search_alert_execution_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14420` |
| `search_execution_histories` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14444` |
| `search_export_audit_records` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14563` |
| `search_export_jobs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14503` |
| `search_popular_queries` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14302` |
| `search_recent_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14287` |
| `search_recovery_audits` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14659` |
| `search_reports` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14536` |
| `search_saved_searches` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14371` |
| `search_templates` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14472` |
| `search_workspace_collection_items` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14604` |
| `search_workspace_collections` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14586` |
| `search_workspace_resource_preferences` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14622` |
| `search_workspace_user_settings` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14643` |
| `secret_rotation_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7354` |
| `skill_aliases` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:9286` |
| `skill_review_items` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:15421` |
| `skills` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:863` |
| `subscription_exception_applications` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6916` |
| `subscription_exception_approvals` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6886` |
| `subscription_exception_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6900` |
| `subscription_exceptions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:6835` |
| `super_admin_audit_logs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:783` |
| `support_agent_availabilities` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16292` |
| `support_agent_availability_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16309` |
| `support_attachments` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16560` |
| `support_business_schedules` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16649` |
| `support_chat_messages` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16215` |
| `support_chat_sessions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16182` |
| `support_conversations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16236` |
| `support_holiday_calendars` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16637` |
| `support_inbound_email_events` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16276` |
| `support_messages` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16252` |
| `support_schedule_operating_periods` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16666` |
| `support_sla_breach_records` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16726` |
| `support_sla_clock_transitions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16691` |
| `support_sla_deadline_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16747` |
| `support_ticket_allowed_transitions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16448` |
| `support_ticket_audits` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16483` |
| `support_ticket_feedback` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16408` |
| `support_ticket_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16514` |
| `support_ticket_lifecycle_config_audits` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16467` |
| `support_ticket_resolutions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16541` |
| `support_ticket_sla_clocks` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16673` |
| `support_ticket_sla_deadlines` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16701` |
| `support_ticket_status_definitions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16431` |
| `support_tickets` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:16321` |
| `system_announcements` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8622` |
| `talent_pool_activity_logs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11702` |
| `talent_pool_member_tags` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11649` |
| `talent_pool_members` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11622` |
| `talent_pools` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:11602` |
| `user_availability_exceptions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4688` |
| `user_career_breaks` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7723` |
| `user_career_goals` | 2 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:970` |
| `user_causes` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7713` |
| `user_certifications` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7565` |
| `user_consent_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7940` |
| `user_consents` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7925` |
| `user_correction_requests` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7991` |
| `user_courses` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7684` |
| `user_data_export_requests` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7956` |
| `user_deletion_requests` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7975` |
| `user_documents` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7828` |
| `user_educations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7547` |
| `user_experience_profiles` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:848` |
| `user_experiences` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7524` |
| `user_honors` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7622` |
| `user_interest_dimensions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5402` |
| `user_interest_profiles` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5377` |
| `user_job_preferences` | 2 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:900` |
| `user_learning_objectives` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5506` |
| `user_onboarding_progress` | 2 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:982` |
| `user_organizations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7697` |
| `user_patents` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7653` |
| `user_preferences` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:517` |
| `user_preferred_employment_types` | 2 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:961` |
| `user_preferred_job_titles` | 2 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:934` |
| `user_preferred_locations` | 2 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:952` |
| `user_preferred_work_modes` | 2 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:943` |
| `user_profile_metric_snapshots` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8044` |
| `user_profile_privacies` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7885` |
| `user_profile_recommendation_states` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8029` |
| `user_profile_views` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8012` |
| `user_profiles` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:828` |
| `user_projects` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7583` |
| `user_publications` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7637` |
| `user_recommendation_preferences` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5301` |
| `user_saved_jobs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:5205` |
| `user_search_histories` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:8717` |
| `user_search_preferences` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14323` |
| `user_skills` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:874` |
| `user_test_scores` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7669` |
| `user_volunteers` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7603` |
| `user_working_hours` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4663` |
| `users` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:7` |
| `verification_audit_events` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1156` |
| `verification_background_jobs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4462` |
| `verification_bulk_item_results` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4271` |
| `verification_bulk_operations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4245` |
| `verification_case_sla_trackers` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4313` |
| `verification_change_requests` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1197` |
| `verification_conversations` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4171` |
| `verification_documents` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1110` |
| `verification_escalation_history` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4342` |
| `verification_events` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:701` |
| `verification_message_read_states` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4228` |
| `verification_messages` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4199` |
| `verification_report_exports` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4500` |
| `verification_reviews` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1140` |
| `verification_signals` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1170` |
| `verification_sla_policies` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4291` |
| `verification_stages` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1075` |
| `verification_workflow_definitions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3972` |
| `verification_workflow_stage_definitions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:4004` |
| `verification_workflow_versions` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3987` |
| `webhook_configs` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3441` |
| `webhook_dead_letters` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3512` |
| `webhook_deliveries` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3482` |
| `webhook_recovery_audits` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:3530` |
| `workflow_emergency_audits` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14064` |
| `workflow_kill_switches` | 1 | `src/main/resources/db/migration/V1__core_schema_baseline.sql:14051` |

## Appendix B. SQL artifact inventory

The historical core manual files are **not** scanned by Flyway. Service SQL may be a baseline or a versioned migration; check each service configuration before assuming it is applied. Paths are cited at line 1 to support spreadsheet import.

| Scope | SQL artifact | Source |
|---|---|---|
| Core Flyway | `V1__core_schema_baseline.sql` | `src/main/resources/db/migration/V1__core_schema_baseline.sql:1` |
| Core Flyway | `V1_1__durable_password_reset_tokens.sql` | `src/main/resources/db/migration/V1_1__durable_password_reset_tokens.sql:1` |
| Core Flyway | `V1_10__iam_assignment_integrity.sql` | `src/main/resources/db/migration/V1_10__iam_assignment_integrity.sql:1` |
| Core Flyway | `V1_11__iam_assignment_expiration.sql` | `src/main/resources/db/migration/V1_11__iam_assignment_expiration.sql:1` |
| Core Flyway | `V1_12__iam_assignment_lifecycle_invalidation.sql` | `src/main/resources/db/migration/V1_12__iam_assignment_lifecycle_invalidation.sql:1` |
| Core Flyway | `V1_13__policy_governance_lifecycle.sql` | `src/main/resources/db/migration/V1_13__policy_governance_lifecycle.sql:1` |
| Core Flyway | `V1_14__distributed_policy_enforcement.sql` | `src/main/resources/db/migration/V1_14__distributed_policy_enforcement.sql:1` |
| Core Flyway | `V1_15__iam_access_request_workflows_module_41.sql` | `src/main/resources/db/migration/V1_15__iam_access_request_workflows_module_41.sql:1` |
| Core Flyway | `V1_16__canonical_role_registry_module_11.sql` | `src/main/resources/db/migration/V1_16__canonical_role_registry_module_11.sql:1` |
| Core Flyway | `V1_17__role_registry_governance_requests.sql` | `src/main/resources/db/migration/V1_17__role_registry_governance_requests.sql:1` |
| Core Flyway | `V1_18__role_registry_authority_lifecycle.sql` | `src/main/resources/db/migration/V1_18__role_registry_authority_lifecycle.sql:1` |
| Core Flyway | `V1_19__iam_delegation_module_42.sql` | `src/main/resources/db/migration/V1_19__iam_delegation_module_42.sql:1` |
| Core Flyway | `V1_2__persistent_trusted_devices.sql` | `src/main/resources/db/migration/V1_2__persistent_trusted_devices.sql:1` |
| Core Flyway | `V1_20__iam_temporal_request_window.sql` | `src/main/resources/db/migration/V1_20__iam_temporal_request_window.sql:1` |
| Core Flyway | `V1_21__iam_grant_boundaries.sql` | `src/main/resources/db/migration/V1_21__iam_grant_boundaries.sql:1` |
| Core Flyway | `V1_22__iam_delegation_acceptance_and_cancellation.sql` | `src/main/resources/db/migration/V1_22__iam_delegation_acceptance_and_cancellation.sql:1` |
| Core Flyway | `V1_23__align_iam_request_digest_column_types.sql` | `src/main/resources/db/migration/V1_23__align_iam_request_digest_column_types.sql:1` |
| Core Flyway | `V1_24__pam_jit_lifecycle_integrity.sql` | `src/main/resources/db/migration/V1_24__pam_jit_lifecycle_integrity.sql:1` |
| Core Flyway | `V1_25__governance_enrollment_foundation.sql` | `src/main/resources/db/migration/V1_25__governance_enrollment_foundation.sql:1` |
| Core Flyway | `V1_26__iam_temporal_access_module_43.sql` | `src/main/resources/db/migration/V1_26__iam_temporal_access_module_43.sql:1` |
| Core Flyway | `V1_27__iam_privileged_access_module_44.sql` | `src/main/resources/db/migration/V1_27__iam_privileged_access_module_44.sql:1` |
| Core Flyway | `V1_28__iam_sod_and_dual_control_module_45.sql` | `src/main/resources/db/migration/V1_28__iam_sod_and_dual_control_module_45.sql:1` |
| Core Flyway | `V1_29__iam_jml_lifecycle_module_46.sql` | `src/main/resources/db/migration/V1_29__iam_jml_lifecycle_module_46.sql:1` |
| Core Flyway | `V1_3__bind_refresh_credentials_to_sessions.sql` | `src/main/resources/db/migration/V1_3__bind_refresh_credentials_to_sessions.sql:1` |
| Core Flyway | `V1_30__iam_access_certification_module_47.sql` | `src/main/resources/db/migration/V1_30__iam_access_certification_module_47.sql:1` |
| Core Flyway | `V1_31__iam_access_risk_detection_module_48.sql` | `src/main/resources/db/migration/V1_31__iam_access_risk_detection_module_48.sql:1` |
| Core Flyway | `V1_32__iam_compliance_governance_module_49.sql` | `src/main/resources/db/migration/V1_32__iam_compliance_governance_module_49.sql:1` |
| Core Flyway | `V1_33__iam_remediation_exceptions_module_50.sql` | `src/main/resources/db/migration/V1_33__iam_remediation_exceptions_module_50.sql:1` |
| Core Flyway | `V1_34__iam_admin_dashboard_and_role_governance_module_51.sql` | `src/main/resources/db/migration/V1_34__iam_admin_dashboard_and_role_governance_module_51.sql:1` |
| Core Flyway | `V1_35__iam_permission_catalog_hierarchy_matrix_module_52.sql` | `src/main/resources/db/migration/V1_35__iam_permission_catalog_hierarchy_matrix_module_52.sql:1` |
| Core Flyway | `V1_36__iam_identity_explorer_effective_access_module_53.sql` | `src/main/resources/db/migration/V1_36__iam_identity_explorer_effective_access_module_53.sql:1` |
| Core Flyway | `V1_37__iam_company_access_governance_module_54.sql` | `src/main/resources/db/migration/V1_37__iam_company_access_governance_module_54.sql:1` |
| Core Flyway | `V1_38__iam_enterprise_governance_hub_module_55.sql` | `src/main/resources/db/migration/V1_38__iam_enterprise_governance_hub_module_55.sql:1` |
| Core Flyway | `V1_39__enforce_checkout_session_idempotency.sql` | `src/main/resources/db/migration/V1_39__enforce_checkout_session_idempotency.sql:1` |
| Core Flyway | `V1_4__iam_audit_ledger.sql` | `src/main/resources/db/migration/V1_4__iam_audit_ledger.sql:1` |
| Core Flyway | `V1_40__enforce_invoice_generation_idempotency.sql` | `src/main/resources/db/migration/V1_40__enforce_invoice_generation_idempotency.sql:1` |
| Core Flyway | `V1_41__enforce_refund_request_idempotency.sql` | `src/main/resources/db/migration/V1_41__enforce_refund_request_idempotency.sql:1` |
| Core Flyway | `V1_42__enforce_subscription_cancellation_idempotency.sql` | `src/main/resources/db/migration/V1_42__enforce_subscription_cancellation_idempotency.sql:1` |
| Core Flyway | `V1_43__protect_payment_recovery_attempt_concurrency.sql` | `src/main/resources/db/migration/V1_43__protect_payment_recovery_attempt_concurrency.sql:1` |
| Core Flyway | `V1_44__scope_refund_request_idempotency_to_transaction.sql` | `src/main/resources/db/migration/V1_44__scope_refund_request_idempotency_to_transaction.sql:1` |
| Core Flyway | `V1_45__protect_invoice_document_concurrency.sql` | `src/main/resources/db/migration/V1_45__protect_invoice_document_concurrency.sql:1` |
| Core Flyway | `V1_5__iam_foundation_evidence.sql` | `src/main/resources/db/migration/V1_5__iam_foundation_evidence.sql:1` |
| Core Flyway | `V1_6__iam_inventory_snapshots.sql` | `src/main/resources/db/migration/V1_6__iam_inventory_snapshots.sql:1` |
| Core Flyway | `V1_7__iam_verification_runs.sql` | `src/main/resources/db/migration/V1_7__iam_verification_runs.sql:1` |
| Core Flyway | `V1_8__role_hierarchy_module_21.sql` | `src/main/resources/db/migration/V1_8__role_hierarchy_module_21.sql:1` |
| Core Flyway | `V1_9__iam_access_assignments_module_22.sql` | `src/main/resources/db/migration/V1_9__iam_access_assignments_module_22.sql:1` |
| Core historical | `V100_1__offer_delivery_negotiation_and_acceptance.sql` | `src/main/resources/db/manual/V100_1__offer_delivery_negotiation_and_acceptance.sql:1` |
| Core historical | `V100_2__support_ticket_audit_append_only.sql` | `src/main/resources/db/manual/V100_2__support_ticket_audit_append_only.sql:1` |
| Core historical | `V101_1__pre_hire_verification_and_hiring_confirmation.sql` | `src/main/resources/db/manual/V101_1__pre_hire_verification_and_hiring_confirmation.sql:1` |
| Core historical | `V102_1__recruitment_communication_management.sql` | `src/main/resources/db/manual/V102_1__recruitment_communication_management.sql:1` |
| Core historical | `V103_1__recruitment_transactional_outbox.sql` | `src/main/resources/db/manual/V103_1__recruitment_transactional_outbox.sql:1` |
| Core historical | `V104_1__recruitment_consumer_inbox_and_idempotency.sql` | `src/main/resources/db/manual/V104_1__recruitment_consumer_inbox_and_idempotency.sql:1` |
| Core historical | `V105_1__recruitment_distributed_consistency_and_recovery.sql` | `src/main/resources/db/manual/V105_1__recruitment_distributed_consistency_and_recovery.sql:1` |
| Core historical | `V106_1__recruitment_audit_privacy_retention_and_governance.sql` | `src/main/resources/db/manual/V106_1__recruitment_audit_privacy_retention_and_governance.sql:1` |
| Core historical | `V107_1__recruitment_notifications_background_jobs_and_retries.sql` | `src/main/resources/db/manual/V107_1__recruitment_notifications_background_jobs_and_retries.sql:1` |
| Core historical | `V108_1__recruitment_analytics_reporting_and_read_models.sql` | `src/main/resources/db/manual/V108_1__recruitment_analytics_reporting_and_read_models.sql:1` |
| Core historical | `V109_1__recruitment_caching_and_performance_optimization.sql` | `src/main/resources/db/manual/V109_1__recruitment_caching_and_performance_optimization.sql:1` |
| Core historical | `V110_1__verified_employer_and_job_authenticity_trust_network.sql` | `src/main/resources/db/manual/V110_1__verified_employer_and_job_authenticity_trust_network.sql:1` |
| Core historical | `V111_1__salary_transparency_and_offer_comparison_workspace.sql` | `src/main/resources/db/manual/V111_1__salary_transparency_and_offer_comparison_workspace.sql:1` |
| Core historical | `V112_1__candidate_application_transparency_and_response_commitments.sql` | `src/main/resources/db/manual/V112_1__candidate_application_transparency_and_response_commitments.sql:1` |
| Core historical | `V113_1__fair_hiring_blind_screening_and_bias_guardrails.sql` | `src/main/resources/db/manual/V113_1__fair_hiring_blind_screening_and_bias_guardrails.sql:1` |
| Core historical | `V114_1__candidate_career_passport_and_reusable_application_kit.sql` | `src/main/resources/db/manual/V114_1__candidate_career_passport_and_reusable_application_kit.sql:1` |
| Core historical | `V115_1__candidate_application_priority_follow_up_and_deadline_planner.sql` | `src/main/resources/db/manual/V115_1__candidate_application_priority_follow_up_and_deadline_planner.sql:1` |
| Core historical | `V116_1__candidate_interview_prep_resource_library_and_practice_tracker.sql` | `src/main/resources/db/manual/V116_1__candidate_interview_prep_resource_library_and_practice_tracker.sql:1` |
| Core historical | `V117_1__candidate_application_outcome_and_career_analytics.sql` | `src/main/resources/db/manual/V117_1__candidate_application_outcome_and_career_analytics.sql:1` |
| Core historical | `V118_1__recruiter_talent_pools_candidate_rediscovery_and_saved_cohorts.sql` | `src/main/resources/db/manual/V118_1__recruiter_talent_pools_candidate_rediscovery_and_saved_cohorts.sql:1` |
| Core historical | `V119_1__collaborative_hiring_calibration_and_decision_consensus.sql` | `src/main/resources/db/manual/V119_1__collaborative_hiring_calibration_and_decision_consensus.sql:1` |
| Core historical | `V120_1__centralized_subscription_feature_catalog_and_entitlement_registry.sql` | `src/main/resources/db/manual/V120_1__centralized_subscription_feature_catalog_and_entitlement_registry.sql:1` |
| Core historical | `V121_1__super_admin_dynamic_subscription_plan_builder.sql` | `src/main/resources/db/manual/V121_1__super_admin_dynamic_subscription_plan_builder.sql:1` |
| Core historical | `V122_1__advanced_hiring_requisitions_approval_workflow_subscription.sql` | `src/main/resources/db/manual/V122_1__advanced_hiring_requisitions_approval_workflow_subscription.sql:1` |
| Core historical | `V123_1__collaborative_hiring_pipeline_and_candidate_workflow.sql` | `src/main/resources/db/manual/V123_1__collaborative_hiring_pipeline_and_candidate_workflow.sql:1` |
| Core historical | `V124_1__advanced_interview_evaluation_scorecards_and_hiring_decisions.sql` | `src/main/resources/db/manual/V124_1__advanced_interview_evaluation_scorecards_and_hiring_decisions.sql:1` |
| Core historical | `V125_1__advanced_interview_scheduling_and_communication_entitlements.sql` | `src/main/resources/db/manual/V125_1__advanced_interview_scheduling_and_communication_entitlements.sql:1` |
| Core historical | `V126_1__enterprise_recruitment_analytics_and_team_performance_entitlements.sql` | `src/main/resources/db/manual/V126_1__enterprise_recruitment_analytics_and_team_performance_entitlements.sql:1` |
| Core historical | `V127_1__recruitment_entitlement_enforcement_and_usage_quotas.sql` | `src/main/resources/db/manual/V127_1__recruitment_entitlement_enforcement_and_usage_quotas.sql:1` |
| Core historical | `V128_1__subscription_reconciliation_and_payment_events.sql` | `src/main/resources/db/manual/V128_1__subscription_reconciliation_and_payment_events.sql:1` |
| Core historical | `V129_1__company_policy_overrides_and_feature_eligibility.sql` | `src/main/resources/db/manual/V129_1__company_policy_overrides_and_feature_eligibility.sql:1` |
| Core historical | `V130_1__recommendation_governance_and_quality.sql` | `src/main/resources/db/manual/V130_1__recommendation_governance_and_quality.sql:1` |
| Core historical | `V131_1__workflow_automation_and_emergency_controls.sql` | `src/main/resources/db/manual/V131_1__workflow_automation_and_emergency_controls.sql:1` |
| Core historical | `V132_1__super_admin_operations_governance.sql` | `src/main/resources/db/manual/V132_1__super_admin_operations_governance.sql:1` |
| Core historical | `V133_1__messaging_reliability_dead_letter_and_reconciliation.sql` | `src/main/resources/db/manual/V133_1__messaging_reliability_dead_letter_and_reconciliation.sql:1` |
| Core historical | `V134_1__distributed_cache_strategy_and_invalidation.sql` | `src/main/resources/db/manual/V134_1__distributed_cache_strategy_and_invalidation.sql:1` |
| Core historical | `V135_1__search_history_and_popular_queries.sql` | `src/main/resources/db/manual/V135_1__search_history_and_popular_queries.sql:1` |
| Core historical | `V136_1__user_search_preferences_and_relevance_optimization.sql` | `src/main/resources/db/manual/V136_1__user_search_preferences_and_relevance_optimization.sql:1` |
| Core historical | `V137_1__saved_searches_and_automated_search_alerts.sql` | `src/main/resources/db/manual/V137_1__saved_searches_and_automated_search_alerts.sql:1` |
| Core historical | `V138_1__search_history_and_search_templates.sql` | `src/main/resources/db/manual/V138_1__search_history_and_search_templates.sql:1` |
| Core historical | `V139_1__search_export_and_report_management.sql` | `src/main/resources/db/manual/V139_1__search_export_and_report_management.sql:1` |
| Core historical | `V140_1__search_workspace_and_collections.sql` | `src/main/resources/db/manual/V140_1__search_workspace_and_collections.sql:1` |
| Core historical | `V141_1__search_zero_result_recovery_and_recommendations.sql` | `src/main/resources/db/manual/V141_1__search_zero_result_recovery_and_recommendations.sql:1` |
| Core historical | `V142_1__canonical_billing_database_and_integrity_constraints.sql` | `src/main/resources/db/manual/V142_1__canonical_billing_database_and_integrity_constraints.sql:1` |
| Core historical | `V143_1__financial_ledger_allocations_and_invoicing_hardening.sql` | `src/main/resources/db/manual/V143_1__financial_ledger_allocations_and_invoicing_hardening.sql:1` |
| Core historical | `V144_1__billing_audit_logs_and_financial_reconciliation_indexes.sql` | `src/main/resources/db/manual/V144_1__billing_audit_logs_and_financial_reconciliation_indexes.sql:1` |
| Core historical | `V145_1__billing_encryption_and_pii_protection.sql` | `src/main/resources/db/manual/V145_1__billing_encryption_and_pii_protection.sql:1` |
| Core historical | `V146_1__billing_abuse_detection_and_rate_limiting.sql` | `src/main/resources/db/manual/V146_1__billing_abuse_detection_and_rate_limiting.sql:1` |
| Core historical | `V147_1__resume_intelligence_parsing_domain_and_versioning.sql` | `src/main/resources/db/manual/V147_1__resume_intelligence_parsing_domain_and_versioning.sql:1` |
| Core historical | `V148_1__resume_intelligence_layout_adaptation.sql` | `src/main/resources/db/manual/V148_1__resume_intelligence_layout_adaptation.sql:1` |
| Core historical | `V149_1__resume_intelligence_section_recognition.sql` | `src/main/resources/db/manual/V149_1__resume_intelligence_section_recognition.sql:1` |
| Core historical | `V150_1__resume_intelligence_contact_extraction.sql` | `src/main/resources/db/manual/V150_1__resume_intelligence_contact_extraction.sql:1` |
| Core historical | `V151_1__resume_intelligence_experience_extraction.sql` | `src/main/resources/db/manual/V151_1__resume_intelligence_experience_extraction.sql:1` |
| Core historical | `V152_1__resume_intelligence_qualifications_extraction.sql` | `src/main/resources/db/manual/V152_1__resume_intelligence_qualifications_extraction.sql:1` |
| Core historical | `V153_1__resume_intelligence_skill_taxonomy_and_canonicalization.sql` | `src/main/resources/db/manual/V153_1__resume_intelligence_skill_taxonomy_and_canonicalization.sql:1` |
| Core historical | `V154_1__resume_intelligence_employment_timeline.sql` | `src/main/resources/db/manual/V154_1__resume_intelligence_employment_timeline.sql:1` |
| Core historical | `V155_1__resume_intelligence_quality_assessment.sql` | `src/main/resources/db/manual/V155_1__resume_intelligence_quality_assessment.sql:1` |
| Core historical | `V156_1__resume_intelligence_extraction_provenance.sql` | `src/main/resources/db/manual/V156_1__resume_intelligence_extraction_provenance.sql:1` |
| Core historical | `V157_1__resume_intelligence_async_orchestration.sql` | `src/main/resources/db/manual/V157_1__resume_intelligence_async_orchestration.sql:1` |
| Core historical | `V158_1__resume_intelligence_extraction_review_staging.sql` | `src/main/resources/db/manual/V158_1__resume_intelligence_extraction_review_staging.sql:1` |
| Core historical | `V159_1__resume_intelligence_profile_enrichment.sql` | `src/main/resources/db/manual/V159_1__resume_intelligence_profile_enrichment.sql:1` |
| Core historical | `V160_1__resume_intelligence_parsing_quota_and_usage.sql` | `src/main/resources/db/manual/V160_1__resume_intelligence_parsing_quota_and_usage.sql:1` |
| Core historical | `V161_1__resume_intelligence_job_matching_and_explainable_scoring.sql` | `src/main/resources/db/manual/V161_1__resume_intelligence_job_matching_and_explainable_scoring.sql:1` |
| Core historical | `V162_1__resume_duplicate_detection_and_candidate_reconciliation.sql` | `src/main/resources/db/manual/V162_1__resume_duplicate_detection_and_candidate_reconciliation.sql:1` |
| Core historical | `V163_1__resume_intelligence_admin_operations_and_monitoring.sql` | `src/main/resources/db/manual/V163_1__resume_intelligence_admin_operations_and_monitoring.sql:1` |
| Core historical | `V164_1__referral_architecture_and_integration_readiness.sql` | `src/main/resources/db/manual/V164_1__referral_architecture_and_integration_readiness.sql:1` |
| Core historical | `V165_1__referral_database_schema_and_versioned_migration_framework.sql` | `src/main/resources/db/manual/V165_1__referral_database_schema_and_versioned_migration_framework.sql:1` |
| Core historical | `V166_1__referral_multi_tenant_isolation_and_db_security.sql` | `src/main/resources/db/manual/V166_1__referral_multi_tenant_isolation_and_db_security.sql:1` |
| Core historical | `V167_1__referral_audit_logging_and_admin_action_history.sql` | `src/main/resources/db/manual/V167_1__referral_audit_logging_and_admin_action_history.sql:1` |
| Core historical | `V168_1__referral_configuration_and_feature_flags.sql` | `src/main/resources/db/manual/V168_1__referral_configuration_and_feature_flags.sql:1` |
| Core historical | `V169_1__referral_data_integrity_and_migration_safety.sql` | `src/main/resources/db/manual/V169_1__referral_data_integrity_and_migration_safety.sql:1` |
| Core historical | `V170_1__referral_campaign_lifecycle_management.sql` | `src/main/resources/db/manual/V170_1__referral_campaign_lifecycle_management.sql:1` |
| Core historical | `V171_1__referral_campaign_job_associations.sql` | `src/main/resources/db/manual/V171_1__referral_campaign_job_associations.sql:1` |
| Core historical | `V172_1__referral_bounty_rules_and_eligibility.sql` | `src/main/resources/db/manual/V172_1__referral_bounty_rules_and_eligibility.sql:1` |
| Core historical | `V173_1__referral_tokens_and_collision_prevention.sql` | `src/main/resources/db/manual/V173_1__referral_tokens_and_collision_prevention.sql:1` |
| Core historical | `V174_1__referral_link_lifecycle_expiration_and_revocation.sql` | `src/main/resources/db/manual/V174_1__referral_link_lifecycle_expiration_and_revocation.sql:1` |
| Core historical | `V175_1__referral_link_distribution_and_sharing_interactions.sql` | `src/main/resources/db/manual/V175_1__referral_link_distribution_and_sharing_interactions.sql:1` |
| Core historical | `V176_1__referral_attribution_persistence_and_first_touch_engine.sql` | `src/main/resources/db/manual/V176_1__referral_attribution_persistence_and_first_touch_engine.sql:1` |
| Core historical | `V177_1__referral_multi_click_attribution_and_conflict_resolution.sql` | `src/main/resources/db/manual/V177_1__referral_multi_click_attribution_and_conflict_resolution.sql:1` |
| Core historical | `V178_1__referral_campaign_approval_and_policy_versioning.sql` | `src/main/resources/db/manual/V178_1__referral_campaign_approval_and_policy_versioning.sql:1` |
| Core historical | `V179_1__referral_risk_scoring_and_fraud_assessment.sql` | `src/main/resources/db/manual/V179_1__referral_risk_scoring_and_fraud_assessment.sql:1` |
| Core historical | `V180_1__referral_self_referral_and_identity_validation.sql` | `src/main/resources/db/manual/V180_1__referral_self_referral_and_identity_validation.sql:1` |
| Core historical | `V181_1__duplicate_candidate_application_and_resume_detection.sql` | `src/main/resources/db/manual/V181_1__duplicate_candidate_application_and_resume_detection.sql:1` |
| Core historical | `V182_1__disposable_email_detection_and_suspicious_account_screening.sql` | `src/main/resources/db/manual/V182_1__disposable_email_detection_and_suspicious_account_screening.sql:1` |
| Core historical | `V183_1__referral_velocity_limiting_and_automated_abuse_prevention.sql` | `src/main/resources/db/manual/V183_1__referral_velocity_limiting_and_automated_abuse_prevention.sql:1` |
| Core historical | `V184_1__device_network_and_behavioral_anomaly_detection.sql` | `src/main/resources/db/manual/V184_1__device_network_and_behavioral_anomaly_detection.sql:1` |
| Core historical | `V185_1__coordinated_fraud_ring_detection_and_referral_abuse_analysis.sql` | `src/main/resources/db/manual/V185_1__coordinated_fraud_ring_detection_and_referral_abuse_analysis.sql:1` |
| Core historical | `V186_1__fraud_review_queue_and_enforcement_policies.sql` | `src/main/resources/db/manual/V186_1__fraud_review_queue_and_enforcement_policies.sql:1` |
| Core historical | `V187_1__fraud_rule_versioning_threshold_calibration_and_monitoring.sql` | `src/main/resources/db/manual/V187_1__fraud_rule_versioning_threshold_calibration_and_monitoring.sql:1` |
| Core historical | `V188_1__resume_intelligence_referral_integration.sql` | `src/main/resources/db/manual/V188_1__resume_intelligence_referral_integration.sql:1` |
| Core historical | `V189_1__referral_resume_completeness_validation_and_eligibility.sql` | `src/main/resources/db/manual/V189_1__referral_resume_completeness_validation_and_eligibility.sql:1` |
| Core historical | `V19_1__verification_bulk_actions.sql` | `src/main/resources/db/manual/V19_1__verification_bulk_actions.sql:1` |
| Core historical | `V190_1__candidate_application_attribution_and_recruitment_record_linking.sql` | `src/main/resources/db/manual/V190_1__candidate_application_attribution_and_recruitment_record_linking.sql:1` |
| Core historical | `V191_1__referral_lifecycle_state_machine_and_transition_validation.sql` | `src/main/resources/db/manual/V191_1__referral_lifecycle_state_machine_and_transition_validation.sql:1` |
| Core historical | `V192_1__recruitment_event_integration_and_reliable_event_processing.sql` | `src/main/resources/db/manual/V192_1__recruitment_event_integration_and_reliable_event_processing.sql:1` |
| Core historical | `V193_1__interview_scheduling_events_and_conditional_micro_reward_eligibility.sql` | `src/main/resources/db/manual/V193_1__interview_scheduling_events_and_conditional_micro_reward_eligibility.sql:1` |
| Core historical | `V194_1__verified_hiring_offer_acceptance_and_joining_confirmation.sql` | `src/main/resources/db/manual/V194_1__verified_hiring_offer_acceptance_and_joining_confirmation.sql:1` |
| Core historical | `V195_1__candidate_rejection_withdrawal_cancellation_and_early_termination.sql` | `src/main/resources/db/manual/V195_1__candidate_rejection_withdrawal_cancellation_and_early_termination.sql:1` |
| Core historical | `V196_1__candidate_consent_referral_disclosure_and_verification_evidence.sql` | `src/main/resources/db/manual/V196_1__candidate_consent_referral_disclosure_and_verification_evidence.sql:1` |
| Core historical | `V197_1__company_referral_funding_and_available_balance_management.sql` | `src/main/resources/db/manual/V197_1__company_referral_funding_and_available_balance_management.sql:1` |
| Core historical | `V198_1__campaign_budget_allocation_and_bounty_reservation_engine.sql` | `src/main/resources/db/manual/V198_1__campaign_budget_allocation_and_bounty_reservation_engine.sql:1` |
| Core historical | `V199_1__configurable_bounty_tiers_and_reward_calculation_policies.sql` | `src/main/resources/db/manual/V199_1__configurable_bounty_tiers_and_reward_calculation_policies.sql:1` |
| Core historical | `V20_1__verification_sla_and_escalation.sql` | `src/main/resources/db/manual/V20_1__verification_sla_and_escalation.sql:1` |
| Core historical | `V200_1__platform_commission_service_fees_and_reward_distribution_rules.sql` | `src/main/resources/db/manual/V200_1__platform_commission_service_fees_and_reward_distribution_rules.sql:1` |
| Core historical | `V201_1__multi_currency_money_representation_and_currency_precision_controls.sql` | `src/main/resources/db/manual/V201_1__multi_currency_money_representation_and_currency_precision_controls.sql:1` |
| Core historical | `V202_1__budget_consumption_reservation_release_and_financial_limit_enforcement.sql` | `src/main/resources/db/manual/V202_1__budget_consumption_reservation_release_and_financial_limit_enforcement.sql:1` |
| Core historical | `V203_1__company_budget_reconciliation_and_financial_discrepancy_detection.sql` | `src/main/resources/db/manual/V203_1__company_budget_reconciliation_and_financial_discrepancy_detection.sql:1` |
| Core historical | `V204_1__campaign_suspension_cancellation_and_unused_budget_recovery.sql` | `src/main/resources/db/manual/V204_1__campaign_suspension_cancellation_and_unused_budget_recovery.sql:1` |
| Core historical | `V205_1__referral_reward_tax_classification_withholding_and_compliance.sql` | `src/main/resources/db/manual/V205_1__referral_reward_tax_classification_withholding_and_compliance.sql:1` |
| Core historical | `V206_1__referral_immutable_double_entry_financial_ledger.sql` | `src/main/resources/db/manual/V206_1__referral_immutable_double_entry_financial_ledger.sql:1` |
| Core historical | `V207_1__referral_ledger_account_hierarchy_and_transaction_classification.sql` | `src/main/resources/db/manual/V207_1__referral_ledger_account_hierarchy_and_transaction_classification.sql:1` |
| Core historical | `V208_1__referral_atomic_journal_posting_and_balanced_invariants.sql` | `src/main/resources/db/manual/V208_1__referral_atomic_journal_posting_and_balanced_invariants.sql:1` |
| Core historical | `V209_1__referral_concurrent_wallet_operations_and_deterministic_locking.sql` | `src/main/resources/db/manual/V209_1__referral_concurrent_wallet_operations_and_deterministic_locking.sql:1` |
| Core historical | `V21_1__notification_email_idempotency.sql` | `src/main/resources/db/manual/V21_1__notification_email_idempotency.sql:1` |
| Core historical | `V21_2__duplicate_detection_and_idempotency.sql` | `src/main/resources/db/manual/V21_2__duplicate_detection_and_idempotency.sql:1` |
| Core historical | `V210_1__referral_reward_escrow_allocation_and_pending_payable_management.sql` | `src/main/resources/db/manual/V210_1__referral_reward_escrow_allocation_and_pending_payable_management.sql:1` |
| Core historical | `V211_1__referral_retention_period_tracking_and_reward_maturation_engine.sql` | `src/main/resources/db/manual/V211_1__referral_retention_period_tracking_and_reward_maturation_engine.sql:1` |
| Core historical | `V212_1__referral_early_termination_refunds_and_compensating_ledger_transactions.sql` | `src/main/resources/db/manual/V212_1__referral_early_termination_refunds_and_compensating_ledger_transactions.sql:1` |
| Core historical | `V213_1__referral_ledger_integrity_verification_and_financial_reconciliation.sql` | `src/main/resources/db/manual/V213_1__referral_ledger_integrity_verification_and_financial_reconciliation.sql:1` |
| Core historical | `V214_1__referral_financial_period_closing_snapshots_and_historical_verification.sql` | `src/main/resources/db/manual/V214_1__referral_financial_period_closing_snapshots_and_historical_verification.sql:1` |
| Core historical | `V215_1__referral_reward_domain_transformation_and_hirr_credits_business_rules.sql` | `src/main/resources/db/manual/V215_1__referral_reward_domain_transformation_and_hirr_credits_business_rules.sql:1` |
| Core historical | `V216_1__referral_financial_components_refactoring_and_credit_ledger_integration.sql` | `src/main/resources/db/manual/V216_1__referral_financial_components_refactoring_and_credit_ledger_integration.sql:1` |
| Core historical | `V217_1__referral_data_migration_historical_integrity_and_credit_verification.sql` | `src/main/resources/db/manual/V217_1__referral_data_migration_historical_integrity_and_credit_verification.sql:1` |
| Core historical | `V218_1__unified_hirr_credits_wallet_architecture_and_ownership.sql` | `src/main/resources/db/manual/V218_1__unified_hirr_credits_wallet_architecture_and_ownership.sql:1` |
| Core historical | `V219_1__immutable_hirr_credits_transaction_ledger_and_balance_integrity.sql` | `src/main/resources/db/manual/V219_1__immutable_hirr_credits_transaction_ledger_and_balance_integrity.sql:1` |
| Core historical | `V22_1__verification_rbac_permissions.sql` | `src/main/resources/db/manual/V22_1__verification_rbac_permissions.sql:1` |
| Core historical | `V220_1__credit_award_issuance_eligibility_and_duplicate_prevention.sql` | `src/main/resources/db/manual/V220_1__credit_award_issuance_eligibility_and_duplicate_prevention.sql:1` |
| Core historical | `V220_10__credit_refunds_cancellations_expiration_and_spent_credit_reversal_policies.sql` | `src/main/resources/db/manual/V220_10__credit_refunds_cancellations_expiration_and_spent_credit_reversal_policies.sql:1` |
| Core historical | `V220_11__credit_transaction_history_statements_and_audit_evidence.sql` | `src/main/resources/db/manual/V220_11__credit_transaction_history_statements_and_audit_evidence.sql:1` |
| Core historical | `V220_12__candidate_referral_center_and_dashboard.sql` | `src/main/resources/db/manual/V220_12__candidate_referral_center_and_dashboard.sql:1` |
| Core historical | `V220_13__referral_link_creation_sharing_drawer_and_campaign_discovery.sql` | `src/main/resources/db/manual/V220_13__referral_link_creation_sharing_drawer_and_campaign_discovery.sql:1` |
| Core historical | `V220_14__referral_progress_tracker_and_lifecycle_visualization.sql` | `src/main/resources/db/manual/V220_14__referral_progress_tracker_and_lifecycle_visualization.sql:1` |
| Core historical | `V220_15__global_referral_policy_credit_reward_configuration.sql` | `src/main/resources/db/manual/V220_15__global_referral_policy_credit_reward_configuration.sql:1` |
| Core historical | `V220_16__emergency_referral_suspension_and_credit_issuance_killswitch.sql` | `src/main/resources/db/manual/V220_16__emergency_referral_suspension_and_credit_issuance_killswitch.sql:1` |
| Core historical | `V220_17__referral_dispute_resolution_and_authorized_credit_adjustments.sql` | `src/main/resources/db/manual/V220_17__referral_dispute_resolution_and_authorized_credit_adjustments.sql:1` |
| Core historical | `V220_18__referral_audit_explorer_and_compliance_reporting.sql` | `src/main/resources/db/manual/V220_18__referral_audit_explorer_and_compliance_reporting.sql:1` |
| Core historical | `V220_19__referral_performance_analytics_indexes.sql` | `src/main/resources/db/manual/V220_19__referral_performance_analytics_indexes.sql:1` |
| Core historical | `V220_2__credit_maturation_expiration_and_lifecycle_management.sql` | `src/main/resources/db/manual/V220_2__credit_maturation_expiration_and_lifecycle_management.sql:1` |
| Core historical | `V220_20__administrative_separation_of_duties_and_dual_control.sql` | `src/main/resources/db/manual/V220_20__administrative_separation_of_duties_and_dual_control.sql:1` |
| Core historical | `V220_21__referral_event_idempotency_transactional_outbox_and_recovery.sql` | `src/main/resources/db/manual/V220_21__referral_event_idempotency_transactional_outbox_and_recovery.sql:1` |
| Core historical | `V220_22__background_worker_coordination_and_credit_lifecycle_processing.sql` | `src/main/resources/db/manual/V220_22__background_worker_coordination_and_credit_lifecycle_processing.sql:1` |
| Core historical | `V220_23__referral_notifications_email_delivery_and_lifecycle_communication.sql` | `src/main/resources/db/manual/V220_23__referral_notifications_email_delivery_and_lifecycle_communication.sql:1` |
| Core historical | `V220_24__referral_data_privacy_retention_deletion_and_sensitive_info_protection.sql` | `src/main/resources/db/manual/V220_24__referral_data_privacy_retention_deletion_and_sensitive_info_protection.sql:1` |
| Core historical | `V220_3__credit_reservation_consumption_and_reversals.sql` | `src/main/resources/db/manual/V220_3__credit_reservation_consumption_and_reversals.sql:1` |
| Core historical | `V220_4__configurable_credit_valuation_pricing_rules_and_redemption_policies.sql` | `src/main/resources/db/manual/V220_4__configurable_credit_valuation_pricing_rules_and_redemption_policies.sql:1` |
| Core historical | `V220_5__subscription_plan_redemption_and_entitlement_activation_integration.sql` | `src/main/resources/db/manual/V220_5__subscription_plan_redemption_and_entitlement_activation_integration.sql:1` |
| Core historical | `V220_6__addon_plan_redemption_and_feature_entitlement_integration.sql` | `src/main/resources/db/manual/V220_6__addon_plan_redemption_and_feature_entitlement_integration.sql:1` |
| Core historical | `V220_7__resume_intelligence_parsing_and_profile_enrichment_credit_consumption.sql` | `src/main/resources/db/manual/V220_7__resume_intelligence_parsing_and_profile_enrichment_credit_consumption.sql:1` |
| Core historical | `V220_8__job_campaigns_featured_listings_and_recruitment_feature_credit_consumption.sql` | `src/main/resources/db/manual/V220_8__job_campaigns_featured_listings_and_recruitment_feature_credit_consumption.sql:1` |
| Core historical | `V220_9__credit_redemption_failure_recovery_idempotency_and_reconciliation.sql` | `src/main/resources/db/manual/V220_9__credit_redemption_failure_recovery_idempotency_and_reconciliation.sql:1` |
| Core historical | `V221_1__bounded_search_and_worker_indexes.sql` | `src/main/resources/db/manual/V221_1__bounded_search_and_worker_indexes.sql:1` |
| Core historical | `V222_1__job_requirements_classification_and_preferred_skills_mapping.sql` | `src/main/resources/db/manual/V222_1__job_requirements_classification_and_preferred_skills_mapping.sql:1` |
| Core historical | `V223_1__recruiter_response_commitments_and_responsiveness_signals.sql` | `src/main/resources/db/manual/V223_1__recruiter_response_commitments_and_responsiveness_signals.sql:1` |
| Core historical | `V224_1__meaningful_recruiter_response_measurement_and_confidence.sql` | `src/main/resources/db/manual/V224_1__meaningful_recruiter_response_measurement_and_confidence.sql:1` |
| Core historical | `V225_1__application_timeline_and_lifecycle_integration.sql` | `src/main/resources/db/manual/V225_1__application_timeline_and_lifecycle_integration.sql:1` |
| Core historical | `V226_1__database_migration_safety_and_data_integrity.sql` | `src/main/resources/db/manual/V226_1__database_migration_safety_and_data_integrity.sql:1` |
| Core historical | `V227_1__post_launch_metrics_candidate_experience_and_improvement_governance.sql` | `src/main/resources/db/manual/V227_1__post_launch_metrics_candidate_experience_and_improvement_governance.sql:1` |
| Core historical | `V228_1__support_system_audit_baseline.sql` | `src/main/resources/db/manual/V228_1__support_system_audit_baseline.sql:1` |
| Core historical | `V229_1__support_requirements_and_workflow_specification.sql` | `src/main/resources/db/manual/V229_1__support_requirements_and_workflow_specification.sql:1` |
| Core historical | `V23_1__verification_audit_evidence_history.sql` | `src/main/resources/db/manual/V23_1__verification_audit_evidence_history.sql:1` |
| Core historical | `V230_1__database_migration_management_and_schema_evolution_governance.sql` | `src/main/resources/db/manual/V230_1__database_migration_management_and_schema_evolution_governance.sql:1` |
| Core historical | `V231_1__transactional_outbox_and_idempotent_consumer_governance.sql` | `src/main/resources/db/manual/V231_1__transactional_outbox_and_idempotent_consumer_governance.sql:1` |
| Core historical | `V232_1__support_identity_integration_and_role_lifecycle.sql` | `src/main/resources/db/manual/V232_1__support_identity_integration_and_role_lifecycle.sql:1` |
| Core historical | `V233_1__support_authorization_and_permission_policies.sql` | `src/main/resources/db/manual/V233_1__support_authorization_and_permission_policies.sql:1` |
| Core historical | `V234_1__support_team_membership_and_organizational_scope.sql` | `src/main/resources/db/manual/V234_1__support_team_membership_and_organizational_scope.sql:1` |
| Core historical | `V235_1__customer_identity_verification_and_sensitive_operations.sql` | `src/main/resources/db/manual/V235_1__customer_identity_verification_and_sensitive_operations.sql:1` |
| Core historical | `V236_1__tenant_isolation_and_cross_service_authorization.sql` | `src/main/resources/db/manual/V236_1__tenant_isolation_and_cross_service_authorization.sql:1` |
| Core historical | `V237_1__support_ticket_service_and_unique_ticket_references.sql` | `src/main/resources/db/manual/V237_1__support_ticket_service_and_unique_ticket_references.sql:1` |
| Core historical | `V238_1__ticket_categories_subcategories_tags_and_custom_fields.sql` | `src/main/resources/db/manual/V238_1__ticket_categories_subcategories_tags_and_custom_fields.sql:1` |
| Core historical | `V239_1__ticket_priority_severity_urgency_and_impact_classification.sql` | `src/main/resources/db/manual/V239_1__ticket_priority_severity_urgency_and_impact_classification.sql:1` |
| Core historical | `V240_1__ticket_lifecycle_state_machine_and_status_transitions.sql` | `src/main/resources/db/manual/V240_1__ticket_lifecycle_state_machine_and_status_transitions.sql:1` |
| Core historical | `V241_1__ticket_history_resolution_records_and_auditable_activity_timeline.sql` | `src/main/resources/db/manual/V241_1__ticket_history_resolution_records_and_auditable_activity_timeline.sql:1` |
| Core historical | `V242_1__ticket_reopening_cancellation_followup_and_confirmation.sql` | `src/main/resources/db/manual/V242_1__ticket_reopening_cancellation_followup_and_confirmation.sql:1` |
| Core historical | `V243_1__customer_support_preferences_feedback_and_satisfaction.sql` | `src/main/resources/db/manual/V243_1__customer_support_preferences_feedback_and_satisfaction.sql:1` |
| Core historical | `V243_2__persist_customer_support_feedback_idempotency.sql` | `src/main/resources/db/manual/V243_2__persist_customer_support_feedback_idempotency.sql:1` |
| Core historical | `V244_1__support_agent_workspace_and_unified_ticket_inbox.sql` | `src/main/resources/db/manual/V244_1__support_agent_workspace_and_unified_ticket_inbox.sql:1` |
| Core historical | `V245_1__support_queue_management_routing_and_assignment.sql` | `src/main/resources/db/manual/V245_1__support_queue_management_routing_and_assignment.sql:1` |
| Core historical | `V246_1__support_agent_ownership_ticket_transfer_and_collaboration.sql` | `src/main/resources/db/manual/V246_1__support_agent_ownership_ticket_transfer_and_collaboration.sql:1` |
| Core historical | `V247_1__support_internal_notes_and_collaboration.sql` | `src/main/resources/db/manual/V247_1__support_internal_notes_and_collaboration.sql:1` |
| Core historical | `V248_1__support_agent_workload_availability_and_skills.sql` | `src/main/resources/db/manual/V248_1__support_agent_workload_availability_and_skills.sql:1` |
| Core historical | `V249_1__support_conversation_and_message_lifecycle.sql` | `src/main/resources/db/manual/V249_1__support_conversation_and_message_lifecycle.sql:1` |
| Core historical | `V25_1__verification_status_synchronization.sql` | `src/main/resources/db/manual/V25_1__verification_status_synchronization.sql:1` |
| Core historical | `V250_1__support_attachment_service_and_storage.sql` | `src/main/resources/db/manual/V250_1__support_attachment_service_and_storage.sql:1` |
| Core historical | `V251_1__attachment_validation_malware_scanning_and_quarantine.sql` | `src/main/resources/db/manual/V251_1__attachment_validation_malware_scanning_and_quarantine.sql:1` |
| Core historical | `V252_1__support_saved_replies_and_templates.sql` | `src/main/resources/db/manual/V252_1__support_saved_replies_and_templates.sql:1` |
| Core historical | `V253_1__evidence_history_attachment_integrity_and_retention.sql` | `src/main/resources/db/manual/V253_1__evidence_history_attachment_integrity_and_retention.sql:1` |
| Core historical | `V254_1__support_role_and_authority_bridge.sql` | `src/main/resources/db/manual/V254_1__support_role_and_authority_bridge.sql:1` |
| Core historical | `V255_1__cross_channel_identity_resolution_and_conversation_continuity.sql` | `src/main/resources/db/manual/V255_1__cross_channel_identity_resolution_and_conversation_continuity.sql:1` |
| Core historical | `V256_1__communication_delivery_tracking_and_failure_recovery.sql` | `src/main/resources/db/manual/V256_1__communication_delivery_tracking_and_failure_recovery.sql:1` |
| Core historical | `V257_1__service_level_agreement_policies_and_configurable_rules.sql` | `src/main/resources/db/manual/V257_1__service_level_agreement_policies_and_configurable_rules.sql:1` |
| Core historical | `V258_1__business_hours_holiday_calendars_and_sla_clocks.sql` | `src/main/resources/db/manual/V258_1__business_hours_holiday_calendars_and_sla_clocks.sql:1` |
| Core historical | `V258_2__sla_clock_uniqueness.sql` | `src/main/resources/db/manual/V258_2__sla_clock_uniqueness.sql:1` |
| Core historical | `V258_3__allow_initial_sla_clock_transition.sql` | `src/main/resources/db/manual/V258_3__allow_initial_sla_clock_transition.sql:1` |
| Core historical | `V259_1__sla_deadlines_and_breach_detection.sql` | `src/main/resources/db/manual/V259_1__sla_deadlines_and_breach_detection.sql:1` |
| Core historical | `V259_2__sla_deadline_uniqueness.sql` | `src/main/resources/db/manual/V259_2__sla_deadline_uniqueness.sql:1` |
| Core historical | `V26_1__verification_background_jobs_and_retry.sql` | `src/main/resources/db/manual/V26_1__verification_background_jobs_and_retry.sql:1` |
| Core historical | `V260_1__escalation_routing_and_ownership_transfer.sql` | `src/main/resources/db/manual/V260_1__escalation_routing_and_ownership_transfer.sql:1` |
| Core historical | `V261_1__sla_compliance_investigation_and_corrective_actions.sql` | `src/main/resources/db/manual/V261_1__sla_compliance_investigation_and_corrective_actions.sql:1` |
| Core historical | `V262_1__support_admin_configuration_governance.sql` | `src/main/resources/db/manual/V262_1__support_admin_configuration_governance.sql:1` |
| Core historical | `V263_1__support_departments_teams_and_specialist_queues.sql` | `src/main/resources/db/manual/V263_1__support_departments_teams_and_specialist_queues.sql:1` |
| Core historical | `V264_1__support_manager_workspace_and_operational_control.sql` | `src/main/resources/db/manual/V264_1__support_manager_workspace_and_operational_control.sql:1` |
| Core historical | `V265_1__support_workload_balancing_and_skill_based_routing.sql` | `src/main/resources/db/manual/V265_1__support_workload_balancing_and_skill_based_routing.sql:1` |
| Core historical | `V266_1__support_workflow_configuration_versioning_and_administrative_audit.sql` | `src/main/resources/db/manual/V266_1__support_workflow_configuration_versioning_and_administrative_audit.sql:1` |
| Core historical | `V267_1__support_knowledge_base_service_and_article_lifecycle.sql` | `src/main/resources/db/manual/V267_1__support_knowledge_base_service_and_article_lifecycle.sql:1` |
| Core historical | `V268_1__support_knowledge_categories_versioning_and_approval.sql` | `src/main/resources/db/manual/V268_1__support_knowledge_categories_versioning_and_approval.sql:1` |
| Core historical | `V269_1__support_help_center_and_contextual_discovery.sql` | `src/main/resources/db/manual/V269_1__support_help_center_and_contextual_discovery.sql:1` |
| Core historical | `V27_1__verification_reporting_and_analytics.sql` | `src/main/resources/db/manual/V27_1__verification_reporting_and_analytics.sql:1` |
| Core historical | `V270_1__support_guided_troubleshooting_and_self_service_resolution.sql` | `src/main/resources/db/manual/V270_1__support_guided_troubleshooting_and_self_service_resolution.sql:1` |
| Core historical | `V271_1__support_knowledge_quality_auditing_and_analytics.sql` | `src/main/resources/db/manual/V271_1__support_knowledge_quality_auditing_and_analytics.sql:1` |
| Core historical | `V272_1__support_technical_workspace_and_diagnostic_case_management.sql` | `src/main/resources/db/manual/V272_1__support_technical_workspace_and_diagnostic_case_management.sql:1` |
| Core historical | `V273_1__support_application_errors_and_api_failure_troubleshooting.sql` | `src/main/resources/db/manual/V273_1__support_application_errors_and_api_failure_troubleshooting.sql:1` |
| Core historical | `V274_1__support_diagnostic_evidence_bug_reproduction_and_engineering_handoffs.sql` | `src/main/resources/db/manual/V274_1__support_diagnostic_evidence_bug_reproduction_and_engineering_handoffs.sql:1` |
| Core historical | `V275_1__support_problem_management_rca_and_recurring_issue_detection.sql` | `src/main/resources/db/manual/V275_1__support_problem_management_rca_and_recurring_issue_detection.sql:1` |
| Core historical | `V276_1__support_technical_resolution_verification_regression_evidence_and_corrective_actions.sql` | `src/main/resources/db/manual/V276_1__support_technical_resolution_verification_regression_evidence_and_corrective_actions.sql:1` |
| Core historical | `V277_1__support_billing_support_service_and_subscription_case_management.sql` | `src/main/resources/db/manual/V277_1__support_billing_support_service_and_subscription_case_management.sql:1` |
| Core historical | `V278_1__support_payment_failures_invoices_receipts_and_transaction_investigation.sql` | `src/main/resources/db/manual/V278_1__support_payment_failures_invoices_receipts_and_transaction_investigation.sql:1` |
| Core historical | `V279_1__support_refund_requests_disputes_and_authorized_financial_approvals.sql` | `src/main/resources/db/manual/V279_1__support_refund_requests_disputes_and_authorized_financial_approvals.sql:1` |
| Core historical | `V28_1__verification_security_and_retention.sql` | `src/main/resources/db/manual/V28_1__verification_security_and_retention.sql:1` |
| Core historical | `V280_1__support_subscription_entitlements_plan_changes_and_billing_reconciliation.sql` | `src/main/resources/db/manual/V280_1__support_subscription_entitlements_plan_changes_and_billing_reconciliation.sql:1` |
| Core historical | `V281_1__support_billing_audit_trails_financial_case_reporting_and_resolution_verification.sql` | `src/main/resources/db/manual/V281_1__support_billing_audit_trails_financial_case_reporting_and_resolution_verification.sql:1` |
| Core historical | `V282_1__trust_and_safety_service_and_restricted_investigation_management.sql` | `src/main/resources/db/manual/V282_1__trust_and_safety_service_and_restricted_investigation_management.sql:1` |
| Core historical | `V283_1__fraudulent_jobs_suspicious_companies_and_recruitment_scam_investigations.sql` | `src/main/resources/db/manual/V283_1__fraudulent_jobs_suspicious_companies_and_recruitment_scam_investigations.sql:1` |
| Core historical | `V284_1__harassment_abuse_impersonation_and_misconduct_reporting.sql` | `src/main/resources/db/manual/V284_1__harassment_abuse_impersonation_and_misconduct_reporting.sql:1` |
| Core historical | `V285_1__investigation_evidence_confidentiality_controls_and_authorized_enforcement.sql` | `src/main/resources/db/manual/V285_1__investigation_evidence_confidentiality_controls_and_authorized_enforcement.sql:1` |
| Core historical | `V286_1__trust_safety_appeals_repeat_offender_analysis_and_audit_reporting.sql` | `src/main/resources/db/manual/V286_1__trust_safety_appeals_repeat_offender_analysis_and_audit_reporting.sql:1` |
| Core historical | `V287_1__major_incident_management_service_and_critical_case_coordination.sql` | `src/main/resources/db/manual/V287_1__major_incident_management_service_and_critical_case_coordination.sql:1` |
| Core historical | `V288_1__customer_impact_assessment_and_cross_department_incident_response.sql` | `src/main/resources/db/manual/V288_1__customer_impact_assessment_and_cross_department_incident_response.sql:1` |
| Core historical | `V289_1__escalation_manager_workspace_executive_complaints_and_critical_case_ownership.sql` | `src/main/resources/db/manual/V289_1__escalation_manager_workspace_executive_complaints_and_critical_case_ownership.sql:1` |
| Core historical | `V29_1__calendar_foundation_and_architecture.sql` | `src/main/resources/db/manual/V29_1__calendar_foundation_and_architecture.sql:1` |
| Core historical | `V290_1__incident_communications_service_status_and_recovery_updates.sql` | `src/main/resources/db/manual/V290_1__incident_communications_service_status_and_recovery_updates.sql:1` |
| Core historical | `V291_1__post_incident_reviews_root_cause_reports_and_preventive_action_management.sql` | `src/main/resources/db/manual/V291_1__post_incident_reviews_root_cause_reports_and_preventive_action_management.sql:1` |
| Core historical | `V292_1__ai_support_service_model_integration_and_privacy_controls.sql` | `src/main/resources/db/manual/V292_1__ai_support_service_model_integration_and_privacy_controls.sql:1` |
| Core historical | `V293_1__intelligent_ticket_classification_duplicate_detection_and_routing_recommendations.sql` | `src/main/resources/db/manual/V293_1__intelligent_ticket_classification_duplicate_detection_and_routing_recommendations.sql:1` |
| Core historical | `V293_2__natural_language_knowledge_search_and_context_aware_help_recommendations.sql` | `src/main/resources/db/manual/V293_2__natural_language_knowledge_search_and_context_aware_help_recommendations.sql:1` |
| Core historical | `V293_3__agent_reply_assistance_conversation_summarization_and_troubleshooting_recommendations.sql` | `src/main/resources/db/manual/V293_3__agent_reply_assistance_conversation_summarization_and_troubleshooting_recommendations.sql:1` |
| Core historical | `V293_4__ai_evaluation_confidence_thresholds_human_review_and_safe_fallback_mechanisms.sql` | `src/main/resources/db/manual/V293_4__ai_evaluation_confidence_thresholds_human_review_and_safe_fallback_mechanisms.sql:1` |
| Core historical | `V294_1__customer_success_service_and_company_relationship_management.sql` | `src/main/resources/db/manual/V294_1__customer_success_service_and_company_relationship_management.sql:1` |
| Core historical | `V295_1__company_onboarding_adoption_monitoring_and_proactive_support.sql` | `src/main/resources/db/manual/V295_1__company_onboarding_adoption_monitoring_and_proactive_support.sql:1` |
| Core historical | `V295_10__support_analytics_service_and_operational_reporting.sql` | `src/main/resources/db/manual/V295_10__support_analytics_service_and_operational_reporting.sql:1` |
| Core historical | `V295_11__agent_team_queue_department_performance_analytics.sql` | `src/main/resources/db/manual/V295_11__agent_team_queue_department_performance_analytics.sql:1` |
| Core historical | `V295_12__sla_resolution_escalation_customer_experience_intelligence.sql` | `src/main/resources/db/manual/V295_12__sla_resolution_escalation_customer_experience_intelligence.sql:1` |
| Core historical | `V295_13__support_demand_forecasting_capacity_planning_recurring_problems.sql` | `src/main/resources/db/manual/V295_13__support_demand_forecasting_capacity_planning_recurring_problems.sql:1` |
| Core historical | `V295_14__executive_dashboards_company_reports_auditable_exports.sql` | `src/main/resources/db/manual/V295_14__executive_dashboards_company_reports_auditable_exports.sql:1` |
| Core historical | `V295_15__support_security_audit_authorization_hardening.sql` | `src/main/resources/db/manual/V295_15__support_security_audit_authorization_hardening.sql:1` |
| Core historical | `V295_16__privacy_requests_data_retention_redaction_deletion.sql` | `src/main/resources/db/manual/V295_16__privacy_requests_data_retention_redaction_deletion.sql:1` |
| Core historical | `V295_17__support_audit_sensitive_access_evidence_integrity.sql` | `src/main/resources/db/manual/V295_17__support_audit_sensitive_access_evidence_integrity.sql:1` |
| Core historical | `V295_18__secrets_encryption_api_protection_service_identity.sql` | `src/main/resources/db/manual/V295_18__secrets_encryption_api_protection_service_identity.sql:1` |
| Core historical | `V295_19__security_incident_response_access_reviews_compliance_evidence.sql` | `src/main/resources/db/manual/V295_19__security_incident_response_access_reviews_compliance_evidence.sql:1` |
| Core historical | `V295_2__support_quality_service_agent_scorecards_and_resolution_accuracy_reviews.sql` | `src/main/resources/db/manual/V295_2__support_quality_service_agent_scorecards_and_resolution_accuracy_reviews.sql:1` |
| Core historical | `V295_20__distributed_tracing_correlation_ids_centralized_structured_logging.sql` | `src/main/resources/db/manual/V295_20__distributed_tracing_correlation_ids_centralized_structured_logging.sql:1` |
| Core historical | `V295_21__service_health_monitoring_metrics_alerting.sql` | `src/main/resources/db/manual/V295_21__service_health_monitoring_metrics_alerting.sql:1` |
| Core historical | `V295_22__resilience_patterns_timeouts_circuit_breakers.sql` | `src/main/resources/db/manual/V295_22__resilience_patterns_timeouts_circuit_breakers.sql:1` |
| Core historical | `V295_23__performance_optimization_concurrency_scalability.sql` | `src/main/resources/db/manual/V295_23__performance_optimization_concurrency_scalability.sql:1` |
| Core historical | `V295_24__backup_disaster_recovery_verification.sql` | `src/main/resources/db/manual/V295_24__backup_disaster_recovery_verification.sql:1` |
| Core historical | `V295_25__automated_cicd_independent_deployment.sql` | `src/main/resources/db/manual/V295_25__automated_cicd_independent_deployment.sql:1` |
| Core historical | `V295_26__container_orchestration_service_networking.sql` | `src/main/resources/db/manual/V295_26__container_orchestration_service_networking.sql:1` |
| Core historical | `V295_27__api_event_contract_testing_compatibility.sql` | `src/main/resources/db/manual/V295_27__api_event_contract_testing_compatibility.sql:1` |
| Core historical | `V295_28__data_migration_reconciliation_legacy_integration.sql` | `src/main/resources/db/manual/V295_28__data_migration_reconciliation_legacy_integration.sql:1` |
| Core historical | `V295_29__deployment_safety_rollback_release_governance.sql` | `src/main/resources/db/manual/V295_29__deployment_safety_rollback_release_governance.sql:1` |
| Core historical | `V295_3__customer_satisfaction_customer_effort_and_repeat_contact_analytics.sql` | `src/main/resources/db/manual/V295_3__customer_satisfaction_customer_effort_and_repeat_contact_analytics.sql:1` |
| Core historical | `V295_30__role_by_role_support_workflow_verification.sql` | `src/main/resources/db/manual/V295_30__role_by_role_support_workflow_verification.sql:1` |
| Core historical | `V295_31__e2e_api_ui_database_interservice_integration.sql` | `src/main/resources/db/manual/V295_31__e2e_api_ui_database_interservice_integration.sql:1` |
| Core historical | `V295_32__security_performance_reliability_recovery_acceptance.sql` | `src/main/resources/db/manual/V295_32__security_performance_reliability_recovery_acceptance.sql:1` |
| Core historical | `V295_33__enterprise_load_testing_failure_injection_dr.sql` | `src/main/resources/db/manual/V295_33__enterprise_load_testing_failure_injection_dr.sql:1` |
| Core historical | `V295_34__final_enterprise_production_acceptance_roadmap_closure.sql` | `src/main/resources/db/manual/V295_34__final_enterprise_production_acceptance_roadmap_closure.sql:1` |
| Core historical | `V295_35__enterprise_tenant_isolation_cross_company_security.sql` | `src/main/resources/db/manual/V295_35__enterprise_tenant_isolation_cross_company_security.sql:1` |
| Core historical | `V295_36__advanced_identity_security_privileged_access.sql` | `src/main/resources/db/manual/V295_36__advanced_identity_security_privileged_access.sql:1` |
| Core historical | `V295_37__secrets_management_credential_rotation_security.sql` | `src/main/resources/db/manual/V295_37__secrets_management_credential_rotation_security.sql:1` |
| Core historical | `V295_38__software_supply_chain_dependency_vulnerability_security.sql` | `src/main/resources/db/manual/V295_38__software_supply_chain_dependency_vulnerability_security.sql:1` |
| Core historical | `V295_39__enterprise_data_privacy_retention_anonymization.sql` | `src/main/resources/db/manual/V295_39__enterprise_data_privacy_retention_anonymization.sql:1` |
| Core historical | `V295_4__quality_improvement_plans_agent_coaching_process_optimization.sql` | `src/main/resources/db/manual/V295_4__quality_improvement_plans_agent_coaching_process_optimization.sql:1` |
| Core historical | `V295_40__regulatory_compliance_verification_evidence.sql` | `src/main/resources/db/manual/V295_40__regulatory_compliance_verification_evidence.sql:1` |
| Core historical | `V295_41__security_incident_response_threat_investigation_breach_mgmt.sql` | `src/main/resources/db/manual/V295_41__security_incident_response_threat_investigation_breach_mgmt.sql:1` |
| Core historical | `V295_42__financial_transaction_integrity_idempotency_reconciliation.sql` | `src/main/resources/db/manual/V295_42__financial_transaction_integrity_idempotency_reconciliation.sql:1` |
| Core historical | `V295_43__reliable_event_processing_background_job_recovery_duplicate_prevention.sql` | `src/main/resources/db/manual/V295_43__reliable_event_processing_background_job_recovery_duplicate_prevention.sql:1` |
| Core historical | `V295_44__business_continuity_recovery_objectives_disaster_recovery_validation.sql` | `src/main/resources/db/manual/V295_44__business_continuity_recovery_objectives_disaster_recovery_validation.sql:1` |
| Core historical | `V295_45__enterprise_accessibility_compliance_verification.sql` | `src/main/resources/db/manual/V295_45__enterprise_accessibility_compliance_verification.sql:1` |
| Core historical | `V295_46__service_level_objectives_error_budgets_intelligent_alerting.sql` | `src/main/resources/db/manual/V295_46__service_level_objectives_error_budgets_intelligent_alerting.sql:1` |
| Core historical | `V295_47__enterprise_sso_identity_federation_user_provisioning.sql` | `src/main/resources/db/manual/V295_47__enterprise_sso_identity_federation_user_provisioning.sql:1` |
| Core historical | `V295_48__enterprise_audit_integrity_evidence_retention_compliance_reporting.sql` | `src/main/resources/db/manual/V295_48__enterprise_audit_integrity_evidence_retention_compliance_reporting.sql:1` |
| Core historical | `V295_49__production_operations_governance_incident_runbooks_readiness.sql` | `src/main/resources/db/manual/V295_49__production_operations_governance_incident_runbooks_readiness.sql:1` |
| Core historical | `V295_5__support_workflow_automation_service_and_configurable_rule_execution.sql` | `src/main/resources/db/manual/V295_5__support_workflow_automation_service_and_configurable_rule_execution.sql:1` |
| Core historical | `V295_50__ai_assisted_support_resolution_case_copilot.sql` | `src/main/resources/db/manual/V295_50__ai_assisted_support_resolution_case_copilot.sql:1` |
| Core historical | `V295_51__customer_self_service_portal_knowledge_troubleshooting.sql` | `src/main/resources/db/manual/V295_51__customer_self_service_portal_knowledge_troubleshooting.sql:1` |
| Core historical | `V295_52__omnichannel_support_communication_conversation_continuity.sql` | `src/main/resources/db/manual/V295_52__omnichannel_support_communication_conversation_continuity.sql:1` |
| Core historical | `V295_53__support_automation_rules_event_workflows_intelligent_escalation.sql` | `src/main/resources/db/manual/V295_53__support_automation_rules_event_workflows_intelligent_escalation.sql:1` |
| Core historical | `V295_54__support_analytics_bi_executive_performance_dashboards.sql` | `src/main/resources/db/manual/V295_54__support_analytics_bi_executive_performance_dashboards.sql:1` |
| Core historical | `V295_6__notification_service_templates_preferences_and_delivery_governance.sql` | `src/main/resources/db/manual/V295_6__notification_service_templates_preferences_and_delivery_governance.sql:1` |
| Core historical | `V295_7__background_job_processing_retry_policies_idempotency_and_failure_recovery.sql` | `src/main/resources/db/manual/V295_7__background_job_processing_retry_policies_idempotency_and_failure_recovery.sql:1` |
| Core historical | `V295_8__external_integration_service_webhooks_and_contract_governance.sql` | `src/main/resources/db/manual/V295_8__external_integration_service_webhooks_and_contract_governance.sql:1` |
| Core historical | `V295_9__automation_monitoring_execution_history_and_failure_investigation.sql` | `src/main/resources/db/manual/V295_9__automation_monitoring_execution_history_and_failure_investigation.sql:1` |
| Core historical | `V296_1__durable_support_ticket_storage.sql` | `src/main/resources/db/manual/V296_1__durable_support_ticket_storage.sql:1` |
| Core historical | `V296_10__enforce_support_ticket_audit_append_only.sql` | `src/main/resources/db/manual/V296_10__enforce_support_ticket_audit_append_only.sql:1` |
| Core historical | `V296_2__remove_support_attachment_demo_records.sql` | `src/main/resources/db/manual/V296_2__remove_support_attachment_demo_records.sql:1` |
| Core historical | `V296_3__ticket_lifecycle_configuration_audit_and_versioning.sql` | `src/main/resources/db/manual/V296_3__ticket_lifecycle_configuration_audit_and_versioning.sql:1` |
| Core historical | `V296_4__bound_support_ticket_audit_queries.sql` | `src/main/resources/db/manual/V296_4__bound_support_ticket_audit_queries.sql:1` |
| Core historical | `V296_5__deterministic_support_ticket_queue_paging.sql` | `src/main/resources/db/manual/V296_5__deterministic_support_ticket_queue_paging.sql:1` |
| Core historical | `V296_6__durable_support_chat_sessions_and_messages.sql` | `src/main/resources/db/manual/V296_6__durable_support_chat_sessions_and_messages.sql:1` |
| Core historical | `V296_7__persist_support_agent_availability.sql` | `src/main/resources/db/manual/V296_7__persist_support_agent_availability.sql:1` |
| Core historical | `V296_8__persist_support_conversations.sql` | `src/main/resources/db/manual/V296_8__persist_support_conversations.sql:1` |
| Core historical | `V296_9__persist_support_inbound_email_idempotency.sql` | `src/main/resources/db/manual/V296_9__persist_support_inbound_email_idempotency.sql:1` |
| Core historical | `V297_1__iam_temporal_assignment_lifecycle.sql` | `src/main/resources/db/manual/V297_1__iam_temporal_assignment_lifecycle.sql:1` |
| Core historical | `V298_1__pam_jit_lifecycle_integrity.sql` | `src/main/resources/db/manual/V298_1__pam_jit_lifecycle_integrity.sql:1` |
| Core historical | `V30_1__calendar_event_recurrence_and_lifecycle.sql` | `src/main/resources/db/manual/V30_1__calendar_event_recurrence_and_lifecycle.sql:1` |
| Core historical | `V31_1__calendar_availability_and_working_hours.sql` | `src/main/resources/db/manual/V31_1__calendar_availability_and_working_hours.sql:1` |
| Core historical | `V32_1__calendar_rescheduling_cancellation_and_attendance.sql` | `src/main/resources/db/manual/V32_1__calendar_rescheduling_cancellation_and_attendance.sql:1` |
| Core historical | `V33_1__calendar_timezones_and_external_sync.sql` | `src/main/resources/db/manual/V33_1__calendar_timezones_and_external_sync.sql:1` |
| Core historical | `V34_1__calendar_notifications_and_reminders.sql` | `src/main/resources/db/manual/V34_1__calendar_notifications_and_reminders.sql:1` |
| Core historical | `V35_1__calendar_video_meetings_and_locations.sql` | `src/main/resources/db/manual/V35_1__calendar_video_meetings_and_locations.sql:1` |
| Core historical | `V36_1__calendar_administration_audit_and_analytics.sql` | `src/main/resources/db/manual/V36_1__calendar_administration_audit_and_analytics.sql:1` |
| Core historical | `V37_1__calendar_security_and_concurrency_hardening.sql` | `src/main/resources/db/manual/V37_1__calendar_security_and_concurrency_hardening.sql:1` |
| Core historical | `V38_1__calendar_views_and_personalization.sql` | `src/main/resources/db/manual/V38_1__calendar_views_and_personalization.sql:1` |
| Core historical | `V39_1__calendar_advanced_recurrence_and_scheduling_rules.sql` | `src/main/resources/db/manual/V39_1__calendar_advanced_recurrence_and_scheduling_rules.sql:1` |
| Core historical | `V40_1__calendar_sync_and_conflict_reconciliation.sql` | `src/main/resources/db/manual/V40_1__calendar_sync_and_conflict_reconciliation.sql:1` |
| Core historical | `V41_1__calendar_automation_and_workflow_engine.sql` | `src/main/resources/db/manual/V41_1__calendar_automation_and_workflow_engine.sql:1` |
| Core historical | `V42_1__calendar_analytics_and_business_intelligence.sql` | `src/main/resources/db/manual/V42_1__calendar_analytics_and_business_intelligence.sql:1` |
| Core historical | `V43_1__calendar_security_privacy_and_compliance.sql` | `src/main/resources/db/manual/V43_1__calendar_security_privacy_and_compliance.sql:1` |
| Core historical | `V44_1__calendar_scalability_and_disaster_recovery.sql` | `src/main/resources/db/manual/V44_1__calendar_scalability_and_disaster_recovery.sql:1` |
| Core historical | `V45_1__recommendation_persistence_and_feedback.sql` | `src/main/resources/db/manual/V45_1__recommendation_persistence_and_feedback.sql:1` |
| Core historical | `V46_1__recommendation_configuration_and_flags.sql` | `src/main/resources/db/manual/V46_1__recommendation_configuration_and_flags.sql:1` |
| Core historical | `V47_1__recommendation_preferences_and_history.sql` | `src/main/resources/db/manual/V47_1__recommendation_preferences_and_history.sql:1` |
| Core historical | `V48_1__recommendation_activities_and_impression_tracking.sql` | `src/main/resources/db/manual/V48_1__recommendation_activities_and_impression_tracking.sql:1` |
| Core historical | `V49_1__recommendation_interest_profiling_and_behavioral_intent.sql` | `src/main/resources/db/manual/V49_1__recommendation_interest_profiling_and_behavioral_intent.sql:1` |
| Core historical | `V50_1__recommendation_career_intelligence_and_skills.sql` | `src/main/resources/db/manual/V50_1__recommendation_career_intelligence_and_skills.sql:1` |
| Core historical | `V51_1__recommendation_feedback_dismissals_and_controls.sql` | `src/main/resources/db/manual/V51_1__recommendation_feedback_dismissals_and_controls.sql:1` |
| Core historical | `V52_1__user_learning_objectives.sql` | `src/main/resources/db/manual/V52_1__user_learning_objectives.sql:1` |
| Core historical | `V53_1__candidate_job_matches.sql` | `src/main/resources/db/manual/V53_1__candidate_job_matches.sql:1` |
| Core historical | `V54_1__recruiter_tasks.sql` | `src/main/resources/db/manual/V54_1__recruiter_tasks.sql:1` |
| Core historical | `V55_1__interview_preparation.sql` | `src/main/resources/db/manual/V55_1__interview_preparation.sql:1` |
| Core historical | `V56_1__recommendation_quality_and_analytics_snapshots.sql` | `src/main/resources/db/manual/V56_1__recommendation_quality_and_analytics_snapshots.sql:1` |
| Core historical | `V57_1__recommendation_experiments_and_ab_testing.sql` | `src/main/resources/db/manual/V57_1__recommendation_experiments_and_ab_testing.sql:1` |
| Core historical | `V58_1__recommendation_background_tasks_and_scheduling.sql` | `src/main/resources/db/manual/V58_1__recommendation_background_tasks_and_scheduling.sql:1` |
| Core historical | `V59_1__recommendation_search_filter_and_index_optimization.sql` | `src/main/resources/db/manual/V59_1__recommendation_search_filter_and_index_optimization.sql:1` |
| Core historical | `V60_1__recommendation_performance_scalability_and_resilience.sql` | `src/main/resources/db/manual/V60_1__recommendation_performance_scalability_and_resilience.sql:1` |
| Core historical | `V61_1__billing_plan_publishing_controls.sql` | `src/main/resources/db/manual/V61_1__billing_plan_publishing_controls.sql:1` |
| Core historical | `V61_2__billing_revenue_analytics_snapshots.sql` | `src/main/resources/db/manual/V61_2__billing_revenue_analytics_snapshots.sql:1` |
| Core historical | `V61_3__billing_retention_and_cohort_snapshots.sql` | `src/main/resources/db/manual/V61_3__billing_retention_and_cohort_snapshots.sql:1` |
| Core historical | `V61_4__financial_reconciliation_and_exception_queue.sql` | `src/main/resources/db/manual/V61_4__financial_reconciliation_and_exception_queue.sql:1` |
| Core historical | `V62_1__canonical_profile_and_company_data_architecture.sql` | `src/main/resources/db/manual/V62_1__canonical_profile_and_company_data_architecture.sql:1` |
| Core historical | `V62_2__profiles_platform_candidate_sections_and_integrity_constraints.sql` | `src/main/resources/db/manual/V62_2__profiles_platform_candidate_sections_and_integrity_constraints.sql:1` |
| Core historical | `V62_3__canonical_company_profile_postal_code.sql` | `src/main/resources/db/manual/V62_3__canonical_company_profile_postal_code.sql:1` |
| Core historical | `V62_4__company_branding_and_media_gallery.sql` | `src/main/resources/db/manual/V62_4__company_branding_and_media_gallery.sql:1` |
| Core historical | `V62_5__user_preference_active_company_id.sql` | `src/main/resources/db/manual/V62_5__user_preference_active_company_id.sql:1` |
| Core historical | `V62_6__personal_profile_privacy_and_visibility.sql` | `src/main/resources/db/manual/V62_6__personal_profile_privacy_and_visibility.sql:1` |
| Core historical | `V62_7__consent_data_export_deletion_and_retention.sql` | `src/main/resources/db/manual/V62_7__consent_data_export_deletion_and_retention.sql:1` |
| Core historical | `V63_1__transactional_outbox_and_inbox_hardening.sql` | `src/main/resources/db/manual/V63_1__transactional_outbox_and_inbox_hardening.sql:1` |
| Core historical | `V64_1__saga_orchestration_foundation.sql` | `src/main/resources/db/manual/V64_1__saga_orchestration_foundation.sql:1` |
| Core historical | `V65_1__company_tenant_lifecycle_foundation.sql` | `src/main/resources/db/manual/V65_1__company_tenant_lifecycle_foundation.sql:1` |
| Core historical | `V66_1__job_management_dynamic_form_engine.sql` | `src/main/resources/db/manual/V66_1__job_management_dynamic_form_engine.sql:1` |
| Core historical | `V67_1__candidate_profile_and_resume_management.sql` | `src/main/resources/db/manual/V67_1__candidate_profile_and_resume_management.sql:1` |
| Core historical | `V68_1__job_application_lifecycle_enhancements.sql` | `src/main/resources/db/manual/V68_1__job_application_lifecycle_enhancements.sql:1` |
| Core historical | `V69_1__recruitment_pipeline_workflow.sql` | `src/main/resources/db/manual/V69_1__recruitment_pipeline_workflow.sql:1` |
| Core historical | `V70_1__payments_invoices_reconciliation_hardening.sql` | `src/main/resources/db/manual/V70_1__payments_invoices_reconciliation_hardening.sql:1` |
| Core historical | `V71_1__platform_administration_and_governance.sql` | `src/main/resources/db/manual/V71_1__platform_administration_and_governance.sql:1` |
| Core historical | `V72_1__audit_compliance_and_security_events.sql` | `src/main/resources/db/manual/V72_1__audit_compliance_and_security_events.sql:1` |
| Core historical | `V72_2__external_integrations_and_inbound_webhooks.sql` | `src/main/resources/db/manual/V72_2__external_integrations_and_inbound_webhooks.sql:1` |
| Core historical | `V72_3__analytics_reporting_and_usage_metering.sql` | `src/main/resources/db/manual/V72_3__analytics_reporting_and_usage_metering.sql:1` |
| Core historical | `V73_1__module_38_performance_indexing_and_tuning.sql` | `src/main/resources/db/manual/V73_1__module_38_performance_indexing_and_tuning.sql:1` |
| Core historical | `V74_1__cumulative_job_application_submission_ledger.sql` | `src/main/resources/db/manual/V74_1__cumulative_job_application_submission_ledger.sql:1` |
| Core historical | `V75_1__migration_ledger_records.sql` | `src/main/resources/db/manual/V75_1__migration_ledger_records.sql:1` |
| Core historical | `V76_1__jobs_domain_schema_and_data_integrity.sql` | `src/main/resources/db/manual/V76_1__jobs_domain_schema_and_data_integrity.sql:1` |
| Core historical | `V77_1__jobs_lifecycle_scheduling_expiration.sql` | `src/main/resources/db/manual/V77_1__jobs_lifecycle_scheduling_expiration.sql:1` |
| Core historical | `V78_1__individual_job_poster_verification_and_eligibility.sql` | `src/main/resources/db/manual/V78_1__individual_job_poster_verification_and_eligibility.sql:1` |
| Core historical | `V79_1__company_owner_job_assignments_and_workspace.sql` | `src/main/resources/db/manual/V79_1__company_owner_job_assignments_and_workspace.sql:1` |
| Core historical | `V80_1__subscription_entitlements_and_posting_quotas.sql` | `src/main/resources/db/manual/V80_1__subscription_entitlements_and_posting_quotas.sql:1` |
| Core historical | `V81_1__job_promotions_and_featured_listings.sql` | `src/main/resources/db/manual/V81_1__job_promotions_and_featured_listings.sql:1` |
| Core historical | `V82_1__structured_job_content_compensation_and_screening.sql` | `src/main/resources/db/manual/V82_1__structured_job_content_compensation_and_screening.sql:1` |
| Core historical | `V83_1__job_categories_skills_taxonomy_and_location_classification.sql` | `src/main/resources/db/manual/V83_1__job_categories_skills_taxonomy_and_location_classification.sql:1` |
| Core historical | `V84_1__job_authenticity_risk_assessment_and_fraud_reporting.sql` | `src/main/resources/db/manual/V84_1__job_authenticity_risk_assessment_and_fraud_reporting.sql:1` |
| Core historical | `V85_1__bulk_job_import_export_and_batch_tracking.sql` | `src/main/resources/db/manual/V85_1__bulk_job_import_export_and_batch_tracking.sql:1` |
| Core historical | `V86_1__job_sharing_seo_and_syndication.sql` | `src/main/resources/db/manual/V86_1__job_sharing_seo_and_syndication.sql:1` |
| Core historical | `V87_1__jobs_audit_history_and_observability.sql` | `src/main/resources/db/manual/V87_1__jobs_audit_history_and_observability.sql:1` |
| Core historical | `V88_1__advanced_recruitment_workflows_screening_and_hiring_collaboration.sql` | `src/main/resources/db/manual/V88_1__advanced_recruitment_workflows_screening_and_hiring_collaboration.sql:1` |
| Core historical | `V89_1__job_benefits_and_custom_fields.sql` | `src/main/resources/db/manual/V89_1__job_benefits_and_custom_fields.sql:1` |
| Core historical | `V90_1__job_database_integrity_and_tenant_security.sql` | `src/main/resources/db/manual/V90_1__job_database_integrity_and_tenant_security.sql:1` |
| Core historical | `V91_1__recruitment_domain_foundation_and_integrity.sql` | `src/main/resources/db/manual/V91_1__recruitment_domain_foundation_and_integrity.sql:1` |
| Core historical | `V92_1__recruitment_application_submission_and_cooldown.sql` | `src/main/resources/db/manual/V92_1__recruitment_application_submission_and_cooldown.sql:1` |
| Core historical | `V93_1__recruitment_document_and_evidence_management.sql` | `src/main/resources/db/manual/V93_1__recruitment_document_and_evidence_management.sql:1` |
| Core historical | `V94_1__interview_planning_and_interviewer_assignment.sql` | `src/main/resources/db/manual/V94_1__interview_planning_and_interviewer_assignment.sql:1` |
| Core historical | `V95_1__interview_scheduling_availability_and_conflict_detection.sql` | `src/main/resources/db/manual/V95_1__interview_scheduling_availability_and_conflict_detection.sql:1` |
| Core historical | `V96_1__calendar_integration_and_webhook_reliability.sql` | `src/main/resources/db/manual/V96_1__calendar_integration_and_webhook_reliability.sql:1` |
| Core historical | `V97_1__interview_evaluation_scorecards_and_feedback.sql` | `src/main/resources/db/manual/V97_1__interview_evaluation_scorecards_and_feedback.sql:1` |
| Core historical | `V98_1__hiring_decisions_and_approval_workflow.sql` | `src/main/resources/db/manual/V98_1__hiring_decisions_and_approval_workflow.sql:1` |
| Core historical | `V99_1__job_offers_compensation_and_approvals.sql` | `src/main/resources/db/manual/V99_1__job_offers_compensation_and_approvals.sql:1` |
| Service SQL | `schema.sql` | `services/hyrrapp-billing-service/src/main/resources/db/schema.sql:1` |
| Service SQL | `schema.sql` | `services/hyrrapp-billing-service/target/classes/db/schema.sql:1` |
| Service SQL | `schema.sql` | `services/hyrrapp-governance-service/src/main/resources/db/schema.sql:1` |
| Service SQL | `schema.sql` | `services/hyrrapp-governance-service/target/classes/db/schema.sql:1` |
| Service SQL | `schema.sql` | `services/hyrrapp-identity-service/src/main/resources/db/schema.sql:1` |
| Service SQL | `schema.sql` | `services/hyrrapp-identity-service/target/classes/db/schema.sql:1` |
| Service SQL | `V1__notification_service_baseline_schema.sql` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V1__notification_service_baseline_schema.sql:1` |
| Service SQL | `V10__module32_notification_explainability_feedback_quality.sql` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V10__module32_notification_explainability_feedback_quality.sql:1` |
| Service SQL | `V11__module33_notification_automation_engine_and_rules.sql` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V11__module33_notification_automation_engine_and_rules.sql:1` |
| Service SQL | `V12__module45_tenant_notification_configuration.sql` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V12__module45_tenant_notification_configuration.sql:1` |
| Service SQL | `V13__module46_data_portability_and_migration_checkpoints.sql` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V13__module46_data_portability_and_migration_checkpoints.sql:1` |
| Service SQL | `V2__notification_data_integrity_and_retention_indexes.sql` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V2__notification_data_integrity_and_retention_indexes.sql:1` |
| Service SQL | `V3__module17_notification_policy_engine.sql` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V3__module17_notification_policy_engine.sql:1` |
| Service SQL | `V4__module19_email_template_studio.sql` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V4__module19_email_template_studio.sql:1` |
| Service SQL | `V5__module21_email_delivery_provider_and_dns.sql` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V5__module21_email_delivery_provider_and_dns.sql:1` |
| Service SQL | `V6__module22_suppression_and_delivery_events.sql` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V6__module22_suppression_and_delivery_events.sql:1` |
| Service SQL | `V7__module23_inbox_preferences_quiet_hours_digest.sql` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V7__module23_inbox_preferences_quiet_hours_digest.sql:1` |
| Service SQL | `V8__module24_background_jobs_and_scheduling.sql` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V8__module24_background_jobs_and_scheduling.sql:1` |
| Service SQL | `V9__module25_realtime_sse_and_push_subscriptions.sql` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V9__module25_realtime_sse_and_push_subscriptions.sql:1` |
| Service SQL | `schema.sql` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:1` |
| Service SQL | `V1__notification_service_baseline_schema.sql` | `services/hyrrapp-notification-service/target/classes/db/migration/V1__notification_service_baseline_schema.sql:1` |
| Service SQL | `V10__module32_notification_explainability_feedback_quality.sql` | `services/hyrrapp-notification-service/target/classes/db/migration/V10__module32_notification_explainability_feedback_quality.sql:1` |
| Service SQL | `V11__module33_notification_automation_engine_and_rules.sql` | `services/hyrrapp-notification-service/target/classes/db/migration/V11__module33_notification_automation_engine_and_rules.sql:1` |
| Service SQL | `V12__module45_tenant_notification_configuration.sql` | `services/hyrrapp-notification-service/target/classes/db/migration/V12__module45_tenant_notification_configuration.sql:1` |
| Service SQL | `V13__module46_data_portability_and_migration_checkpoints.sql` | `services/hyrrapp-notification-service/target/classes/db/migration/V13__module46_data_portability_and_migration_checkpoints.sql:1` |
| Service SQL | `V2__notification_data_integrity_and_retention_indexes.sql` | `services/hyrrapp-notification-service/target/classes/db/migration/V2__notification_data_integrity_and_retention_indexes.sql:1` |
| Service SQL | `V3__module17_notification_policy_engine.sql` | `services/hyrrapp-notification-service/target/classes/db/migration/V3__module17_notification_policy_engine.sql:1` |
| Service SQL | `V4__module19_email_template_studio.sql` | `services/hyrrapp-notification-service/target/classes/db/migration/V4__module19_email_template_studio.sql:1` |
| Service SQL | `V5__module21_email_delivery_provider_and_dns.sql` | `services/hyrrapp-notification-service/target/classes/db/migration/V5__module21_email_delivery_provider_and_dns.sql:1` |
| Service SQL | `V6__module22_suppression_and_delivery_events.sql` | `services/hyrrapp-notification-service/target/classes/db/migration/V6__module22_suppression_and_delivery_events.sql:1` |
| Service SQL | `V7__module23_inbox_preferences_quiet_hours_digest.sql` | `services/hyrrapp-notification-service/target/classes/db/migration/V7__module23_inbox_preferences_quiet_hours_digest.sql:1` |
| Service SQL | `V8__module24_background_jobs_and_scheduling.sql` | `services/hyrrapp-notification-service/target/classes/db/migration/V8__module24_background_jobs_and_scheduling.sql:1` |
| Service SQL | `V9__module25_realtime_sse_and_push_subscriptions.sql` | `services/hyrrapp-notification-service/target/classes/db/migration/V9__module25_realtime_sse_and_push_subscriptions.sql:1` |
| Service SQL | `schema.sql` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:1` |
| Service SQL | `schema.sql` | `services/hyrrapp-profile-service/src/main/resources/db/schema.sql:1` |
| Service SQL | `schema.sql` | `services/hyrrapp-profile-service/target/classes/db/schema.sql:1` |
| Service SQL | `schema.sql` | `services/hyrrapp-recommendation-service/src/main/resources/db/schema.sql:1` |
| Service SQL | `schema.sql` | `services/hyrrapp-recommendation-service/target/classes/db/schema.sql:1` |
| Service SQL | `schema.sql` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:1` |
| Service SQL | `schema.sql` | `services/hyrrapp-search-service/target/classes/db/schema.sql:1` |

## Appendix C. Global role enum inventory

These are enum values, not proof that each role has an active, complete user journey. Company-scoped roles must be considered separately from global roles.

| Global role | Evidence |
|---|---|
| `USER` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:4` |
| `ADMIN` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:5` |
| `SUPER_ADMIN` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:6` |
| `MODERATOR` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:7` |
| `COMPANY_OWNER` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:8` |
| `COMPANY_ADMIN` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:9` |
| `RECRUITER` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:10` |
| `HIRING_MANAGER` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:11` |
| `INTERVIEWER` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:12` |
| `SUPPORT_AGENT` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:15` |
| `SUPPORT_SPECIALIST` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:16` |
| `SUPPORT_LEAD` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:17` |
| `SUPPORT_TEAM_LEAD` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:18` |
| `SUPPORT_MANAGER` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:19` |
| `SUPPORT_ADMIN` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:20` |
| `SUPPORT_AUDITOR` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:21` |
| `SUPPORT_QUALITY_AUDITOR` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:22` |
| `TECHNICAL_SUPPORT_SPECIALIST` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:23` |
| `BILLING_SUPPORT_SPECIALIST` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:24` |
| `TRUST_SAFETY_SPECIALIST` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:25` |
| `ESCALATION_MANAGER` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:26` |
| `CUSTOMER_SUCCESS_MANAGER` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:27` |
| `SYSTEM_ADMIN` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:30` |
| `SECURITY_ADMIN` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:31` |
| `COMPLIANCE_ADMIN` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:32` |
| `AUDIT_ADMIN` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:33` |
| `FINANCE_ADMIN` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:34` |
| `BILLING_ADMIN` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:37` |
| `BILLING_OPERATIONS_SPECIALIST` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:38` |
| `REFUND_DISPUTE_SPECIALIST` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:39` |
| `REVENUE_TAX_SPECIALIST` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:40` |
| `CREDITS_ENTITLEMENT_SPECIALIST` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:41` |
| `CANDIDATE` | `src/main/java/com/hyrrapp/modules/auth/entity/Role.java:43` |

## Appendix D. Legacy browser workspace directory inventory

HTML counts indicate source presence only. Some directories may be empty or contain redirects and some routes are supplied by React.

| Workspace directory | HTML files currently present |
|---|---:|
| `frontend/app/admin/` | 70 |
| `frontend/app/billing-support-specialist/` | 2 |
| `frontend/app/common/` | 0 |
| `frontend/app/company-admin/` | 16 |
| `frontend/app/customer-success-manager/` | 2 |
| `frontend/app/escalation-manager/` | 2 |
| `frontend/app/hiring-manager/` | 12 |
| `frontend/app/incident-communications/` | 2 |
| `frontend/app/incident-reviews/` | 1 |
| `frontend/app/individual-poster/` | 4 |
| `frontend/app/integrations/` | 10 |
| `frontend/app/interviewer/` | 15 |
| `frontend/app/major-incident/` | 2 |
| `frontend/app/omnichannel-support/` | 1 |
| `frontend/app/recruiter/` | 35 |
| `frontend/app/self-service-portal/` | 1 |
| `frontend/app/superadmin/` | 57 |
| `frontend/app/support-acceptance/` | 2 |
| `frontend/app/support-accessibility/` | 2 |
| `frontend/app/support-admin/` | 2 |
| `frontend/app/support-agent/` | 2 |
| `frontend/app/support-agent-copilot/` | 1 |
| `frontend/app/support-ai-admin/` | 1 |
| `frontend/app/support-ai-governance/` | 1 |
| `frontend/app/support-ai-triage/` | 1 |
| `frontend/app/support-analytics/` | 2 |
| `frontend/app/support-audit/` | 2 |
| `frontend/app/support-auditor/` | 2 |
| `frontend/app/support-audit-reporting/` | 1 |
| `frontend/app/support-automation-monitoring/` | 2 |
| `frontend/app/support-bi-executive-dashboard/` | 1 |
| `frontend/app/support-compliance/` | 2 |
| `frontend/app/support-continuity/` | 2 |
| `frontend/app/support-contracts/` | 2 |
| `frontend/app/support-copilot/` | 1 |
| `frontend/app/support-delivery/` | 2 |
| `frontend/app/support-executive/` | 2 |
| `frontend/app/support-experience-analytics/` | 2 |
| `frontend/app/support-external-integrations/` | 3 |
| `frontend/app/support-financial/` | 2 |
| `frontend/app/support-forecasting/` | 2 |
| `frontend/app/support-health-monitoring/` | 2 |
| `frontend/app/support-identity-security/` | 2 |
| `frontend/app/support-improvement-coaching/` | 2 |
| `frontend/app/support-incidents/` | 2 |
| `frontend/app/support-integration/` | 2 |
| `frontend/app/support-intelligence/` | 2 |
| `frontend/app/support-job-operations/` | 2 |
| `frontend/app/support-knowledge-search/` | 1 |
| `frontend/app/support-lead/` | 2 |
| `frontend/app/support-load-recovery/` | 2 |
| `frontend/app/support-manager/` | 2 |
| `frontend/app/support-migration/` | 2 |
| `frontend/app/support-notification-governance/` | 2 |
| `frontend/app/support-observability/` | 2 |
| `frontend/app/support-operations/` | 1 |
| `frontend/app/support-orchestration/` | 2 |
| `frontend/app/support-performance/` | 2 |
| `frontend/app/support-performance-analytics/` | 2 |
| `frontend/app/support-privacy/` | 3 |
| `frontend/app/support-processing/` | 2 |
| `frontend/app/support-quality-auditor/` | 2 |
| `frontend/app/support-quality-management/` | 2 |
| `frontend/app/support-recovery/` | 2 |
| `frontend/app/support-release/` | 2 |
| `frontend/app/support-resilience/` | 2 |
| `frontend/app/support-roadmap-closure/` | 2 |
| `frontend/app/support-secrets-management/` | 2 |
| `frontend/app/support-security/` | 2 |
| `frontend/app/support-security-operations/` | 2 |
| `frontend/app/support-security-protection/` | 2 |
| `frontend/app/support-slo/` | 2 |
| `frontend/app/support-specialist/` | 2 |
| `frontend/app/support-sso/` | 2 |
| `frontend/app/support-supply-chain/` | 2 |
| `frontend/app/support-team-lead/` | 2 |
| `frontend/app/support-tenant-security/` | 2 |
| `frontend/app/support-workflow-automation/` | 2 |
| `frontend/app/support-workflow-verification/` | 2 |
| `frontend/app/technical-support-specialist/` | 2 |
| `frontend/app/trust-safety-specialist/` | 2 |
| `frontend/app/user/` | 131 |

## Appendix E. Service SQL table declaration inventory

Each row is a service-local table declaration found in an SQL artifact; a declaration in a later migration may modify an existing service baseline. This is not a live schema or single-writer proof.

| Service | Table identifier | Declaration source |
|---|---|---|
| `hyrrapp-billing-service` | `billing_consumer_inbox` | `services/hyrrapp-billing-service/src/main/resources/db/schema.sql:124` |
| `hyrrapp-billing-service` | `billing_consumer_inbox` | `services/hyrrapp-billing-service/target/classes/db/schema.sql:124` |
| `hyrrapp-billing-service` | `billing_invoices` | `services/hyrrapp-billing-service/src/main/resources/db/schema.sql:79` |
| `hyrrapp-billing-service` | `billing_invoices` | `services/hyrrapp-billing-service/target/classes/db/schema.sql:79` |
| `hyrrapp-billing-service` | `billing_outbox_events` | `services/hyrrapp-billing-service/src/main/resources/db/schema.sql:109` |
| `hyrrapp-billing-service` | `billing_outbox_events` | `services/hyrrapp-billing-service/target/classes/db/schema.sql:109` |
| `hyrrapp-billing-service` | `billing_plans` | `services/hyrrapp-billing-service/src/main/resources/db/schema.sql:1` |
| `hyrrapp-billing-service` | `billing_plans` | `services/hyrrapp-billing-service/target/classes/db/schema.sql:1` |
| `hyrrapp-billing-service` | `company_subscriptions` | `services/hyrrapp-billing-service/src/main/resources/db/schema.sql:18` |
| `hyrrapp-billing-service` | `company_subscriptions` | `services/hyrrapp-billing-service/target/classes/db/schema.sql:18` |
| `hyrrapp-billing-service` | `payment_records` | `services/hyrrapp-billing-service/src/main/resources/db/schema.sql:94` |
| `hyrrapp-billing-service` | `payment_records` | `services/hyrrapp-billing-service/target/classes/db/schema.sql:94` |
| `hyrrapp-billing-service` | `subscription_lifecycle_history` | `services/hyrrapp-billing-service/src/main/resources/db/schema.sql:64` |
| `hyrrapp-billing-service` | `subscription_lifecycle_history` | `services/hyrrapp-billing-service/target/classes/db/schema.sql:64` |
| `hyrrapp-governance-service` | `governance_audit_logs` | `services/hyrrapp-governance-service/src/main/resources/db/schema.sql:3` |
| `hyrrapp-governance-service` | `governance_audit_logs` | `services/hyrrapp-governance-service/target/classes/db/schema.sql:3` |
| `hyrrapp-governance-service` | `governance_feature_flags` | `services/hyrrapp-governance-service/src/main/resources/db/schema.sql:24` |
| `hyrrapp-governance-service` | `governance_feature_flags` | `services/hyrrapp-governance-service/target/classes/db/schema.sql:24` |
| `hyrrapp-governance-service` | `governance_inbox_events` | `services/hyrrapp-governance-service/src/main/resources/db/schema.sql:58` |
| `hyrrapp-governance-service` | `governance_inbox_events` | `services/hyrrapp-governance-service/target/classes/db/schema.sql:58` |
| `hyrrapp-governance-service` | `governance_platform_settings` | `services/hyrrapp-governance-service/src/main/resources/db/schema.sql:45` |
| `hyrrapp-governance-service` | `governance_platform_settings` | `services/hyrrapp-governance-service/target/classes/db/schema.sql:45` |
| `hyrrapp-identity-service` | `auth_audit_events` | `services/hyrrapp-identity-service/src/main/resources/db/schema.sql:85` |
| `hyrrapp-identity-service` | `auth_audit_events` | `services/hyrrapp-identity-service/target/classes/db/schema.sql:85` |
| `hyrrapp-identity-service` | `auth_otp_challenges` | `services/hyrrapp-identity-service/src/main/resources/db/schema.sql:49` |
| `hyrrapp-identity-service` | `auth_otp_challenges` | `services/hyrrapp-identity-service/target/classes/db/schema.sql:49` |
| `hyrrapp-identity-service` | `auth_password_reset_tokens` | `services/hyrrapp-identity-service/src/main/resources/db/schema.sql:21` |
| `hyrrapp-identity-service` | `auth_password_reset_tokens` | `services/hyrrapp-identity-service/target/classes/db/schema.sql:21` |
| `hyrrapp-identity-service` | `auth_refresh_tokens` | `services/hyrrapp-identity-service/src/main/resources/db/schema.sql:34` |
| `hyrrapp-identity-service` | `auth_refresh_tokens` | `services/hyrrapp-identity-service/target/classes/db/schema.sql:34` |
| `hyrrapp-identity-service` | `external_identities` | `services/hyrrapp-identity-service/src/main/resources/db/schema.sql:72` |
| `hyrrapp-identity-service` | `external_identities` | `services/hyrrapp-identity-service/target/classes/db/schema.sql:72` |
| `hyrrapp-identity-service` | `users` | `services/hyrrapp-identity-service/src/main/resources/db/schema.sql:4` |
| `hyrrapp-identity-service` | `users` | `services/hyrrapp-identity-service/target/classes/db/schema.sql:4` |
| `hyrrapp-notification-service` | `email_delivery_webhook_events` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V6__module22_suppression_and_delivery_events.sql:31` |
| `hyrrapp-notification-service` | `email_delivery_webhook_events` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:364` |
| `hyrrapp-notification-service` | `email_delivery_webhook_events` | `services/hyrrapp-notification-service/target/classes/db/migration/V6__module22_suppression_and_delivery_events.sql:31` |
| `hyrrapp-notification-service` | `email_delivery_webhook_events` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:364` |
| `hyrrapp-notification-service` | `email_recipient_suppressions` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V6__module22_suppression_and_delivery_events.sql:4` |
| `hyrrapp-notification-service` | `email_recipient_suppressions` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:337` |
| `hyrrapp-notification-service` | `email_recipient_suppressions` | `services/hyrrapp-notification-service/target/classes/db/migration/V6__module22_suppression_and_delivery_events.sql:4` |
| `hyrrapp-notification-service` | `email_recipient_suppressions` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:337` |
| `hyrrapp-notification-service` | `email_studio_audit_events` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V4__module19_email_template_studio.sql:82` |
| `hyrrapp-notification-service` | `email_studio_audit_events` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:313` |
| `hyrrapp-notification-service` | `email_studio_audit_events` | `services/hyrrapp-notification-service/target/classes/db/migration/V4__module19_email_template_studio.sql:82` |
| `hyrrapp-notification-service` | `email_studio_audit_events` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:313` |
| `hyrrapp-notification-service` | `email_studio_template_versions` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V4__module19_email_template_studio.sql:44` |
| `hyrrapp-notification-service` | `email_studio_template_versions` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:275` |
| `hyrrapp-notification-service` | `email_studio_template_versions` | `services/hyrrapp-notification-service/target/classes/db/migration/V4__module19_email_template_studio.sql:44` |
| `hyrrapp-notification-service` | `email_studio_template_versions` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:275` |
| `hyrrapp-notification-service` | `email_studio_templates` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V4__module19_email_template_studio.sql:6` |
| `hyrrapp-notification-service` | `email_studio_templates` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:237` |
| `hyrrapp-notification-service` | `email_studio_templates` | `services/hyrrapp-notification-service/target/classes/db/migration/V4__module19_email_template_studio.sql:6` |
| `hyrrapp-notification-service` | `email_studio_templates` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:237` |
| `hyrrapp-notification-service` | `notification_automation_executions` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V11__module33_notification_automation_engine_and_rules.sql:27` |
| `hyrrapp-notification-service` | `notification_automation_executions` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:642` |
| `hyrrapp-notification-service` | `notification_automation_executions` | `services/hyrrapp-notification-service/target/classes/db/migration/V11__module33_notification_automation_engine_and_rules.sql:27` |
| `hyrrapp-notification-service` | `notification_automation_executions` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:642` |
| `hyrrapp-notification-service` | `notification_automation_rules` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V11__module33_notification_automation_engine_and_rules.sql:3` |
| `hyrrapp-notification-service` | `notification_automation_rules` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:618` |
| `hyrrapp-notification-service` | `notification_automation_rules` | `services/hyrrapp-notification-service/target/classes/db/migration/V11__module33_notification_automation_engine_and_rules.sql:3` |
| `hyrrapp-notification-service` | `notification_automation_rules` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:618` |
| `hyrrapp-notification-service` | `notification_consumer_inbox` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V1__notification_service_baseline_schema.sql:40` |
| `hyrrapp-notification-service` | `notification_consumer_inbox` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:35` |
| `hyrrapp-notification-service` | `notification_consumer_inbox` | `services/hyrrapp-notification-service/target/classes/db/migration/V1__notification_service_baseline_schema.sql:40` |
| `hyrrapp-notification-service` | `notification_consumer_inbox` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:35` |
| `hyrrapp-notification-service` | `notification_data_portability_audits` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V13__module46_data_portability_and_migration_checkpoints.sql:19` |
| `hyrrapp-notification-service` | `notification_data_portability_audits` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:795` |
| `hyrrapp-notification-service` | `notification_data_portability_audits` | `services/hyrrapp-notification-service/target/classes/db/migration/V13__module46_data_portability_and_migration_checkpoints.sql:19` |
| `hyrrapp-notification-service` | `notification_data_portability_audits` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:795` |
| `hyrrapp-notification-service` | `notification_decision_audits` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V10__module32_notification_explainability_feedback_quality.sql:3` |
| `hyrrapp-notification-service` | `notification_decision_audits` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:570` |
| `hyrrapp-notification-service` | `notification_decision_audits` | `services/hyrrapp-notification-service/target/classes/db/migration/V10__module32_notification_explainability_feedback_quality.sql:3` |
| `hyrrapp-notification-service` | `notification_decision_audits` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:570` |
| `hyrrapp-notification-service` | `notification_delivery_records` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V1__notification_service_baseline_schema.sql:120` |
| `hyrrapp-notification-service` | `notification_delivery_records` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:127` |
| `hyrrapp-notification-service` | `notification_delivery_records` | `services/hyrrapp-notification-service/target/classes/db/migration/V1__notification_service_baseline_schema.sql:120` |
| `hyrrapp-notification-service` | `notification_delivery_records` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:127` |
| `hyrrapp-notification-service` | `notification_digest_batches` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V7__module23_inbox_preferences_quiet_hours_digest.sql:18` |
| `hyrrapp-notification-service` | `notification_digest_batches` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:399` |
| `hyrrapp-notification-service` | `notification_digest_batches` | `services/hyrrapp-notification-service/target/classes/db/migration/V7__module23_inbox_preferences_quiet_hours_digest.sql:18` |
| `hyrrapp-notification-service` | `notification_digest_batches` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:399` |
| `hyrrapp-notification-service` | `notification_digest_items` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V7__module23_inbox_preferences_quiet_hours_digest.sql:39` |
| `hyrrapp-notification-service` | `notification_digest_items` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:420` |
| `hyrrapp-notification-service` | `notification_digest_items` | `services/hyrrapp-notification-service/target/classes/db/migration/V7__module23_inbox_preferences_quiet_hours_digest.sql:39` |
| `hyrrapp-notification-service` | `notification_digest_items` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:420` |
| `hyrrapp-notification-service` | `notification_events` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V1__notification_service_baseline_schema.sql:7` |
| `hyrrapp-notification-service` | `notification_events` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:1` |
| `hyrrapp-notification-service` | `notification_events` | `services/hyrrapp-notification-service/target/classes/db/migration/V1__notification_service_baseline_schema.sql:7` |
| `hyrrapp-notification-service` | `notification_events` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:1` |
| `hyrrapp-notification-service` | `notification_feature_flag_audits` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:705` |
| `hyrrapp-notification-service` | `notification_feature_flag_audits` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:705` |
| `hyrrapp-notification-service` | `notification_feature_flags` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:669` |
| `hyrrapp-notification-service` | `notification_feature_flags` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:669` |
| `hyrrapp-notification-service` | `notification_feedbacks` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V10__module32_notification_explainability_feedback_quality.sql:32` |
| `hyrrapp-notification-service` | `notification_feedbacks` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:599` |
| `hyrrapp-notification-service` | `notification_feedbacks` | `services/hyrrapp-notification-service/target/classes/db/migration/V10__module32_notification_explainability_feedback_quality.sql:32` |
| `hyrrapp-notification-service` | `notification_feedbacks` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:599` |
| `hyrrapp-notification-service` | `notification_migration_checkpoints` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V13__module46_data_portability_and_migration_checkpoints.sql:5` |
| `hyrrapp-notification-service` | `notification_migration_checkpoints` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:781` |
| `hyrrapp-notification-service` | `notification_migration_checkpoints` | `services/hyrrapp-notification-service/target/classes/db/migration/V13__module46_data_portability_and_migration_checkpoints.sql:5` |
| `hyrrapp-notification-service` | `notification_migration_checkpoints` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:781` |
| `hyrrapp-notification-service` | `notification_policies` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V3__module17_notification_policy_engine.sql:10` |
| `hyrrapp-notification-service` | `notification_policies` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:167` |
| `hyrrapp-notification-service` | `notification_policies` | `services/hyrrapp-notification-service/target/classes/db/migration/V3__module17_notification_policy_engine.sql:10` |
| `hyrrapp-notification-service` | `notification_policies` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:167` |
| `hyrrapp-notification-service` | `notification_policy_versions` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V3__module17_notification_policy_engine.sql:45` |
| `hyrrapp-notification-service` | `notification_policy_versions` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:202` |
| `hyrrapp-notification-service` | `notification_policy_versions` | `services/hyrrapp-notification-service/target/classes/db/migration/V3__module17_notification_policy_engine.sql:45` |
| `hyrrapp-notification-service` | `notification_policy_versions` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:202` |
| `hyrrapp-notification-service` | `notification_preferences` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V1__notification_service_baseline_schema.sql:97` |
| `hyrrapp-notification-service` | `notification_preferences` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:98` |
| `hyrrapp-notification-service` | `notification_preferences` | `services/hyrrapp-notification-service/target/classes/db/migration/V1__notification_service_baseline_schema.sql:97` |
| `hyrrapp-notification-service` | `notification_preferences` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:98` |
| `hyrrapp-notification-service` | `notification_push_subscriptions` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V9__module25_realtime_sse_and_push_subscriptions.sql:3` |
| `hyrrapp-notification-service` | `notification_push_subscriptions` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:487` |
| `hyrrapp-notification-service` | `notification_push_subscriptions` | `services/hyrrapp-notification-service/target/classes/db/migration/V9__module25_realtime_sse_and_push_subscriptions.sql:3` |
| `hyrrapp-notification-service` | `notification_push_subscriptions` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:487` |
| `hyrrapp-notification-service` | `notification_subscription_projections` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:543` |
| `hyrrapp-notification-service` | `notification_subscription_projections` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:543` |
| `hyrrapp-notification-service` | `notification_tenant_configuration_audits` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V12__module45_tenant_notification_configuration.sql:34` |
| `hyrrapp-notification-service` | `notification_tenant_configuration_audits` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:764` |
| `hyrrapp-notification-service` | `notification_tenant_configuration_audits` | `services/hyrrapp-notification-service/target/classes/db/migration/V12__module45_tenant_notification_configuration.sql:34` |
| `hyrrapp-notification-service` | `notification_tenant_configuration_audits` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:764` |
| `hyrrapp-notification-service` | `notification_tenant_configurations` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V12__module45_tenant_notification_configuration.sql:5` |
| `hyrrapp-notification-service` | `notification_tenant_configurations` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:735` |
| `hyrrapp-notification-service` | `notification_tenant_configurations` | `services/hyrrapp-notification-service/target/classes/db/migration/V12__module45_tenant_notification_configuration.sql:5` |
| `hyrrapp-notification-service` | `notification_tenant_configurations` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:735` |
| `hyrrapp-notification-service` | `notification_tenant_flag_overrides` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:690` |
| `hyrrapp-notification-service` | `notification_tenant_flag_overrides` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:690` |
| `hyrrapp-notification-service` | `notification_usage_records` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:509` |
| `hyrrapp-notification-service` | `notification_usage_records` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:509` |
| `hyrrapp-notification-service` | `notification_usage_reservations` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:525` |
| `hyrrapp-notification-service` | `notification_usage_reservations` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:525` |
| `hyrrapp-notification-service` | `notifications` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V1__notification_service_baseline_schema.sql:68` |
| `hyrrapp-notification-service` | `notifications` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:63` |
| `hyrrapp-notification-service` | `notifications` | `services/hyrrapp-notification-service/target/classes/db/migration/V1__notification_service_baseline_schema.sql:68` |
| `hyrrapp-notification-service` | `notifications` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:63` |
| `hyrrapp-notification-service` | `scheduled_job_executions` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V8__module24_background_jobs_and_scheduling.sql:43` |
| `hyrrapp-notification-service` | `scheduled_job_executions` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:471` |
| `hyrrapp-notification-service` | `scheduled_job_executions` | `services/hyrrapp-notification-service/target/classes/db/migration/V8__module24_background_jobs_and_scheduling.sql:43` |
| `hyrrapp-notification-service` | `scheduled_job_executions` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:471` |
| `hyrrapp-notification-service` | `scheduled_jobs` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V8__module24_background_jobs_and_scheduling.sql:3` |
| `hyrrapp-notification-service` | `scheduled_jobs` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:431` |
| `hyrrapp-notification-service` | `scheduled_jobs` | `services/hyrrapp-notification-service/target/classes/db/migration/V8__module24_background_jobs_and_scheduling.sql:3` |
| `hyrrapp-notification-service` | `scheduled_jobs` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:431` |
| `hyrrapp-notification-service` | `webhook_deliveries` | `services/hyrrapp-notification-service/src/main/resources/db/migration/V1__notification_service_baseline_schema.sql:25` |
| `hyrrapp-notification-service` | `webhook_deliveries` | `services/hyrrapp-notification-service/src/main/resources/db/schema.sql:19` |
| `hyrrapp-notification-service` | `webhook_deliveries` | `services/hyrrapp-notification-service/target/classes/db/migration/V1__notification_service_baseline_schema.sql:25` |
| `hyrrapp-notification-service` | `webhook_deliveries` | `services/hyrrapp-notification-service/target/classes/db/schema.sql:19` |
| `hyrrapp-profile-service` | `profile_audit_events` | `services/hyrrapp-profile-service/src/main/resources/db/schema.sql:160` |
| `hyrrapp-profile-service` | `profile_audit_events` | `services/hyrrapp-profile-service/target/classes/db/schema.sql:160` |
| `hyrrapp-profile-service` | `user_certifications` | `services/hyrrapp-profile-service/src/main/resources/db/schema.sql:91` |
| `hyrrapp-profile-service` | `user_certifications` | `services/hyrrapp-profile-service/target/classes/db/schema.sql:91` |
| `hyrrapp-profile-service` | `user_educations` | `services/hyrrapp-profile-service/src/main/resources/db/schema.sql:60` |
| `hyrrapp-profile-service` | `user_educations` | `services/hyrrapp-profile-service/target/classes/db/schema.sql:60` |
| `hyrrapp-profile-service` | `user_experiences` | `services/hyrrapp-profile-service/src/main/resources/db/schema.sql:39` |
| `hyrrapp-profile-service` | `user_experiences` | `services/hyrrapp-profile-service/target/classes/db/schema.sql:39` |
| `hyrrapp-profile-service` | `user_job_preferences` | `services/hyrrapp-profile-service/src/main/resources/db/schema.sql:126` |
| `hyrrapp-profile-service` | `user_job_preferences` | `services/hyrrapp-profile-service/target/classes/db/schema.sql:126` |
| `hyrrapp-profile-service` | `user_profiles` | `services/hyrrapp-profile-service/src/main/resources/db/schema.sql:4` |
| `hyrrapp-profile-service` | `user_profiles` | `services/hyrrapp-profile-service/target/classes/db/schema.sql:4` |
| `hyrrapp-profile-service` | `user_projects` | `services/hyrrapp-profile-service/src/main/resources/db/schema.sql:108` |
| `hyrrapp-profile-service` | `user_projects` | `services/hyrrapp-profile-service/target/classes/db/schema.sql:108` |
| `hyrrapp-profile-service` | `user_skills` | `services/hyrrapp-profile-service/src/main/resources/db/schema.sql:77` |
| `hyrrapp-profile-service` | `user_skills` | `services/hyrrapp-profile-service/target/classes/db/schema.sql:77` |
| `hyrrapp-recommendation-service` | `candidate_job_matches` | `services/hyrrapp-recommendation-service/src/main/resources/db/schema.sql:9` |
| `hyrrapp-recommendation-service` | `candidate_job_matches` | `services/hyrrapp-recommendation-service/target/classes/db/schema.sql:9` |
| `hyrrapp-recommendation-service` | `candidate_skills` | `services/hyrrapp-recommendation-service/src/main/resources/db/schema.sql:215` |
| `hyrrapp-recommendation-service` | `candidate_skills` | `services/hyrrapp-recommendation-service/target/classes/db/schema.sql:215` |
| `hyrrapp-recommendation-service` | `career_readiness_snapshots` | `services/hyrrapp-recommendation-service/src/main/resources/db/schema.sql:237` |
| `hyrrapp-recommendation-service` | `career_readiness_snapshots` | `services/hyrrapp-recommendation-service/target/classes/db/schema.sql:237` |
| `hyrrapp-recommendation-service` | `inbox_events` | `services/hyrrapp-recommendation-service/src/main/resources/db/schema.sql:198` |
| `hyrrapp-recommendation-service` | `inbox_events` | `services/hyrrapp-recommendation-service/target/classes/db/schema.sql:198` |
| `hyrrapp-recommendation-service` | `recommendation_activities` | `services/hyrrapp-recommendation-service/src/main/resources/db/schema.sql:102` |
| `hyrrapp-recommendation-service` | `recommendation_activities` | `services/hyrrapp-recommendation-service/target/classes/db/schema.sql:102` |
| `hyrrapp-recommendation-service` | `recommendation_feedback` | `services/hyrrapp-recommendation-service/src/main/resources/db/schema.sql:61` |
| `hyrrapp-recommendation-service` | `recommendation_feedback` | `services/hyrrapp-recommendation-service/target/classes/db/schema.sql:61` |
| `hyrrapp-recommendation-service` | `recommendation_impressions` | `services/hyrrapp-recommendation-service/src/main/resources/db/schema.sql:83` |
| `hyrrapp-recommendation-service` | `recommendation_impressions` | `services/hyrrapp-recommendation-service/target/classes/db/schema.sql:83` |
| `hyrrapp-recommendation-service` | `recommendation_metric_aggregates` | `services/hyrrapp-recommendation-service/src/main/resources/db/schema.sql:275` |
| `hyrrapp-recommendation-service` | `recommendation_metric_aggregates` | `services/hyrrapp-recommendation-service/target/classes/db/schema.sql:275` |
| `hyrrapp-recommendation-service` | `recruiter_tasks` | `services/hyrrapp-recommendation-service/src/main/resources/db/schema.sql:174` |
| `hyrrapp-recommendation-service` | `recruiter_tasks` | `services/hyrrapp-recommendation-service/target/classes/db/schema.sql:174` |
| `hyrrapp-recommendation-service` | `skill_market_trends` | `services/hyrrapp-recommendation-service/src/main/resources/db/schema.sql:258` |
| `hyrrapp-recommendation-service` | `skill_market_trends` | `services/hyrrapp-recommendation-service/target/classes/db/schema.sql:258` |
| `hyrrapp-recommendation-service` | `user_interest_dimensions` | `services/hyrrapp-recommendation-service/src/main/resources/db/schema.sql:160` |
| `hyrrapp-recommendation-service` | `user_interest_dimensions` | `services/hyrrapp-recommendation-service/target/classes/db/schema.sql:160` |
| `hyrrapp-recommendation-service` | `user_interest_profiles` | `services/hyrrapp-recommendation-service/src/main/resources/db/schema.sql:143` |
| `hyrrapp-recommendation-service` | `user_interest_profiles` | `services/hyrrapp-recommendation-service/target/classes/db/schema.sql:143` |
| `hyrrapp-recommendation-service` | `user_learning_objectives` | `services/hyrrapp-recommendation-service/src/main/resources/db/schema.sql:123` |
| `hyrrapp-recommendation-service` | `user_learning_objectives` | `services/hyrrapp-recommendation-service/target/classes/db/schema.sql:123` |
| `hyrrapp-recommendation-service` | `user_recommendation_preferences` | `services/hyrrapp-recommendation-service/src/main/resources/db/schema.sql:43` |
| `hyrrapp-recommendation-service` | `user_recommendation_preferences` | `services/hyrrapp-recommendation-service/target/classes/db/schema.sql:43` |
| `hyrrapp-recommendation-service` | `user_saved_jobs` | `services/hyrrapp-recommendation-service/src/main/resources/db/schema.sql:31` |
| `hyrrapp-recommendation-service` | `user_saved_jobs` | `services/hyrrapp-recommendation-service/target/classes/db/schema.sql:31` |
| `hyrrapp-search-service` | `search_alert_deliveries` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:409` |
| `hyrrapp-search-service` | `search_alert_deliveries` | `services/hyrrapp-search-service/target/classes/db/schema.sql:409` |
| `hyrrapp-search-service` | `search_alert_execution_history` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:423` |
| `hyrrapp-search-service` | `search_alert_execution_history` | `services/hyrrapp-search-service/target/classes/db/schema.sql:423` |
| `hyrrapp-search-service` | `search_analytics_events` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:209` |
| `hyrrapp-search-service` | `search_analytics_events` | `services/hyrrapp-search-service/target/classes/db/schema.sql:209` |
| `hyrrapp-search-service` | `search_backfill_checkpoints` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:120` |
| `hyrrapp-search-service` | `search_backfill_checkpoints` | `services/hyrrapp-search-service/target/classes/db/schema.sql:120` |
| `hyrrapp-search-service` | `search_candidate_projections` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:40` |
| `hyrrapp-search-service` | `search_candidate_projections` | `services/hyrrapp-search-service/target/classes/db/schema.sql:40` |
| `hyrrapp-search-service` | `search_company_projections` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:25` |
| `hyrrapp-search-service` | `search_company_projections` | `services/hyrrapp-search-service/target/classes/db/schema.sql:25` |
| `hyrrapp-search-service` | `search_document_projections` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:55` |
| `hyrrapp-search-service` | `search_document_projections` | `services/hyrrapp-search-service/target/classes/db/schema.sql:55` |
| `hyrrapp-search-service` | `search_execution_histories` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:442` |
| `hyrrapp-search-service` | `search_execution_histories` | `services/hyrrapp-search-service/target/classes/db/schema.sql:442` |
| `hyrrapp-search-service` | `search_export_audit_records` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:544` |
| `hyrrapp-search-service` | `search_export_audit_records` | `services/hyrrapp-search-service/target/classes/db/schema.sql:544` |
| `hyrrapp-search-service` | `search_export_jobs` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:489` |
| `hyrrapp-search-service` | `search_export_jobs` | `services/hyrrapp-search-service/target/classes/db/schema.sql:489` |
| `hyrrapp-search-service` | `search_feedback_records` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:230` |
| `hyrrapp-search-service` | `search_feedback_records` | `services/hyrrapp-search-service/target/classes/db/schema.sql:230` |
| `hyrrapp-search-service` | `search_inbox_events` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:95` |
| `hyrrapp-search-service` | `search_inbox_events` | `services/hyrrapp-search-service/target/classes/db/schema.sql:95` |
| `hyrrapp-search-service` | `search_job_projections` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:3` |
| `hyrrapp-search-service` | `search_job_projections` | `services/hyrrapp-search-service/target/classes/db/schema.sql:3` |
| `hyrrapp-search-service` | `search_popular_queries` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:83` |
| `hyrrapp-search-service` | `search_popular_queries` | `services/hyrrapp-search-service/target/classes/db/schema.sql:83` |
| `hyrrapp-search-service` | `search_recent_history` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:74` |
| `hyrrapp-search-service` | `search_recent_history` | `services/hyrrapp-search-service/target/classes/db/schema.sql:74` |
| `hyrrapp-search-service` | `search_reconciliation_checkpoints` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:143` |
| `hyrrapp-search-service` | `search_reconciliation_checkpoints` | `services/hyrrapp-search-service/target/classes/db/schema.sql:143` |
| `hyrrapp-search-service` | `search_reports` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:519` |
| `hyrrapp-search-service` | `search_reports` | `services/hyrrapp-search-service/target/classes/db/schema.sql:519` |
| `hyrrapp-search-service` | `search_saved_candidate_comparisons` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:308` |
| `hyrrapp-search-service` | `search_saved_candidate_comparisons` | `services/hyrrapp-search-service/target/classes/db/schema.sql:308` |
| `hyrrapp-search-service` | `search_saved_queries` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:248` |
| `hyrrapp-search-service` | `search_saved_queries` | `services/hyrrapp-search-service/target/classes/db/schema.sql:248` |
| `hyrrapp-search-service` | `search_saved_searches` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:379` |
| `hyrrapp-search-service` | `search_saved_searches` | `services/hyrrapp-search-service/target/classes/db/schema.sql:379` |
| `hyrrapp-search-service` | `search_session_context_snapshots` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:291` |
| `hyrrapp-search-service` | `search_session_context_snapshots` | `services/hyrrapp-search-service/target/classes/db/schema.sql:291` |
| `hyrrapp-search-service` | `search_session_contexts` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:272` |
| `hyrrapp-search-service` | `search_session_contexts` | `services/hyrrapp-search-service/target/classes/db/schema.sql:272` |
| `hyrrapp-search-service` | `search_templates` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:465` |
| `hyrrapp-search-service` | `search_templates` | `services/hyrrapp-search-service/target/classes/db/schema.sql:465` |
| `hyrrapp-search-service` | `search_tombstones` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:193` |
| `hyrrapp-search-service` | `search_tombstones` | `services/hyrrapp-search-service/target/classes/db/schema.sql:193` |
| `hyrrapp-search-service` | `search_validation_checkpoints` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:169` |
| `hyrrapp-search-service` | `search_validation_checkpoints` | `services/hyrrapp-search-service/target/classes/db/schema.sql:169` |
| `hyrrapp-search-service` | `search_workspace_collection_items` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:580` |
| `hyrrapp-search-service` | `search_workspace_collection_items` | `services/hyrrapp-search-service/target/classes/db/schema.sql:580` |
| `hyrrapp-search-service` | `search_workspace_collections` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:563` |
| `hyrrapp-search-service` | `search_workspace_collections` | `services/hyrrapp-search-service/target/classes/db/schema.sql:563` |
| `hyrrapp-search-service` | `search_workspace_resource_preferences` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:597` |
| `hyrrapp-search-service` | `search_workspace_resource_preferences` | `services/hyrrapp-search-service/target/classes/db/schema.sql:597` |
| `hyrrapp-search-service` | `search_workspace_user_settings` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:616` |
| `hyrrapp-search-service` | `search_workspace_user_settings` | `services/hyrrapp-search-service/target/classes/db/schema.sql:616` |
| `hyrrapp-search-service` | `user_search_preferences` | `services/hyrrapp-search-service/src/main/resources/db/schema.sql:329` |
| `hyrrapp-search-service` | `user_search_preferences` | `services/hyrrapp-search-service/target/classes/db/schema.sql:329` |

## Appendix F. React literal route declaration inventory

These are literal `<Route path="..."` declarations in the React router. Routes generated by alias arrays and vanilla HTML are additional and must be resolved in the route-parity task.

| Route path | Source |
|---|---|
| `/login` | `frontend/src/app/routes.tsx:231` |
| `/login/` | `frontend/src/app/routes.tsx:232` |
| `/login.html` | `frontend/src/app/routes.tsx:233` |
| `/auth/login` | `frontend/src/app/routes.tsx:234` |
| `/auth/login/` | `frontend/src/app/routes.tsx:235` |
| `/auth/login/index.html` | `frontend/src/app/routes.tsx:236` |
| `/admin/login` | `frontend/src/app/routes.tsx:237` |
| `/admin/login/` | `frontend/src/app/routes.tsx:238` |
| `/register` | `frontend/src/app/routes.tsx:239` |
| `/register/` | `frontend/src/app/routes.tsx:240` |
| `/register.html` | `frontend/src/app/routes.tsx:241` |
| `/auth/register` | `frontend/src/app/routes.tsx:242` |
| `/auth/register/` | `frontend/src/app/routes.tsx:243` |
| `/auth/register/index.html` | `frontend/src/app/routes.tsx:244` |
| `/forgot-password` | `frontend/src/app/routes.tsx:247` |
| `/forgot-password/` | `frontend/src/app/routes.tsx:248` |
| `/forgot-password.html` | `frontend/src/app/routes.tsx:249` |
| `/auth/forgot-password` | `frontend/src/app/routes.tsx:250` |
| `/auth/forgot-password/` | `frontend/src/app/routes.tsx:251` |
| `/auth/forgot-password/index.html` | `frontend/src/app/routes.tsx:252` |
| `/reset-password` | `frontend/src/app/routes.tsx:255` |
| `/reset-password/` | `frontend/src/app/routes.tsx:256` |
| `/reset-password.html` | `frontend/src/app/routes.tsx:257` |
| `/auth/reset-password` | `frontend/src/app/routes.tsx:258` |
| `/auth/reset-password/` | `frontend/src/app/routes.tsx:259` |
| `/auth/reset-password/index.html` | `frontend/src/app/routes.tsx:260` |
| `/2fa` | `frontend/src/app/routes.tsx:263` |
| `/2fa/` | `frontend/src/app/routes.tsx:264` |
| `/2fa.html` | `frontend/src/app/routes.tsx:265` |
| `/auth/2fa` | `frontend/src/app/routes.tsx:266` |
| `/auth/2fa/` | `frontend/src/app/routes.tsx:267` |
| `/auth/2fa.html` | `frontend/src/app/routes.tsx:268` |
| `/auth/2fa/index.html` | `frontend/src/app/routes.tsx:269` |
| `/device-trust` | `frontend/src/app/routes.tsx:272` |
| `/device-trust/` | `frontend/src/app/routes.tsx:273` |
| `/auth/device-trust` | `frontend/src/app/routes.tsx:274` |
| `/auth/device-trust/` | `frontend/src/app/routes.tsx:275` |
| `/auth/device-trust/index.html` | `frontend/src/app/routes.tsx:276` |
| `/oauth-callback` | `frontend/src/app/routes.tsx:279` |
| `/oauth-callback/` | `frontend/src/app/routes.tsx:280` |
| `/oauth-callback.html` | `frontend/src/app/routes.tsx:281` |
| `/auth/oauth-callback` | `frontend/src/app/routes.tsx:282` |
| `/auth/oauth-callback/` | `frontend/src/app/routes.tsx:283` |
| `/auth/oauth-callback/index.html` | `frontend/src/app/routes.tsx:284` |
| `/invitation` | `frontend/src/app/routes.tsx:287` |
| `/invitation/` | `frontend/src/app/routes.tsx:288` |
| `/auth/invitation` | `frontend/src/app/routes.tsx:289` |
| `/auth/invitation/` | `frontend/src/app/routes.tsx:290` |
| `/auth/invitation/index.html` | `frontend/src/app/routes.tsx:291` |
| `/welcome` | `frontend/src/app/routes.tsx:294` |
| `/welcome/` | `frontend/src/app/routes.tsx:295` |
| `/app/welcome` | `frontend/src/app/routes.tsx:296` |
| `/onboarding` | `frontend/src/app/routes.tsx:297` |
| `/onboarding/` | `frontend/src/app/routes.tsx:298` |
| `/app/onboarding` | `frontend/src/app/routes.tsx:299` |
| `/app/onboarding/` | `frontend/src/app/routes.tsx:300` |
| `/onboarding/role-activation` | `frontend/src/app/routes.tsx:301` |
| `/onboarding/role-activation/` | `frontend/src/app/routes.tsx:302` |
| `/onboarding/verification` | `frontend/src/app/routes.tsx:303` |
| `/onboarding/verification/` | `frontend/src/app/routes.tsx:304` |
| `/pricing` | `frontend/src/app/routes.tsx:307` |
| `/landing/pricing` | `frontend/src/app/routes.tsx:308` |
| `/landing/pricing/` | `frontend/src/app/routes.tsx:309` |
| `/about` | `frontend/src/app/routes.tsx:312` |
| `/landing/about` | `frontend/src/app/routes.tsx:313` |
| `/landing/about/` | `frontend/src/app/routes.tsx:314` |
| `/organization` | `frontend/src/app/routes.tsx:317` |
| `/organization/` | `frontend/src/app/routes.tsx:318` |
| `/organizations` | `frontend/src/app/routes.tsx:319` |
| `/organizations/` | `frontend/src/app/routes.tsx:320` |
| `/landing/organization` | `frontend/src/app/routes.tsx:321` |
| `/landing/organization/` | `frontend/src/app/routes.tsx:322` |
| `/landing/organizations` | `frontend/src/app/routes.tsx:323` |
| `/landing/organizations/` | `frontend/src/app/routes.tsx:324` |
| `/company-register` | `frontend/src/app/routes.tsx:327` |
| `/landing/company-register` | `frontend/src/app/routes.tsx:328` |
| `/landing/company-register/` | `frontend/src/app/routes.tsx:329` |
| `/contact` | `frontend/src/app/routes.tsx:332` |
| `/landing/contact` | `frontend/src/app/routes.tsx:333` |
| `/landing/contact/` | `frontend/src/app/routes.tsx:334` |
| `/careers` | `frontend/src/app/routes.tsx:337` |
| `/landing/careers` | `frontend/src/app/routes.tsx:338` |
| `/landing/careers/` | `frontend/src/app/routes.tsx:339` |
| `/blog` | `frontend/src/app/routes.tsx:342` |
| `/landing/blog` | `frontend/src/app/routes.tsx:343` |
| `/landing/blog/` | `frontend/src/app/routes.tsx:344` |
| `/guides` | `frontend/src/app/routes.tsx:347` |
| `/landing/guides` | `frontend/src/app/routes.tsx:348` |
| `/landing/guides/` | `frontend/src/app/routes.tsx:349` |
| `/help-center` | `frontend/src/app/routes.tsx:352` |
| `/landing/help-center` | `frontend/src/app/routes.tsx:353` |
| `/landing/help-center/` | `frontend/src/app/routes.tsx:354` |
| `/templates` | `frontend/src/app/routes.tsx:357` |
| `/landing/templates` | `frontend/src/app/routes.tsx:358` |
| `/landing/templates/` | `frontend/src/app/routes.tsx:359` |
| `/trust-center` | `frontend/src/app/routes.tsx:362` |
| `/landing/trust-center` | `frontend/src/app/routes.tsx:363` |
| `/landing/trust-center/` | `frontend/src/app/routes.tsx:364` |
| `/system-status` | `frontend/src/app/routes.tsx:367` |
| `/landing/system-status` | `frontend/src/app/routes.tsx:368` |
| `/landing/system-status/` | `frontend/src/app/routes.tsx:369` |
| `/privacy` | `frontend/src/app/routes.tsx:372` |
| `/landing/privacy` | `frontend/src/app/routes.tsx:373` |
| `/landing/privacy/` | `frontend/src/app/routes.tsx:374` |
| `/terms` | `frontend/src/app/routes.tsx:377` |
| `/landing/terms` | `frontend/src/app/routes.tsx:378` |
| `/landing/terms/` | `frontend/src/app/routes.tsx:379` |
| `/data-policy` | `frontend/src/app/routes.tsx:382` |
| `/landing/data-policy` | `frontend/src/app/routes.tsx:383` |
| `/landing/data-policy/` | `frontend/src/app/routes.tsx:384` |
| `/system-admin` | `frontend/src/app/routes.tsx:387` |
| `/system-admin/` | `frontend/src/app/routes.tsx:388` |
| `/system-admin/profile` | `frontend/src/app/routes.tsx:389` |
| `/system-admin/profile/` | `frontend/src/app/routes.tsx:390` |
| `/system-admin/users` | `frontend/src/app/routes.tsx:391` |
| `/system-admin/users/` | `frontend/src/app/routes.tsx:392` |
| `/system-admin/users/:id` | `frontend/src/app/routes.tsx:393` |
| `/system-admin/users/:id/` | `frontend/src/app/routes.tsx:394` |
| `/system-admin/companies` | `frontend/src/app/routes.tsx:395` |
| `/system-admin/companies/` | `frontend/src/app/routes.tsx:396` |
| `/system-admin/companies/:id` | `frontend/src/app/routes.tsx:397` |
| `/system-admin/companies/:id/` | `frontend/src/app/routes.tsx:398` |
| `/system-admin/verification` | `frontend/src/app/routes.tsx:399` |
| `/system-admin/verification/` | `frontend/src/app/routes.tsx:400` |
| `/system-admin/verification/:companyId` | `frontend/src/app/routes.tsx:401` |
| `/system-admin/verification/:companyId/` | `frontend/src/app/routes.tsx:402` |
| `/system-admin/jobs` | `frontend/src/app/routes.tsx:403` |
| `/system-admin/jobs/` | `frontend/src/app/routes.tsx:404` |
| `/system-admin/jobs/:id` | `frontend/src/app/routes.tsx:405` |
| `/system-admin/jobs/:id/` | `frontend/src/app/routes.tsx:406` |
| `/system-admin/subscriptions` | `frontend/src/app/routes.tsx:407` |
| `/system-admin/subscriptions/` | `frontend/src/app/routes.tsx:408` |
| `/system-admin/subscriptions/plans` | `frontend/src/app/routes.tsx:409` |
| `/system-admin/subscriptions/plans/` | `frontend/src/app/routes.tsx:410` |
| `/system-admin/subscriptions/plan-builder` | `frontend/src/app/routes.tsx:411` |
| `/system-admin/subscriptions/plan-builder/` | `frontend/src/app/routes.tsx:412` |
| `/system-admin/subscriptions/plans/create` | `frontend/src/app/routes.tsx:413` |
| `/system-admin/subscriptions/plans/create/` | `frontend/src/app/routes.tsx:414` |
| `/system-admin/subscriptions/catalog` | `frontend/src/app/routes.tsx:415` |
| `/system-admin/subscriptions/catalog/` | `frontend/src/app/routes.tsx:416` |
| `/system-admin/subscriptions/overrides` | `frontend/src/app/routes.tsx:417` |
| `/system-admin/subscriptions/overrides/` | `frontend/src/app/routes.tsx:418` |
| `/system-admin/subscriptions/quotas` | `frontend/src/app/routes.tsx:419` |
| `/system-admin/subscriptions/quotas/` | `frontend/src/app/routes.tsx:420` |
| `/system-admin/billing` | `frontend/src/app/routes.tsx:421` |
| `/system-admin/billing/` | `frontend/src/app/routes.tsx:422` |
| `/system-admin/billing/overview` | `frontend/src/app/routes.tsx:423` |
| `/system-admin/billing/overview/` | `frontend/src/app/routes.tsx:424` |
| `/system-admin/billing/invoices` | `frontend/src/app/routes.tsx:425` |
| `/system-admin/billing/invoices/` | `frontend/src/app/routes.tsx:426` |
| `/system-admin/billing/transactions` | `frontend/src/app/routes.tsx:427` |
| `/system-admin/billing/transactions/` | `frontend/src/app/routes.tsx:428` |
| `/system-admin/billing/gateways` | `frontend/src/app/routes.tsx:429` |
| `/system-admin/billing/gateways/` | `frontend/src/app/routes.tsx:430` |
| `/system-admin/billing/dunning` | `frontend/src/app/routes.tsx:431` |
| `/system-admin/billing/dunning/` | `frontend/src/app/routes.tsx:432` |
| `/system-admin/billing/coupons` | `frontend/src/app/routes.tsx:433` |
| `/system-admin/billing/coupons/` | `frontend/src/app/routes.tsx:434` |
| `/system-admin/billing/settings` | `frontend/src/app/routes.tsx:435` |
| `/system-admin/billing/settings/` | `frontend/src/app/routes.tsx:436` |
| `/system-admin/billing/notifications` | `frontend/src/app/routes.tsx:437` |
| `/system-admin/billing/notifications/` | `frontend/src/app/routes.tsx:438` |
| `/system-admin/billing/reconciliation` | `frontend/src/app/routes.tsx:439` |
| `/system-admin/billing/reconciliation/` | `frontend/src/app/routes.tsx:440` |
| `/system-admin/billings` | `frontend/src/app/routes.tsx:441` |
| `/system-admin/billings/` | `frontend/src/app/routes.tsx:442` |
| `/system-admin/referrals` | `frontend/src/app/routes.tsx:443` |
| `/system-admin/referrals/` | `frontend/src/app/routes.tsx:444` |
| `/system-admin/referrals/analytics` | `frontend/src/app/routes.tsx:445` |
| `/system-admin/referrals/analytics/` | `frontend/src/app/routes.tsx:446` |
| `/system-admin/referrals/policies` | `frontend/src/app/routes.tsx:447` |
| `/system-admin/referrals/policies/` | `frontend/src/app/routes.tsx:448` |
| `/system-admin/referrals/investigations` | `frontend/src/app/routes.tsx:449` |
| `/system-admin/referrals/investigations/` | `frontend/src/app/routes.tsx:450` |
| `/system-admin/referrals/killswitch` | `frontend/src/app/routes.tsx:451` |
| `/system-admin/referrals/killswitch/` | `frontend/src/app/routes.tsx:452` |
| `/system-admin/referrals/kill-switch` | `frontend/src/app/routes.tsx:453` |
| `/system-admin/referrals/kill-switch/` | `frontend/src/app/routes.tsx:454` |
| `/system-admin/referrals/financial` | `frontend/src/app/routes.tsx:455` |
| `/system-admin/referrals/financial/` | `frontend/src/app/routes.tsx:456` |
| `/system-admin/referrals/disputes` | `frontend/src/app/routes.tsx:457` |
| `/system-admin/referrals/disputes/` | `frontend/src/app/routes.tsx:458` |
| `/system-admin/referrals/audit` | `frontend/src/app/routes.tsx:459` |
| `/system-admin/referrals/audit/` | `frontend/src/app/routes.tsx:460` |
| `/system-admin/referrals/dual-control` | `frontend/src/app/routes.tsx:461` |
| `/system-admin/referrals/dual-control/` | `frontend/src/app/routes.tsx:462` |
| `/system-admin/referrals/outbox` | `frontend/src/app/routes.tsx:463` |
| `/system-admin/referrals/outbox/` | `frontend/src/app/routes.tsx:464` |
| `/system-admin/referrals/workers` | `frontend/src/app/routes.tsx:465` |
| `/system-admin/referrals/workers/` | `frontend/src/app/routes.tsx:466` |
| `/system-admin/integrations` | `frontend/src/app/routes.tsx:468` |
| `/system-admin/integrations/` | `frontend/src/app/routes.tsx:469` |
| `/system-admin/integrations/catalog` | `frontend/src/app/routes.tsx:470` |
| `/system-admin/integrations/catalog/` | `frontend/src/app/routes.tsx:471` |
| `/system-admin/integrations/webhooks` | `frontend/src/app/routes.tsx:472` |
| `/system-admin/integrations/webhooks/` | `frontend/src/app/routes.tsx:473` |
| `/system-admin/integrations/health` | `frontend/src/app/routes.tsx:474` |
| `/system-admin/integrations/health/` | `frontend/src/app/routes.tsx:475` |
| `/system-admin/integrations/logs` | `frontend/src/app/routes.tsx:476` |
| `/system-admin/integrations/logs/` | `frontend/src/app/routes.tsx:477` |
| `/system-admin/integrations/governance` | `frontend/src/app/routes.tsx:478` |
| `/system-admin/integrations/governance/` | `frontend/src/app/routes.tsx:479` |
| `/system-admin/integrations/environments` | `frontend/src/app/routes.tsx:480` |
| `/system-admin/integrations/environments/` | `frontend/src/app/routes.tsx:481` |
| `/system-admin/integrations/alerts` | `frontend/src/app/routes.tsx:482` |
| `/system-admin/integrations/alerts/` | `frontend/src/app/routes.tsx:483` |
| `/system-admin/integrations/analytics` | `frontend/src/app/routes.tsx:484` |
| `/system-admin/integrations/analytics/` | `frontend/src/app/routes.tsx:485` |
| `/system-admin/integrations/readiness` | `frontend/src/app/routes.tsx:486` |
| `/system-admin/integrations/readiness/` | `frontend/src/app/routes.tsx:487` |
| `/system-admin/integrations/docs` | `frontend/src/app/routes.tsx:488` |
| `/system-admin/integrations/docs/` | `frontend/src/app/routes.tsx:489` |
| `/system-admin/security` | `frontend/src/app/routes.tsx:490` |
| `/system-admin/security/` | `frontend/src/app/routes.tsx:491` |
| `/system-admin/security/posture` | `frontend/src/app/routes.tsx:492` |
| `/system-admin/security/posture/` | `frontend/src/app/routes.tsx:493` |
| `/system-admin/security/iam` | `frontend/src/app/routes.tsx:494` |
| `/system-admin/security/iam/` | `frontend/src/app/routes.tsx:495` |
| `/system-admin/security/iam-foundation` | `frontend/src/app/routes.tsx:496` |
| `/system-admin/security/iam-foundation/` | `frontend/src/app/routes.tsx:497` |
| `/system-admin/security/iam-inventory` | `frontend/src/app/routes.tsx:498` |
| `/system-admin/security/iam-inventory/` | `frontend/src/app/routes.tsx:499` |
| `/system-admin/security/verification-foundation` | `frontend/src/app/routes.tsx:500` |
| `/system-admin/security/verification-foundation/` | `frontend/src/app/routes.tsx:501` |
| `/system-admin/security/iam-contracts` | `frontend/src/app/routes.tsx:502` |
| `/system-admin/security/iam-contracts/` | `frontend/src/app/routes.tsx:503` |
| `/system-admin/security/readiness` | `frontend/src/app/routes.tsx:504` |
| `/system-admin/security/readiness/` | `frontend/src/app/routes.tsx:505` |
| `/system-admin/security/canonical-identity` | `frontend/src/app/routes.tsx:506` |
| `/system-admin/security/canonical-identity/` | `frontend/src/app/routes.tsx:507` |
| `/system-admin/security/jwt-governance` | `frontend/src/app/routes.tsx:508` |
| `/system-admin/security/jwt-governance/` | `frontend/src/app/routes.tsx:509` |
| `/system-admin/security/session-governance` | `frontend/src/app/routes.tsx:510` |
| `/system-admin/security/session-governance/` | `frontend/src/app/routes.tsx:511` |
| `/system-admin/security/machine-identity-governance` | `frontend/src/app/routes.tsx:512` |
| `/system-admin/security/machine-identity-governance/` | `frontend/src/app/routes.tsx:513` |
| `/system-admin/security/identity-lifecycle-governance` | `frontend/src/app/routes.tsx:514` |
| `/system-admin/security/identity-lifecycle-governance/` | `frontend/src/app/routes.tsx:515` |
| `/system-admin/security/role-registry` | `frontend/src/app/routes.tsx:516` |
| `/system-admin/security/role-registry/` | `frontend/src/app/routes.tsx:517` |
| `/system-admin/security/administrative-roles` | `frontend/src/app/routes.tsx:518` |
| `/system-admin/security/administrative-roles/` | `frontend/src/app/routes.tsx:519` |
| `/system-admin/security/tenant-roles` | `frontend/src/app/routes.tsx:520` |
| `/system-admin/security/tenant-roles/` | `frontend/src/app/routes.tsx:521` |
| `/system-admin/security/domain-roles` | `frontend/src/app/routes.tsx:522` |
| `/system-admin/security/domain-roles/` | `frontend/src/app/routes.tsx:523` |
| `/system-admin/security/custom-roles` | `frontend/src/app/routes.tsx:524` |
| `/system-admin/security/custom-roles/` | `frontend/src/app/routes.tsx:525` |
| `/system-admin/security/permissions` | `frontend/src/app/routes.tsx:526` |
| `/system-admin/security/permissions/` | `frontend/src/app/routes.tsx:527` |
| `/system-admin/security/role-permissions` | `frontend/src/app/routes.tsx:528` |
| `/system-admin/security/role-permissions/` | `frontend/src/app/routes.tsx:529` |
| `/system-admin/security/access-assignments` | `frontend/src/app/routes.tsx:530` |
| `/system-admin/security/access-assignments/` | `frontend/src/app/routes.tsx:531` |
| `/system-admin/security/temporal-access` | `frontend/src/app/routes.tsx:532` |
| `/system-admin/security/temporal-access/` | `frontend/src/app/routes.tsx:533` |
| `/security-admin/temporal-access` | `frontend/src/app/routes.tsx:534` |
| `/audit-admin/temporal-access` | `frontend/src/app/routes.tsx:535` |
| `/compliance-admin/temporal-access` | `frontend/src/app/routes.tsx:536` |
| `/system-admin/security/privileged-access` | `frontend/src/app/routes.tsx:537` |
| `/system-admin/security/privileged-access/` | `frontend/src/app/routes.tsx:538` |
| `/security-admin/privileged-access` | `frontend/src/app/routes.tsx:539` |
| `/audit-admin/privileged-access` | `frontend/src/app/routes.tsx:540` |
| `/compliance-admin/privileged-access` | `frontend/src/app/routes.tsx:541` |
| `/system-admin/security/sod-governance` | `frontend/src/app/routes.tsx:542` |
| `/system-admin/security/sod-governance/` | `frontend/src/app/routes.tsx:543` |
| `/security-admin/sod-governance` | `frontend/src/app/routes.tsx:544` |
| `/audit-admin/sod-governance` | `frontend/src/app/routes.tsx:545` |
| `/compliance-admin/sod-governance` | `frontend/src/app/routes.tsx:546` |
| `/system-admin/security/jml-lifecycle` | `frontend/src/app/routes.tsx:547` |
| `/system-admin/security/jml-lifecycle/` | `frontend/src/app/routes.tsx:548` |
| `/security-admin/jml-lifecycle` | `frontend/src/app/routes.tsx:549` |
| `/audit-admin/jml-lifecycle` | `frontend/src/app/routes.tsx:550` |
| `/compliance-admin/jml-lifecycle` | `frontend/src/app/routes.tsx:551` |
| `/system-admin/security/access-certification` | `frontend/src/app/routes.tsx:552` |
| `/system-admin/security/access-certification/` | `frontend/src/app/routes.tsx:553` |
| `/security-admin/access-certification` | `frontend/src/app/routes.tsx:554` |
| `/audit-admin/access-certification` | `frontend/src/app/routes.tsx:555` |
| `/compliance-admin/access-certification` | `frontend/src/app/routes.tsx:556` |
| `/system-admin/security/access-risk` | `frontend/src/app/routes.tsx:557` |
| `/security-admin/access-risk` | `frontend/src/app/routes.tsx:558` |
| `/audit-admin/access-risk` | `frontend/src/app/routes.tsx:559` |
| `/compliance-admin/access-risk` | `frontend/src/app/routes.tsx:560` |
| `/system-admin/security/compliance-governance` | `frontend/src/app/routes.tsx:561` |
| `/security-admin/compliance-governance` | `frontend/src/app/routes.tsx:562` |
| `/audit-admin/compliance-governance` | `frontend/src/app/routes.tsx:563` |
| `/compliance-admin/compliance-governance` | `frontend/src/app/routes.tsx:564` |
| `/system-admin/security/remediation-governance` | `frontend/src/app/routes.tsx:565` |
| `/security-admin/remediation-governance` | `frontend/src/app/routes.tsx:566` |
| `/audit-admin/remediation-governance` | `frontend/src/app/routes.tsx:567` |
| `/compliance-admin/remediation-governance` | `frontend/src/app/routes.tsx:568` |
| `/system-admin/security/iam-command-center` | `frontend/src/app/routes.tsx:569` |
| `/super-admin/iam-command-center` | `frontend/src/app/routes.tsx:570` |
| `/security-admin/iam-command-center` | `frontend/src/app/routes.tsx:571` |
| `/audit-admin/iam-command-center` | `frontend/src/app/routes.tsx:572` |
| `/compliance-admin/iam-command-center` | `frontend/src/app/routes.tsx:573` |
| `/system-admin/security/role-management` | `frontend/src/app/routes.tsx:574` |
| `/super-admin/role-management` | `frontend/src/app/routes.tsx:575` |
| `/security-admin/role-management` | `frontend/src/app/routes.tsx:576` |
| `/audit-admin/role-management` | `frontend/src/app/routes.tsx:577` |
| `/compliance-admin/role-management` | `frontend/src/app/routes.tsx:578` |
| `/system-admin/security/permission-catalog` | `frontend/src/app/routes.tsx:579` |
| `/super-admin/permission-catalog` | `frontend/src/app/routes.tsx:580` |
| `/security-admin/permission-catalog` | `frontend/src/app/routes.tsx:581` |
| `/audit-admin/permission-catalog` | `frontend/src/app/routes.tsx:582` |
| `/compliance-admin/permission-catalog` | `frontend/src/app/routes.tsx:583` |
| `/system-admin/security/role-hierarchy` | `frontend/src/app/routes.tsx:584` |
| `/super-admin/role-hierarchy` | `frontend/src/app/routes.tsx:585` |
| `/security-admin/role-hierarchy` | `frontend/src/app/routes.tsx:586` |
| `/audit-admin/role-hierarchy` | `frontend/src/app/routes.tsx:587` |
| `/compliance-admin/role-hierarchy` | `frontend/src/app/routes.tsx:588` |
| `/system-admin/security/role-permission-matrix` | `frontend/src/app/routes.tsx:589` |
| `/super-admin/role-permission-matrix` | `frontend/src/app/routes.tsx:590` |
| `/security-admin/role-permission-matrix` | `frontend/src/app/routes.tsx:591` |
| `/audit-admin/role-permission-matrix` | `frontend/src/app/routes.tsx:592` |
| `/compliance-admin/role-permission-matrix` | `frontend/src/app/routes.tsx:593` |
| `/system-admin/security/identity-explorer` | `frontend/src/app/routes.tsx:594` |
| `/super-admin/identity-explorer` | `frontend/src/app/routes.tsx:595` |
| `/security-admin/identity-explorer` | `frontend/src/app/routes.tsx:596` |
| `/audit-admin/identity-explorer` | `frontend/src/app/routes.tsx:597` |
| `/compliance-admin/identity-explorer` | `frontend/src/app/routes.tsx:598` |
| `/system-admin/security/effective-permissions` | `frontend/src/app/routes.tsx:599` |
| `/super-admin/effective-permissions` | `frontend/src/app/routes.tsx:600` |
| `/security-admin/effective-permissions` | `frontend/src/app/routes.tsx:601` |
| `/audit-admin/effective-permissions` | `frontend/src/app/routes.tsx:602` |
| `/compliance-admin/effective-permissions` | `frontend/src/app/routes.tsx:603` |
| `/system-admin/security/access-governance` | `frontend/src/app/routes.tsx:604` |
| `/super-admin/access-governance` | `frontend/src/app/routes.tsx:605` |
| `/security-admin/access-governance` | `frontend/src/app/routes.tsx:606` |
| `/audit-admin/access-governance` | `frontend/src/app/routes.tsx:607` |
| `/compliance-admin/access-governance` | `frontend/src/app/routes.tsx:608` |
| `/company-owner/access-governance` | `frontend/src/app/routes.tsx:609` |
| `/company-owner/custom-roles` | `frontend/src/app/routes.tsx:610` |
| `/company-owner/org-governance` | `frontend/src/app/routes.tsx:611` |
| `/company-admin/access-governance` | `frontend/src/app/routes.tsx:710` |
| `/company-admin/custom-roles` | `frontend/src/app/routes.tsx:711` |
| `/company-admin/org-governance` | `frontend/src/app/routes.tsx:712` |
| `/system-admin/security/company-governance` | `frontend/src/app/routes.tsx:713` |
| `/super-admin/company-governance` | `frontend/src/app/routes.tsx:714` |
| `/security-admin/company-governance` | `frontend/src/app/routes.tsx:715` |
| `/audit-admin/company-governance` | `frontend/src/app/routes.tsx:716` |
| `/compliance-admin/company-governance` | `frontend/src/app/routes.tsx:717` |
| `/system-admin/security/policy-governance` | `frontend/src/app/routes.tsx:718` |
| `/super-admin/policy-governance` | `frontend/src/app/routes.tsx:719` |
| `/security-admin/policy-governance` | `frontend/src/app/routes.tsx:720` |
| `/audit-admin/policy-governance` | `frontend/src/app/routes.tsx:721` |
| `/compliance-admin/policy-governance` | `frontend/src/app/routes.tsx:722` |
| `/system-admin/security/approval-inbox` | `frontend/src/app/routes.tsx:723` |
| `/super-admin/approval-inbox` | `frontend/src/app/routes.tsx:724` |
| `/security-admin/approval-inbox` | `frontend/src/app/routes.tsx:725` |
| `/audit-admin/approval-inbox` | `frontend/src/app/routes.tsx:726` |
| `/compliance-admin/approval-inbox` | `frontend/src/app/routes.tsx:727` |
| `/system-admin/security/distributed-enforcement` | `frontend/src/app/routes.tsx:728` |
| `/system-admin/security/distributed-enforcement/` | `frontend/src/app/routes.tsx:729` |
| `/system-admin/security/domain-adapters` | `frontend/src/app/routes.tsx:730` |
| `/system-admin/security/policy-distribution` | `frontend/src/app/routes.tsx:731` |
| `/system-admin/security/decision-parity` | `frontend/src/app/routes.tsx:732` |
| `/system-admin/security/discrepancies` | `frontend/src/app/routes.tsx:733` |
| `/system-admin/security/phase-08-readiness` | `frontend/src/app/routes.tsx:734` |
| `/security-admin/enforcement` | `frontend/src/app/routes.tsx:735` |
| `/audit-admin/enforcement` | `frontend/src/app/routes.tsx:736` |
| `/compliance-admin/enforcement` | `frontend/src/app/routes.tsx:737` |
| `/system-admin/security/incidents` | `frontend/src/app/routes.tsx:738` |
| `/system-admin/security/incidents/` | `frontend/src/app/routes.tsx:739` |
| `/system-admin/security/encryption` | `frontend/src/app/routes.tsx:740` |
| `/system-admin/security/encryption/` | `frontend/src/app/routes.tsx:741` |
| `/system-admin/security/tenant-isolation` | `frontend/src/app/routes.tsx:742` |
| `/system-admin/security/tenant-isolation/` | `frontend/src/app/routes.tsx:743` |
| `/system-admin/security/supply-chain` | `frontend/src/app/routes.tsx:744` |
| `/system-admin/security/supply-chain/` | `frontend/src/app/routes.tsx:745` |
| `/system-admin/security/audit` | `frontend/src/app/routes.tsx:746` |
| `/system-admin/security/audit/` | `frontend/src/app/routes.tsx:747` |
| `/system-admin/security/privacy` | `frontend/src/app/routes.tsx:748` |
| `/system-admin/security/privacy/` | `frontend/src/app/routes.tsx:749` |
| `/system-admin/compliance` | `frontend/src/app/routes.tsx:750` |
| `/system-admin/compliance/` | `frontend/src/app/routes.tsx:751` |
| `/system-admin/audit-logs` | `frontend/src/app/routes.tsx:752` |
| `/system-admin/audit-logs/` | `frontend/src/app/routes.tsx:753` |
| `/system-admin/audit-logs/:id` | `frontend/src/app/routes.tsx:754` |
| `/system-admin/audit-logs/:id/` | `frontend/src/app/routes.tsx:755` |
| `/system-admin/notifications` | `frontend/src/app/routes.tsx:757` |
| `/system-admin/notifications/` | `frontend/src/app/routes.tsx:758` |
| `/system-admin/notifications/alerts` | `frontend/src/app/routes.tsx:759` |
| `/system-admin/notifications/alerts/` | `frontend/src/app/routes.tsx:760` |
| `/system-admin/notifications/deliveries` | `frontend/src/app/routes.tsx:761` |
| `/system-admin/notifications/deliveries/` | `frontend/src/app/routes.tsx:762` |
| `/system-admin/notifications/broadcast` | `frontend/src/app/routes.tsx:763` |
| `/system-admin/notifications/broadcast/` | `frontend/src/app/routes.tsx:764` |
| `/system-admin/notifications/templates` | `frontend/src/app/routes.tsx:765` |
| `/system-admin/notifications/templates/` | `frontend/src/app/routes.tsx:766` |
| `/system-admin/notifications/channels` | `frontend/src/app/routes.tsx:767` |
| `/system-admin/notifications/channels/` | `frontend/src/app/routes.tsx:768` |
| `/system-admin/notifications/analytics` | `frontend/src/app/routes.tsx:769` |
| `/system-admin/notifications/analytics/` | `frontend/src/app/routes.tsx:770` |
| `/system-admin/support` | `frontend/src/app/routes.tsx:772` |
| `/system-admin/support/` | `frontend/src/app/routes.tsx:773` |
| `/system-admin/support/command-center` | `frontend/src/app/routes.tsx:774` |
| `/system-admin/support/command-center/` | `frontend/src/app/routes.tsx:775` |
| `/system-admin/support/tickets` | `frontend/src/app/routes.tsx:776` |
| `/system-admin/support/tickets/` | `frontend/src/app/routes.tsx:777` |
| `/system-admin/support/triage` | `frontend/src/app/routes.tsx:778` |
| `/system-admin/support/triage/` | `frontend/src/app/routes.tsx:779` |
| `/system-admin/support/escalations` | `frontend/src/app/routes.tsx:780` |
| `/system-admin/support/escalations/` | `frontend/src/app/routes.tsx:781` |
| `/system-admin/support/sla` | `frontend/src/app/routes.tsx:782` |
| `/system-admin/support/sla/` | `frontend/src/app/routes.tsx:783` |
| `/system-admin/support/teams` | `frontend/src/app/routes.tsx:784` |
| `/system-admin/support/teams/` | `frontend/src/app/routes.tsx:785` |
| `/system-admin/support/knowledge` | `frontend/src/app/routes.tsx:786` |
| `/system-admin/support/knowledge/` | `frontend/src/app/routes.tsx:787` |
| `/system-admin/support/copilot` | `frontend/src/app/routes.tsx:788` |
| `/system-admin/support/copilot/` | `frontend/src/app/routes.tsx:789` |
| `/system-admin/support/audit` | `frontend/src/app/routes.tsx:790` |
| `/system-admin/support/audit/` | `frontend/src/app/routes.tsx:791` |
| `/system-admin/features` | `frontend/src/app/routes.tsx:792` |
| `/system-admin/features/` | `frontend/src/app/routes.tsx:793` |
| `/system-admin/features/rollouts` | `frontend/src/app/routes.tsx:794` |
| `/system-admin/features/rollouts/` | `frontend/src/app/routes.tsx:795` |
| `/system-admin/features/targeting` | `frontend/src/app/routes.tsx:796` |
| `/system-admin/features/targeting/` | `frontend/src/app/routes.tsx:797` |
| `/system-admin/features/overrides` | `frontend/src/app/routes.tsx:798` |
| `/system-admin/features/overrides/` | `frontend/src/app/routes.tsx:799` |
| `/system-admin/features/environments` | `frontend/src/app/routes.tsx:800` |
| `/system-admin/features/environments/` | `frontend/src/app/routes.tsx:801` |
| `/system-admin/features/schedules` | `frontend/src/app/routes.tsx:802` |
| `/system-admin/features/schedules/` | `frontend/src/app/routes.tsx:803` |
| `/system-admin/features/dependencies` | `frontend/src/app/routes.tsx:804` |
| `/system-admin/features/dependencies/` | `frontend/src/app/routes.tsx:805` |
| `/system-admin/features/evaluator` | `frontend/src/app/routes.tsx:806` |
| `/system-admin/features/evaluator/` | `frontend/src/app/routes.tsx:807` |
| `/system-admin/features/audit` | `frontend/src/app/routes.tsx:808` |
| `/system-admin/features/audit/` | `frontend/src/app/routes.tsx:809` |
| `/system-admin/features/analytics` | `frontend/src/app/routes.tsx:810` |
| `/system-admin/features/analytics/` | `frontend/src/app/routes.tsx:811` |
| `/system-admin/automations` | `frontend/src/app/routes.tsx:812` |
| `/system-admin/automations/` | `frontend/src/app/routes.tsx:813` |
| `/system-admin/automations/builder` | `frontend/src/app/routes.tsx:814` |
| `/system-admin/automations/builder/` | `frontend/src/app/routes.tsx:815` |
| `/system-admin/automations/executions` | `frontend/src/app/routes.tsx:816` |
| `/system-admin/automations/executions/` | `frontend/src/app/routes.tsx:817` |
| `/system-admin/automations/sandbox` | `frontend/src/app/routes.tsx:818` |
| `/system-admin/automations/sandbox/` | `frontend/src/app/routes.tsx:819` |
| `/system-admin/automations/emergency` | `frontend/src/app/routes.tsx:820` |
| `/system-admin/automations/emergency/` | `frontend/src/app/routes.tsx:821` |
| `/system-admin/automations/catalog` | `frontend/src/app/routes.tsx:822` |
| `/system-admin/automations/catalog/` | `frontend/src/app/routes.tsx:823` |
| `/system-admin/automations/investigations` | `frontend/src/app/routes.tsx:824` |
| `/system-admin/automations/investigations/` | `frontend/src/app/routes.tsx:825` |
| `/system-admin/automations/audit` | `frontend/src/app/routes.tsx:826` |
| `/system-admin/automations/audit/` | `frontend/src/app/routes.tsx:827` |
| `/system-admin/diagnostics` | `frontend/src/app/routes.tsx:828` |
| `/system-admin/diagnostics/` | `frontend/src/app/routes.tsx:829` |
| `/system-admin/cache` | `frontend/src/app/routes.tsx:830` |
| `/system-admin/cache/` | `frontend/src/app/routes.tsx:831` |
| `/system-admin/messaging` | `frontend/src/app/routes.tsx:832` |
| `/system-admin/messaging/` | `frontend/src/app/routes.tsx:833` |
| `/system-admin/cluster` | `frontend/src/app/routes.tsx:834` |
| `/system-admin/cluster/` | `frontend/src/app/routes.tsx:835` |
| `/system-admin/queues` | `frontend/src/app/routes.tsx:836` |
| `/system-admin/queues/` | `frontend/src/app/routes.tsx:837` |
| `/system-admin/runbooks` | `frontend/src/app/routes.tsx:838` |
| `/system-admin/runbooks/` | `frontend/src/app/routes.tsx:839` |
| `/app/system-admin` | `frontend/src/app/routes.tsx:840` |
| `/app/system-admin/` | `frontend/src/app/routes.tsx:841` |
| `/app/system-admin/profile` | `frontend/src/app/routes.tsx:842` |
| `/app/system-admin/profile/` | `frontend/src/app/routes.tsx:843` |
| `/app/system-admin/users` | `frontend/src/app/routes.tsx:844` |
| `/app/system-admin/users/` | `frontend/src/app/routes.tsx:845` |
| `/app/system-admin/users/:id` | `frontend/src/app/routes.tsx:846` |
| `/app/system-admin/users/:id/` | `frontend/src/app/routes.tsx:847` |
| `/app/system-admin/companies` | `frontend/src/app/routes.tsx:848` |
| `/app/system-admin/companies/` | `frontend/src/app/routes.tsx:849` |
| `/app/system-admin/companies/:id` | `frontend/src/app/routes.tsx:850` |
| `/app/system-admin/companies/:id/` | `frontend/src/app/routes.tsx:851` |
| `/app/system-admin/verification` | `frontend/src/app/routes.tsx:852` |
| `/app/system-admin/verification/` | `frontend/src/app/routes.tsx:853` |
| `/app/system-admin/verification/:companyId` | `frontend/src/app/routes.tsx:854` |
| `/app/system-admin/verification/:companyId/` | `frontend/src/app/routes.tsx:855` |
| `/app/system-admin/jobs` | `frontend/src/app/routes.tsx:856` |
| `/app/system-admin/jobs/` | `frontend/src/app/routes.tsx:857` |
| `/app/system-admin/jobs/:id` | `frontend/src/app/routes.tsx:858` |
| `/app/system-admin/jobs/:id/` | `frontend/src/app/routes.tsx:859` |
| `/app/system-admin/subscriptions` | `frontend/src/app/routes.tsx:860` |
| `/app/system-admin/subscriptions/` | `frontend/src/app/routes.tsx:861` |
| `/app/system-admin/subscriptions/plans` | `frontend/src/app/routes.tsx:862` |
| `/app/system-admin/subscriptions/plans/` | `frontend/src/app/routes.tsx:863` |
| `/app/system-admin/subscriptions/plan-builder` | `frontend/src/app/routes.tsx:864` |
| `/app/system-admin/subscriptions/plan-builder/` | `frontend/src/app/routes.tsx:865` |
| `/app/system-admin/subscriptions/plans/create` | `frontend/src/app/routes.tsx:866` |
| `/app/system-admin/subscriptions/plans/create/` | `frontend/src/app/routes.tsx:867` |
| `/app/system-admin/subscriptions/catalog` | `frontend/src/app/routes.tsx:868` |
| `/app/system-admin/subscriptions/catalog/` | `frontend/src/app/routes.tsx:869` |
| `/app/system-admin/subscriptions/overrides` | `frontend/src/app/routes.tsx:870` |
| `/app/system-admin/subscriptions/overrides/` | `frontend/src/app/routes.tsx:871` |
| `/app/system-admin/subscriptions/quotas` | `frontend/src/app/routes.tsx:872` |
| `/app/system-admin/subscriptions/quotas/` | `frontend/src/app/routes.tsx:873` |
| `/app/system-admin/billing` | `frontend/src/app/routes.tsx:874` |
| `/app/system-admin/billing/` | `frontend/src/app/routes.tsx:875` |
| `/app/system-admin/billing/overview` | `frontend/src/app/routes.tsx:876` |
| `/app/system-admin/billing/overview/` | `frontend/src/app/routes.tsx:877` |
| `/app/system-admin/billing/invoices` | `frontend/src/app/routes.tsx:878` |
| `/app/system-admin/billing/invoices/` | `frontend/src/app/routes.tsx:879` |
| `/app/system-admin/billing/transactions` | `frontend/src/app/routes.tsx:880` |
| `/app/system-admin/billing/transactions/` | `frontend/src/app/routes.tsx:881` |
| `/app/system-admin/billing/gateways` | `frontend/src/app/routes.tsx:882` |
| `/app/system-admin/billing/gateways/` | `frontend/src/app/routes.tsx:883` |
| `/app/system-admin/billing/dunning` | `frontend/src/app/routes.tsx:884` |
| `/app/system-admin/billing/dunning/` | `frontend/src/app/routes.tsx:885` |
| `/app/system-admin/billing/coupons` | `frontend/src/app/routes.tsx:886` |
| `/app/system-admin/billing/coupons/` | `frontend/src/app/routes.tsx:887` |
| `/app/system-admin/billing/settings` | `frontend/src/app/routes.tsx:888` |
| `/app/system-admin/billing/settings/` | `frontend/src/app/routes.tsx:889` |
| `/app/system-admin/billing/notifications` | `frontend/src/app/routes.tsx:890` |
| `/app/system-admin/billing/notifications/` | `frontend/src/app/routes.tsx:891` |
| `/app/system-admin/billing/reconciliation` | `frontend/src/app/routes.tsx:892` |
| `/app/system-admin/billing/reconciliation/` | `frontend/src/app/routes.tsx:893` |
| `/app/system-admin/billings` | `frontend/src/app/routes.tsx:894` |
| `/app/system-admin/billings/` | `frontend/src/app/routes.tsx:895` |
| `/app/system-admin/referrals` | `frontend/src/app/routes.tsx:896` |
| `/app/system-admin/referrals/` | `frontend/src/app/routes.tsx:897` |
| `/app/system-admin/referrals/analytics` | `frontend/src/app/routes.tsx:898` |
| `/app/system-admin/referrals/analytics/` | `frontend/src/app/routes.tsx:899` |
| `/app/system-admin/referrals/policies` | `frontend/src/app/routes.tsx:900` |
| `/app/system-admin/referrals/policies/` | `frontend/src/app/routes.tsx:901` |
| `/app/system-admin/referrals/investigations` | `frontend/src/app/routes.tsx:902` |
| `/app/system-admin/referrals/investigations/` | `frontend/src/app/routes.tsx:903` |
| `/app/system-admin/referrals/killswitch` | `frontend/src/app/routes.tsx:904` |
| `/app/system-admin/referrals/killswitch/` | `frontend/src/app/routes.tsx:905` |
| `/app/system-admin/referrals/kill-switch` | `frontend/src/app/routes.tsx:906` |
| `/app/system-admin/referrals/kill-switch/` | `frontend/src/app/routes.tsx:907` |
| `/app/system-admin/referrals/financial` | `frontend/src/app/routes.tsx:908` |
| `/app/system-admin/referrals/financial/` | `frontend/src/app/routes.tsx:909` |
| `/app/system-admin/referrals/disputes` | `frontend/src/app/routes.tsx:910` |
| `/app/system-admin/referrals/disputes/` | `frontend/src/app/routes.tsx:911` |
| `/app/system-admin/referrals/audit` | `frontend/src/app/routes.tsx:912` |
| `/app/system-admin/referrals/audit/` | `frontend/src/app/routes.tsx:913` |
| `/app/system-admin/referrals/dual-control` | `frontend/src/app/routes.tsx:914` |
| `/app/system-admin/referrals/dual-control/` | `frontend/src/app/routes.tsx:915` |
| `/app/system-admin/referrals/outbox` | `frontend/src/app/routes.tsx:916` |
| `/app/system-admin/referrals/outbox/` | `frontend/src/app/routes.tsx:917` |
| `/app/system-admin/referrals/workers` | `frontend/src/app/routes.tsx:918` |
| `/app/system-admin/referrals/workers/` | `frontend/src/app/routes.tsx:919` |
| `/app/system-admin/integrations` | `frontend/src/app/routes.tsx:921` |
| `/app/system-admin/integrations/` | `frontend/src/app/routes.tsx:922` |
| `/app/system-admin/integrations/catalog` | `frontend/src/app/routes.tsx:923` |
| `/app/system-admin/integrations/catalog/` | `frontend/src/app/routes.tsx:924` |
| `/app/system-admin/integrations/webhooks` | `frontend/src/app/routes.tsx:925` |
| `/app/system-admin/integrations/webhooks/` | `frontend/src/app/routes.tsx:926` |
| `/app/system-admin/integrations/health` | `frontend/src/app/routes.tsx:927` |
| `/app/system-admin/integrations/health/` | `frontend/src/app/routes.tsx:928` |
| `/app/system-admin/integrations/logs` | `frontend/src/app/routes.tsx:929` |
| `/app/system-admin/integrations/logs/` | `frontend/src/app/routes.tsx:930` |
| `/app/system-admin/integrations/governance` | `frontend/src/app/routes.tsx:931` |
| `/app/system-admin/integrations/governance/` | `frontend/src/app/routes.tsx:932` |
| `/app/system-admin/integrations/environments` | `frontend/src/app/routes.tsx:933` |
| `/app/system-admin/integrations/environments/` | `frontend/src/app/routes.tsx:934` |
| `/app/system-admin/integrations/alerts` | `frontend/src/app/routes.tsx:935` |
| `/app/system-admin/integrations/alerts/` | `frontend/src/app/routes.tsx:936` |
| `/app/system-admin/integrations/analytics` | `frontend/src/app/routes.tsx:937` |
| `/app/system-admin/integrations/analytics/` | `frontend/src/app/routes.tsx:938` |
| `/app/system-admin/integrations/readiness` | `frontend/src/app/routes.tsx:939` |
| `/app/system-admin/integrations/readiness/` | `frontend/src/app/routes.tsx:940` |
| `/app/system-admin/integrations/docs` | `frontend/src/app/routes.tsx:941` |
| `/app/system-admin/integrations/docs/` | `frontend/src/app/routes.tsx:942` |
| `/app/system-admin/security` | `frontend/src/app/routes.tsx:943` |
| `/app/system-admin/security/` | `frontend/src/app/routes.tsx:944` |
| `/app/system-admin/security/posture` | `frontend/src/app/routes.tsx:945` |
| `/app/system-admin/security/posture/` | `frontend/src/app/routes.tsx:946` |
| `/app/system-admin/security/iam` | `frontend/src/app/routes.tsx:947` |
| `/app/system-admin/security/iam/` | `frontend/src/app/routes.tsx:948` |
| `/app/system-admin/security/permissions` | `frontend/src/app/routes.tsx:949` |
| `/app/system-admin/security/role-permissions` | `frontend/src/app/routes.tsx:950` |
| `/app/system-admin/security/access-assignments` | `frontend/src/app/routes.tsx:951` |
| `/app/system-admin/security/temporal-access` | `frontend/src/app/routes.tsx:952` |
| `/app/system-admin/security/privileged-access` | `frontend/src/app/routes.tsx:953` |
| `/app/system-admin/security/sod-governance` | `frontend/src/app/routes.tsx:954` |
| `/app/system-admin/security/jml-lifecycle` | `frontend/src/app/routes.tsx:955` |
| `/app/system-admin/security/access-certification` | `frontend/src/app/routes.tsx:956` |
| `/app/system-admin/security/access-risk` | `frontend/src/app/routes.tsx:957` |
| `/app/system-admin/security/compliance-governance` | `frontend/src/app/routes.tsx:958` |
| `/app/system-admin/security/remediation-governance` | `frontend/src/app/routes.tsx:959` |
| `/app/system-admin/security/iam-command-center` | `frontend/src/app/routes.tsx:960` |
| `/app/system-admin/security/role-management` | `frontend/src/app/routes.tsx:961` |
| `/app/system-admin/security/permission-catalog` | `frontend/src/app/routes.tsx:962` |
| `/app/system-admin/security/role-hierarchy` | `frontend/src/app/routes.tsx:963` |
| `/app/system-admin/security/role-permission-matrix` | `frontend/src/app/routes.tsx:964` |
| `/app/system-admin/security/identity-explorer` | `frontend/src/app/routes.tsx:965` |
| `/app/system-admin/security/effective-permissions` | `frontend/src/app/routes.tsx:966` |
| `/app/system-admin/security/access-governance` | `frontend/src/app/routes.tsx:967` |
| `/app/system-admin/security/company-governance` | `frontend/src/app/routes.tsx:968` |
| `/app/system-admin/security/policy-governance` | `frontend/src/app/routes.tsx:969` |
| `/app/system-admin/security/approval-inbox` | `frontend/src/app/routes.tsx:970` |
| `/app/system-admin/security/role-registry` | `frontend/src/app/routes.tsx:971` |
| `/app/system-admin/security/administrative-roles` | `frontend/src/app/routes.tsx:972` |
| `/app/system-admin/security/tenant-roles` | `frontend/src/app/routes.tsx:973` |
| `/app/system-admin/security/domain-roles` | `frontend/src/app/routes.tsx:974` |
| `/app/system-admin/security/custom-roles` | `frontend/src/app/routes.tsx:975` |
| `/app/system-admin/security/distributed-enforcement` | `frontend/src/app/routes.tsx:976` |
| `/app/system-admin/security/incidents` | `frontend/src/app/routes.tsx:977` |
| `/app/system-admin/security/incidents/` | `frontend/src/app/routes.tsx:978` |
| `/app/system-admin/security/encryption` | `frontend/src/app/routes.tsx:979` |
| `/app/system-admin/security/encryption/` | `frontend/src/app/routes.tsx:980` |
| `/app/system-admin/security/tenant-isolation` | `frontend/src/app/routes.tsx:981` |
| `/app/system-admin/security/tenant-isolation/` | `frontend/src/app/routes.tsx:982` |
| `/app/system-admin/security/supply-chain` | `frontend/src/app/routes.tsx:983` |
| `/app/system-admin/security/supply-chain/` | `frontend/src/app/routes.tsx:984` |
| `/app/system-admin/security/audit` | `frontend/src/app/routes.tsx:985` |
| `/app/system-admin/security/audit/` | `frontend/src/app/routes.tsx:986` |
| `/app/system-admin/security/privacy` | `frontend/src/app/routes.tsx:987` |
| `/app/system-admin/security/privacy/` | `frontend/src/app/routes.tsx:988` |
| `/app/system-admin/audit-logs` | `frontend/src/app/routes.tsx:989` |
| `/app/system-admin/audit-logs/` | `frontend/src/app/routes.tsx:990` |
| `/app/system-admin/audit-logs/:id` | `frontend/src/app/routes.tsx:991` |
| `/app/system-admin/audit-logs/:id/` | `frontend/src/app/routes.tsx:992` |
| `/app/system-admin/features` | `frontend/src/app/routes.tsx:993` |
| `/app/system-admin/features/` | `frontend/src/app/routes.tsx:994` |
| `/app/system-admin/features/rollouts` | `frontend/src/app/routes.tsx:995` |
| `/app/system-admin/features/rollouts/` | `frontend/src/app/routes.tsx:996` |
| `/app/system-admin/features/targeting` | `frontend/src/app/routes.tsx:997` |
| `/app/system-admin/features/targeting/` | `frontend/src/app/routes.tsx:998` |
| `/app/system-admin/features/overrides` | `frontend/src/app/routes.tsx:999` |
| `/app/system-admin/features/overrides/` | `frontend/src/app/routes.tsx:1000` |
| `/app/system-admin/features/environments` | `frontend/src/app/routes.tsx:1001` |
| `/app/system-admin/features/environments/` | `frontend/src/app/routes.tsx:1002` |
| `/app/system-admin/features/schedules` | `frontend/src/app/routes.tsx:1003` |
| `/app/system-admin/features/schedules/` | `frontend/src/app/routes.tsx:1004` |
| `/app/system-admin/features/dependencies` | `frontend/src/app/routes.tsx:1005` |
| `/app/system-admin/features/dependencies/` | `frontend/src/app/routes.tsx:1006` |
| `/app/system-admin/features/evaluator` | `frontend/src/app/routes.tsx:1007` |
| `/app/system-admin/features/evaluator/` | `frontend/src/app/routes.tsx:1008` |
| `/app/system-admin/features/audit` | `frontend/src/app/routes.tsx:1009` |
| `/app/system-admin/features/audit/` | `frontend/src/app/routes.tsx:1010` |
| `/app/system-admin/features/analytics` | `frontend/src/app/routes.tsx:1011` |
| `/app/system-admin/features/analytics/` | `frontend/src/app/routes.tsx:1012` |
| `/app/system-admin/automations` | `frontend/src/app/routes.tsx:1013` |
| `/app/system-admin/automations/` | `frontend/src/app/routes.tsx:1014` |
| `/app/system-admin/automations/builder` | `frontend/src/app/routes.tsx:1015` |
| `/app/system-admin/automations/builder/` | `frontend/src/app/routes.tsx:1016` |
| `/app/system-admin/automations/executions` | `frontend/src/app/routes.tsx:1017` |
| `/app/system-admin/automations/executions/` | `frontend/src/app/routes.tsx:1018` |
| `/app/system-admin/automations/sandbox` | `frontend/src/app/routes.tsx:1019` |
| `/app/system-admin/automations/sandbox/` | `frontend/src/app/routes.tsx:1020` |
| `/app/system-admin/automations/emergency` | `frontend/src/app/routes.tsx:1021` |
| `/app/system-admin/automations/emergency/` | `frontend/src/app/routes.tsx:1022` |
| `/app/system-admin/automations/catalog` | `frontend/src/app/routes.tsx:1023` |
| `/app/system-admin/automations/catalog/` | `frontend/src/app/routes.tsx:1024` |
| `/app/system-admin/automations/investigations` | `frontend/src/app/routes.tsx:1025` |
| `/app/system-admin/automations/investigations/` | `frontend/src/app/routes.tsx:1026` |
| `/app/system-admin/automations/audit` | `frontend/src/app/routes.tsx:1027` |
| `/app/system-admin/automations/audit/` | `frontend/src/app/routes.tsx:1028` |
| `/app/system-admin/diagnostics` | `frontend/src/app/routes.tsx:1029` |
| `/app/system-admin/diagnostics/` | `frontend/src/app/routes.tsx:1030` |
| `/app/system-admin/cache` | `frontend/src/app/routes.tsx:1031` |
| `/app/system-admin/cache/` | `frontend/src/app/routes.tsx:1032` |
| `/app/system-admin/messaging` | `frontend/src/app/routes.tsx:1033` |
| `/app/system-admin/messaging/` | `frontend/src/app/routes.tsx:1034` |
| `/app/system-admin/cluster` | `frontend/src/app/routes.tsx:1035` |
| `/app/system-admin/cluster/` | `frontend/src/app/routes.tsx:1036` |
| `/app/system-admin/queues` | `frontend/src/app/routes.tsx:1037` |
| `/app/system-admin/queues/` | `frontend/src/app/routes.tsx:1038` |
| `/app/system-admin/runbooks` | `frontend/src/app/routes.tsx:1039` |
| `/app/system-admin/runbooks/` | `frontend/src/app/routes.tsx:1040` |
| `/app/system-admin/notifications` | `frontend/src/app/routes.tsx:1042` |
| `/app/system-admin/notifications/` | `frontend/src/app/routes.tsx:1043` |
| `/app/system-admin/notifications/alerts` | `frontend/src/app/routes.tsx:1044` |
| `/app/system-admin/notifications/alerts/` | `frontend/src/app/routes.tsx:1045` |
| `/app/system-admin/notifications/deliveries` | `frontend/src/app/routes.tsx:1046` |
| `/app/system-admin/notifications/deliveries/` | `frontend/src/app/routes.tsx:1047` |
| `/app/system-admin/notifications/broadcast` | `frontend/src/app/routes.tsx:1048` |
| `/app/system-admin/notifications/broadcast/` | `frontend/src/app/routes.tsx:1049` |
| `/app/system-admin/notifications/templates` | `frontend/src/app/routes.tsx:1050` |
| `/app/system-admin/notifications/templates/` | `frontend/src/app/routes.tsx:1051` |
| `/app/system-admin/notifications/channels` | `frontend/src/app/routes.tsx:1052` |
| `/app/system-admin/notifications/channels/` | `frontend/src/app/routes.tsx:1053` |
| `/app/system-admin/notifications/analytics` | `frontend/src/app/routes.tsx:1054` |
| `/app/system-admin/notifications/analytics/` | `frontend/src/app/routes.tsx:1055` |
| `/app/system-admin/support` | `frontend/src/app/routes.tsx:1057` |
| `/app/system-admin/support/` | `frontend/src/app/routes.tsx:1058` |
| `/app/system-admin/support/command-center` | `frontend/src/app/routes.tsx:1059` |
| `/app/system-admin/support/command-center/` | `frontend/src/app/routes.tsx:1060` |
| `/app/system-admin/support/tickets` | `frontend/src/app/routes.tsx:1061` |
| `/app/system-admin/support/tickets/` | `frontend/src/app/routes.tsx:1062` |
| `/app/system-admin/support/triage` | `frontend/src/app/routes.tsx:1063` |
| `/app/system-admin/support/triage/` | `frontend/src/app/routes.tsx:1064` |
| `/app/system-admin/support/escalations` | `frontend/src/app/routes.tsx:1065` |
| `/app/system-admin/support/escalations/` | `frontend/src/app/routes.tsx:1066` |
| `/app/system-admin/support/sla` | `frontend/src/app/routes.tsx:1067` |
| `/app/system-admin/support/sla/` | `frontend/src/app/routes.tsx:1068` |
| `/app/system-admin/support/teams` | `frontend/src/app/routes.tsx:1069` |
| `/app/system-admin/support/teams/` | `frontend/src/app/routes.tsx:1070` |
| `/app/system-admin/support/knowledge` | `frontend/src/app/routes.tsx:1071` |
| `/app/system-admin/support/knowledge/` | `frontend/src/app/routes.tsx:1072` |
| `/app/system-admin/support/copilot` | `frontend/src/app/routes.tsx:1073` |
| `/app/system-admin/support/copilot/` | `frontend/src/app/routes.tsx:1074` |
| `/app/system-admin/support/audit` | `frontend/src/app/routes.tsx:1075` |
| `/app/system-admin/support/audit/` | `frontend/src/app/routes.tsx:1076` |
| `/security-admin` | `frontend/src/app/routes.tsx:1078` |
| `/security-admin/` | `frontend/src/app/routes.tsx:1079` |
| `/app/security-admin` | `frontend/src/app/routes.tsx:1080` |
| `/app/security-admin/` | `frontend/src/app/routes.tsx:1081` |
| `/compliance-admin` | `frontend/src/app/routes.tsx:1083` |
| `/compliance-admin/` | `frontend/src/app/routes.tsx:1084` |
| `/app/compliance-admin` | `frontend/src/app/routes.tsx:1085` |
| `/app/compliance-admin/` | `frontend/src/app/routes.tsx:1086` |
| `/audit-admin` | `frontend/src/app/routes.tsx:1088` |
| `/audit-admin/` | `frontend/src/app/routes.tsx:1089` |
| `/app/audit-admin` | `frontend/src/app/routes.tsx:1090` |
| `/app/audit-admin/` | `frontend/src/app/routes.tsx:1091` |
| `/finance-admin` | `frontend/src/app/routes.tsx:1093` |
| `/finance-admin/` | `frontend/src/app/routes.tsx:1094` |
| `/app/finance-admin` | `frontend/src/app/routes.tsx:1095` |
| `/app/finance-admin/` | `frontend/src/app/routes.tsx:1096` |
| `/billing-admin` | `frontend/src/app/routes.tsx:1099` |
| `/billing-admin/` | `frontend/src/app/routes.tsx:1100` |
| `/app/billing-admin` | `frontend/src/app/routes.tsx:1101` |
| `/app/billing-admin/` | `frontend/src/app/routes.tsx:1102` |
| `/billing-operations` | `frontend/src/app/routes.tsx:1104` |
| `/billing-operations/` | `frontend/src/app/routes.tsx:1105` |
| `/app/billing-operations` | `frontend/src/app/routes.tsx:1106` |
| `/app/billing-operations/` | `frontend/src/app/routes.tsx:1107` |
| `/refund-disputes` | `frontend/src/app/routes.tsx:1109` |
| `/refund-disputes/` | `frontend/src/app/routes.tsx:1110` |
| `/app/refund-disputes` | `frontend/src/app/routes.tsx:1111` |
| `/app/refund-disputes/` | `frontend/src/app/routes.tsx:1112` |
| `/revenue-tax` | `frontend/src/app/routes.tsx:1114` |
| `/revenue-tax/` | `frontend/src/app/routes.tsx:1115` |
| `/app/revenue-tax` | `frontend/src/app/routes.tsx:1116` |
| `/app/revenue-tax/` | `frontend/src/app/routes.tsx:1117` |
| `/credits-entitlement` | `frontend/src/app/routes.tsx:1119` |
| `/credits-entitlement/` | `frontend/src/app/routes.tsx:1120` |
| `/app/credits-entitlement` | `frontend/src/app/routes.tsx:1121` |
| `/app/credits-entitlement/` | `frontend/src/app/routes.tsx:1122` |
| `/400` | `frontend/src/app/routes.tsx:1125` |
| `/400/` | `frontend/src/app/routes.tsx:1126` |
| `/400.html` | `frontend/src/app/routes.tsx:1127` |
| `/error/400` | `frontend/src/app/routes.tsx:1128` |
| `/401` | `frontend/src/app/routes.tsx:1130` |
| `/401/` | `frontend/src/app/routes.tsx:1131` |
| `/401.html` | `frontend/src/app/routes.tsx:1132` |
| `/error/401` | `frontend/src/app/routes.tsx:1133` |
| `/unauthorized` | `frontend/src/app/routes.tsx:1134` |
| `/403` | `frontend/src/app/routes.tsx:1136` |
| `/403/` | `frontend/src/app/routes.tsx:1137` |
| `/403.html` | `frontend/src/app/routes.tsx:1138` |
| `/error/403` | `frontend/src/app/routes.tsx:1139` |
| `/forbidden` | `frontend/src/app/routes.tsx:1140` |
| `/404` | `frontend/src/app/routes.tsx:1142` |
| `/404/` | `frontend/src/app/routes.tsx:1143` |
| `/404.html` | `frontend/src/app/routes.tsx:1144` |
| `/error/404` | `frontend/src/app/routes.tsx:1145` |
| `/429` | `frontend/src/app/routes.tsx:1147` |
| `/429/` | `frontend/src/app/routes.tsx:1148` |
| `/429.html` | `frontend/src/app/routes.tsx:1149` |
| `/error/429` | `frontend/src/app/routes.tsx:1150` |
| `/500` | `frontend/src/app/routes.tsx:1152` |
| `/500/` | `frontend/src/app/routes.tsx:1153` |
| `/500.html` | `frontend/src/app/routes.tsx:1154` |
| `/error/500` | `frontend/src/app/routes.tsx:1155` |
| `/503` | `frontend/src/app/routes.tsx:1157` |
| `/503/` | `frontend/src/app/routes.tsx:1158` |
| `/503.html` | `frontend/src/app/routes.tsx:1159` |
| `/error/503` | `frontend/src/app/routes.tsx:1160` |
| `/error` | `frontend/src/app/routes.tsx:1162` |
| `/error/` | `frontend/src/app/routes.tsx:1163` |
| `*` | `frontend/src/app/routes.tsx:1166` |

## Appendix G. Deployment and CI configuration inventory

Presence does not prove a profile or workflow is active in a specific environment.

| Category | File |
|---|---|
| CI/release | `.github/workflows/ci-cd.yml:1` |
| CI/release | `.github/workflows/microservices-ci.yml:1` |
| CI/release | `.github/workflows/microservices-release.yml:1` |
| CI/release | `.github/workflows/postgres-verification.yml:1` |
| Deployment | `deploy/egress/envoy.yaml:1` |
| Deployment | `deploy/egress/k8s-network-policy.yaml:1` |
| Deployment | `deploy/egress/smokescreen.config.yaml:1` |
| Deployment | `deploy/k8s/00-namespace.yaml:1` |
| Deployment | `deploy/k8s/01-serviceaccount-rbac.yaml:1` |
| Deployment | `deploy/k8s/02-configmap.yaml:1` |
| Deployment | `deploy/k8s/03-secret-template.yaml:1` |
| Deployment | `deploy/k8s/04-backend-deployment.yaml:1` |
| Deployment | `deploy/k8s/04-frontend-deployment.yaml:1` |
| Deployment | `deploy/k8s/05-backend-service.yaml:1` |
| Deployment | `deploy/k8s/05-frontend-service.yaml:1` |
| Deployment | `deploy/k8s/06-backend-hpa.yaml:1` |
| Deployment | `deploy/k8s/07-backend-pdb.yaml:1` |
| Deployment | `deploy/k8s/08-network-policy.yaml:1` |
| Deployment | `deploy/k8s/09-ingress.yaml:1` |
| Deployment | `deploy/k8s/10-migration-job.yaml:1` |
| Deployment | `deploy/k8s/11-backup-cronjob.yaml:1` |
| Deployment | `deploy/k8s/kustomization.yaml:1` |
| Deployment | `deploy/k8s/services/notification/01-notification-deployment.yaml:1` |
| Deployment | `deploy/k8s/services/notification/02-notification-hpa.yaml:1` |
| Deployment | `deploy/k8s/services/notification/03-notification-keda-scaledobject.yaml:1` |
| Compose | `docker-compose.microservices.yml:1` |
| Compose | `docker-compose.yml:1` |
| Service profile | `services/hyrrapp-applications-service/src/main/resources/application.yaml:1` |
| Service profile | `services/hyrrapp-billing-service/src/main/resources/application.yaml:1` |
| Service profile | `services/hyrrapp-billing-service/src/main/resources/application-prod.yaml:1` |
| Service profile | `services/hyrrapp-company-service/src/main/resources/application.yaml:1` |
| Service profile | `services/hyrrapp-company-service/src/main/resources/application-test.yaml:1` |
| Service profile | `services/hyrrapp-gateway/src/main/resources/application.yaml:1` |
| Service profile | `services/hyrrapp-gateway/src/main/resources/application-prod.yaml:1` |
| Service profile | `services/hyrrapp-governance-service/src/main/resources/application.yaml:1` |
| Service profile | `services/hyrrapp-identity-service/src/main/resources/application.yaml:1` |
| Service profile | `services/hyrrapp-interview-service/src/main/resources/application.yaml:1` |
| Service profile | `services/hyrrapp-interview-service/src/main/resources/application-test.yaml:1` |
| Service profile | `services/hyrrapp-jobs-service/src/main/resources/application.yaml:1` |
| Service profile | `services/hyrrapp-messaging-service/src/main/resources/application.yaml:1` |
| Service profile | `services/hyrrapp-messaging-service/src/main/resources/application-test.yaml:1` |
| Service profile | `services/hyrrapp-notification-service/src/main/resources/application.yaml:1` |
| Service profile | `services/hyrrapp-notification-service/src/main/resources/application-prod.yaml:1` |
| Service profile | `services/hyrrapp-notification-service/src/main/resources/application-test.yaml:1` |
| Service profile | `services/hyrrapp-profile-service/src/main/resources/application.yaml:1` |
| Service profile | `services/hyrrapp-recommendation-service/src/main/resources/application.yaml:1` |
| Service profile | `services/hyrrapp-search-service/src/main/resources/application.yaml:1` |
| Service profile | `services/hyrrapp-social-service/src/main/resources/application.yaml:1` |
| Service profile | `services/hyrrapp-social-service/src/main/resources/application-test.yaml:1` |
| Service profile | `services/templates/microservice-template/src/main/resources/application.yaml:1` |
| Service profile | `services/templates/microservice-template/src/main/resources/application-prod.yaml:1` |
| Service profile | `services/templates/microservice-template/src/main/resources/application-test.yaml:1` |
| Core profile | `src/main/resources/application.yaml:1` |
| Core profile | `src/main/resources/application-dev.yaml:1` |
| Core profile | `src/main/resources/application-prod.yaml:1` |
| Core profile | `src/main/resources/application-staging.yaml:1` |
