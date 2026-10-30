# Module 01: Service & Domain Inventory Baseline

This document catalogs every service, application, and business domain in the HirrApp repository. It identifies whether a domain exists as an extracted standalone microservice, a shared library, or an embedded module inside the monolithic kernel.

---

## 1. Inventory Summary

| Classification | Count | Description |
|:---|:---:|:---|
| **Standalone Extracted Microservices** | 14 | Independently buildable Spring Boot applications in `services/*` |
| **Edge Ingress Gateway** | 1 | Stateless reverse proxy in `services/hyrrapp-gateway` |
| **Shared Technical Libraries** | 1 | Zero-persistence contracts and communication library in `services/hyrrapp-common` |
| **Monolithic Kernel** | 1 | Root Spring Boot application (`target/hyrrapp.jar`) containing all 32 domain modules |
| **Embedded Business Modules** | 32 | Domain packages in `src/main/java/com/hyrrapp/modules/*` |

---

## 2. Complete Service & Domain Inventory Table

| Service / Domain Name | Current Implementation Path | Application Entry Point | Maven Project | Main Responsibilities | Public & Internal APIs | Data Owned (Tables) | Direct Dependencies | External Integrations | Tests | Build Status | Independent Deployment Status | Evidence (Code / Test) | Architectural Risks |
|:---|:---|:---|:---|:---|:---|:---|:---|:---|:---|:---|:---|:---|:---|
| **HirrApp Edge API Gateway** | `services/hyrrapp-gateway` | `com.hyrrapp.gateway.GatewayServiceApplication` | `hyrrapp-gateway` (`services/pom.xml`) | Ingress reverse proxy, route dispatching, hop-by-hop header stripping, `/internal/**` route blocking, circuit breaking | Public ingress port 8080 (`/api/v1/**`, `/api/**`) | **None** (Stateless) | Downstream HTTP services (ports 8081, 8082, 8083) | Upstream HTTP clients, webhooks | `GatewayServiceIntegrationTest` (78 tests) | **SUCCESS** | **VERIFIED** | `services/hyrrapp-gateway/pom.xml`, `GatewayRouteRegistry.java` | Single point of ingress failure; downstream circuit breaker fallbacks required. |
| **HirrApp Common Library** | `services/hyrrapp-common` | N/A (Shared JAR) | `hyrrapp-common` (`services/pom.xml`) | REST envelopes (`ApiResponse`, `ErrorResponse`), HMAC request signer, tenant context, error normalization | N/A | **None** (Stateless) | None (Foundational) | None | `CommonContractsAndCommunicationTest` (81 tests) | **SUCCESS** | **N/A** (Library) | `services/hyrrapp-common/pom.xml`, `InternalHmacSigner.java` | Risk of accidental domain coupling if business entities leak into common library. |
| **HirrApp Notification Service** | `services/hyrrapp-notification-service` | `com.hyrrapp.notification.NotificationServiceApplication` | `hyrrapp-notification-service` (`services/pom.xml`) | Async notification dispatch, multi-channel templates, delivery logging, webhooks | `/api/v1/notifications/**`, `/internal/v1/notifications/**` | `notification_events`, `webhook_deliveries` | `hyrrapp-common` | SMTP (Gmail), Twilio SMS, Webhooks | `NotificationServiceIntegrationTest` (29 tests) | **SUCCESS** | **VERIFIED** (Port 8082) | `services/hyrrapp-notification-service/pom.xml` | Asynchronous delivery requires durable Kafka broker for enterprise replay. |
| **HirrApp Billing & Subscriptions Service** | `services/hyrrapp-billing-service` | `com.hyrrapp.billing.BillingServiceApplication` | `hyrrapp-billing-service` (`services/pom.xml`) | Commercial plan tiers, company subscriptions, invoices, payment deduplication ledger | `/api/v1/billing/**`, `/api/v1/webhooks/payment/**`, `/internal/v1/billing/**` | `billing_plans`, `company_subscriptions`, `billing_invoices`, `payment_records` | `hyrrapp-common` | Razorpay, Stripe webhooks | `BillingServiceIntegrationTest` (29 tests) | **SUCCESS** | **VERIFIED** (Port 8083) | `services/hyrrapp-billing-service/pom.xml` | Shares database instance (`hyrrapp_services`) in transitional Compose setup. |
| **HirrApp Identity & IAM Service** | `services/hyrrapp-identity-service` | `com.hyrrapp.identity.IdentityServiceApplication` | `hyrrapp-identity-service` (`services/pom.xml`) | User authentication, token issuance, OAuth2 identity federation, password hashing | `/api/v1/auth/**`, `/api/v1/identity/**` | `users`, `user_credentials`, `identity_providers`, `refresh_tokens` | `hyrrapp-common` | Google OAuth2, GitHub OAuth2 | `IdentityServiceIntegrationTest` (15 tests) | **SUCCESS** | **VERIFIED** (Port 8084) | `services/hyrrapp-identity-service/pom.xml` | User ID is referenced across all downstream domain tables. |
| **HirrApp Candidate Profile Service** | `services/hyrrapp-profile-service` | `com.hyrrapp.profile.ProfileServiceApplication` | `hyrrapp-profile-service` (`services/pom.xml`) | Candidate profiles, resumes, skills, work experience, education records | `/api/v1/profiles/**`, `/api/v1/resumes/**` | `candidate_profiles`, `resumes`, `candidate_skills`, `work_experiences` | `hyrrapp-common` | AWS S3 / Local Storage | `ProfileServiceIntegrationTest` (22 tests) | **SUCCESS** | **VERIFIED** (Port 8085) | `services/hyrrapp-profile-service/pom.xml` | Heavy binary resume parsing impacts memory; requires isolated storage. |
| **HirrApp Company & Tenant Service** | `services/hyrrapp-company-service` | `com.hyrrapp.company.CompanyServiceApplication` | `hyrrapp-company-service` (`services/pom.xml`) | Tenant workspaces, company profiles, team member invitations, verification | `/api/v1/companies/**`, `/api/v1/workspaces/**` | `companies`, `company_members`, `company_verifications`, `workspaces` | `hyrrapp-common` | Domain DNS lookups, verification APIs | `CompanyServiceIntegrationTest` (23 tests) | **SUCCESS** | **VERIFIED** (Port 8086) | `services/hyrrapp-company-service/pom.xml` | Company ID is the primary tenant partition key across all services. |
| **HirrApp Jobs Service** | `services/hyrrapp-jobs-service` | `com.hyrrapp.jobs.JobsServiceApplication` | `hyrrapp-jobs-service` (`services/pom.xml`) | Job requisitions, lifecycle state machine, custom job form templates, quotas | `/api/v1/jobs/**`, `/internal/v1/jobs/**` | `job_postings`, `job_categories`, `job_skills`, `job_form_templates` | `hyrrapp-common` | SEO syndication, Google Jobs | `JobsServiceIntegrationTest` (30 tests) | **SUCCESS** | **VERIFIED** (Port 8087) | `services/hyrrapp-jobs-service/pom.xml` | Relies on Billing service for posting quota validation. |
| **HirrApp Applications Service** | `services/hyrrapp-applications-service` | `com.hyrrapp.applications.ApplicationsServiceApplication` | `hyrrapp-applications-service` (`services/pom.xml`) | Job application submission, stage transitions, cooldown policy, audit history | `/api/v1/applications/**`, `/internal/v1/applications/**` | `job_applications`, `application_stages`, `application_answers`, `application_audits` | `hyrrapp-common` | Document scanning | `ApplicationsServiceIntegrationTest` (15 tests) | **SUCCESS** | **VERIFIED** (Port 8088) | `services/hyrrapp-applications-service/pom.xml` | High write concurrency during peak application spikes. |
| **HirrApp Interview Service** | `services/hyrrapp-interview-service` | `com.hyrrapp.interview.InterviewServiceApplication` | `hyrrapp-interview-service` (`services/pom.xml`) | Interview scheduling, interviewer availability, calendar conflict detection, rooms | `/api/v1/interviews/**`, `/api/v1/availability/**` | `interviews`, `interview_participants`, `interviewer_availabilities`, `interview_rooms` | `hyrrapp-common` | Google Calendar, Microsoft Outlook | `InterviewServiceIntegrationTest` (23 tests) | **SUCCESS** | **VERIFIED** (Port 8089) | `services/hyrrapp-interview-service/pom.xml` | Double-booking prevention requires distributed locking. |
| **HirrApp Social Service** | `services/hyrrapp-social-service` | `com.hyrrapp.social.SocialServiceApplication` | `hyrrapp-social-service` (`services/pom.xml`) | Professional network graph, following companies/users, blocking and abuse reporting | `/api/v1/network/**`, `/api/v1/relationships/**` | `social_follows`, `user_blocks`, `profile_reports` | `hyrrapp-common` | Content moderation | `SocialServiceIntegrationTest` (17 tests) | **SUCCESS** | **VERIFIED** (Port 8090) | `services/hyrrapp-social-service/pom.xml` | High read fan-out on social follow lists. |
| **HirrApp Messaging Service** | `services/hyrrapp-messaging-service` | `com.hyrrapp.messaging.MessagingServiceApplication` | `hyrrapp-messaging-service` (`services/pom.xml`) | InMail, 1:1 candidate messaging, real-time STOMP chat, conversation channels | `/api/v1/messages/**`, `/ws/chat/**` | `chat_conversations`, `chat_messages`, `chat_participants` | `hyrrapp-common` | WebSocket broker | `MessagingServiceIntegrationTest` (26 tests) | **SUCCESS** | **VERIFIED** (Port 8091) | `services/hyrrapp-messaging-service/pom.xml` | Stateful WebSocket connections require sticky sessions or Redis pub/sub. |
| **HirrApp Recommendation Service** | `services/hyrrapp-recommendation-service` | `com.hyrrapp.recommendation.RecommendationServiceApplication` | `hyrrapp-recommendation-service` (`services/pom.xml`) | Candidate-job compatibility scoring, skills gap analysis, talent pool discovery | `/api/v1/recommendations/**`, `/api/v1/talent-pools/**` | `recommendation_scores`, `talent_pools`, `candidate_pool_members` | `hyrrapp-common` | Vector index / AI scoring | `RecommendationServiceIntegrationTest` (36 tests) | **SUCCESS** | **VERIFIED** (Port 8092) | `services/hyrrapp-recommendation-service/pom.xml` | Compute-heavy score generation requires asynchronous queueing. |
| **HirrApp Search Service** | `services/hyrrapp-search-service` | `com.hyrrapp.search.SearchServiceApplication` | `hyrrapp-search-service` (`services/pom.xml`) | Global faceted search, candidate and job full-text indexing, filter aggregations | `/api/v1/search/**` | `search_sync_ledgers`, `search_index_metadata` | `hyrrapp-common` | Elasticsearch / OpenSearch | `SearchServiceIntegrationTest` (15 tests) | **SUCCESS** | **VERIFIED** (Port 8093) | `services/hyrrapp-search-service/pom.xml` | Search index staleness during high-throughput data mutations. |
| **HirrApp Governance Service** | `services/hyrrapp-governance-service` | `com.hyrrapp.governance.GovernanceServiceApplication` | `hyrrapp-governance-service` (`services/pom.xml`) | Platform audit trail, cryptographic hash chaining, feature flags, super admin controls | `/api/v1/governance/**`, `/api/v1/feature-flags/**` | `platform_audit_logs`, `feature_flags`, `tenant_feature_overrides` | `hyrrapp-common` | SIEM systems | `GovernanceServiceIntegrationTest` (21 tests) | **SUCCESS** | **VERIFIED** (Port 8094) | `services/hyrrapp-governance-service/pom.xml` | Strict immutability requirement for audit log ledgers. |
| **HirrApp Core Platform Kernel** | Root (`src/main/java`) | `com.hyrrapp.HyrrAppApplication` | `hyrrapp` (Root `pom.xml`) | Comprehensive monolithic kernel: hosts all 32 domains, bundled frontend, full schema | `/api/**`, `/api/v1/**` (All platform APIs) | All 346 tables in `schema.sql` | All in-process modules | SMTP, Redis, PostgreSQL, OAuth2 | 678 test classes in `src/test/java` | **SUCCESS** | **VERIFIED** (Port 8081 / 8080) | Root `pom.xml`, `HyrrAppApplication.java` | Monolithic blast radius; tightly coupled in-memory event bus and JPA relations. |

---

## 3. Embedded Monolith Domain Modules (Status in Kernel)

The following modules operate within `src/main/java/com/hyrrapp/modules` in the Monolithic Kernel awaiting full runtime cutover:

1. **`com.hyrrapp.modules.analytics`**: Funnel metrics, time-to-hire calculation. Relies directly on `JobPostingRepository` and `JobApplicationRepository`.
2. **`com.hyrrapp.modules.application`**: Application state machine, cooldown timers. Uses direct entity joins to `JobPosting` and `User`.
3. **`com.hyrrapp.modules.auth`**: Spring Security authentication filters, JWT minting.
4. **`com.hyrrapp.modules.automation`**: Background processing, SLA escalation crons.
5. **`com.hyrrapp.modules.billing`**: In-process subscription management, feature catalogs, dynamic plan builder.
6. **`com.hyrrapp.modules.calendar`**: External calendar synchronization engine.
7. **`com.hyrrapp.modules.candidate`**: Candidate career passport and analytics.
8. **`com.hyrrapp.modules.communications`**: Multi-channel candidate communication logs.
9. **`com.hyrrapp.modules.company`**: Company workspace and verification logic.
10. **`com.hyrrapp.modules.dashboard`**: Aggregated role dashboards.
11. **`com.hyrrapp.modules.email`**: JavaMailSender SMTP integration and HTML templating.
12. **`com.hyrrapp.modules.evaluation`**: Interview scorecards and evaluator consensus engine.
13. **`com.hyrrapp.modules.eventbus`**: `EnterpriseEventBus` transactional in-process bus.
14. **`com.hyrrapp.modules.featureflag`**: Tenant feature flag evaluator.
15. **`com.hyrrapp.modules.follow`**: Social graph following and blocking.
16. **`com.hyrrapp.modules.hiringmanager`**: Requisition approvals and workflows.
17. **`com.hyrrapp.modules.identity`**: SSO and third-party login state.
18. **`com.hyrrapp.modules.integration`**: API key generation and inbound webhook verification.
19. **`com.hyrrapp.modules.interview`**: Interview scheduling and conflict detection.
20. **`com.hyrrapp.modules.interviewer`**: Interviewer pool management.
21. **`com.hyrrapp.modules.jobs`**: Job posting lifecycle and dynamic form templates.
22. **`com.hyrrapp.modules.notification`**: User notification state and preferences.
23. **`com.hyrrapp.modules.persistence`**: Migration ledgers and dual-write synchronizers.
24. **`com.hyrrapp.modules.preference`**: Channel notification preferences.
25. **`com.hyrrapp.modules.recommendation`**: Matching score engine and explainability models.
26. **`com.hyrrapp.modules.recruiter`**: Recruiter job workspace and talent rediscovery.
27. **`com.hyrrapp.modules.recruitment`**: Advanced hiring decisions, compensation offers, pre-hire checks.
28. **`com.hyrrapp.modules.search`**: Database-backed and Elasticsearch search queries.
29. **`com.hyrrapp.modules.superadmin`**: Platform tenant management and maintenance mode toggles.
30. **`com.hyrrapp.modules.user`**: User accounts, avatars, passwords.
31. **`com.hyrrapp.modules.webhook`**: Outbound webhook delivery and retry worker.
32. **`com.hyrrapp.modules.websocket`**: Real-time STOMP messaging handler.

