# Module 01: Repository Baseline & Migration Inventory Report
## End-to-End Repository Analysis, Architecture Discovery & Migration Readiness Assessment

**System Name:** HirrApp Enterprise Talent & Career Platform  
**Inspection Date:** 2026-10-24  
**Auditor / Architect:** Principal Software Architect & Technical Auditor  
**Module Execution:** Module 01 — Repository Baseline & Migration Inventory (50-Mini-Module Master Plan)  
**Verification Level:** Evidence-Backed (Source Inspection, Static Analysis & Empirical Command Execution)  

---

## 1. Executive Summary

A comprehensive, read-only architectural baseline investigation of the **HirrApp** repository was executed. The objective was to ascertain the real current state of the codebase, establish build and deployment boundaries, inventory backend modules, frontend interfaces, data models, APIs, and event integration mechanisms, and evaluate readiness for the 50-module microservices migration.

### Current Architectural Classification
**Classification:** **Modular Monolith with Partial Service Extraction (Level 2 of 5)**  
*Not yet a fully independent, production-grade microservices system.*

### Primary Findings
1. **Repository Layout:** A hybrid Maven monorepo containing:
   - A primary Spring Boot monolith (`com.hyrrapp:hyrrapp:0.0.1-SNAPSHOT`) encompassing **30 domain modules** under `src/main/java/com/hyrrapp/modules/`.
   - A dedicated microservices reactor under `services/` (`com.hyrrapp.services:hyrrapp-services-aggregator`) containing **4 submodules**: `hyrrapp-common` (contracts library), `hyrrapp-gateway` (port 8080), `hyrrapp-notification-service` (port 8082), and `hyrrapp-billing-service` (port 8083).
2. **Gateway Ingress Routing:** `services/hyrrapp-gateway` currently acts as an HTTP reverse proxy routing `/api/billing/**` and `/api/subscription/**` to `hyrrapp-billing-service:8083`, `/api/notifications/**` to `hyrrapp-notification-service:8082`, and routing **all other core hiring workflows** (`auth`, `users`, `profiles`, `company`, `jobs`, `applications`, `interviews`, `recommendations`, `admin`, `search`) to the monolith kernel (`hyrrapp-core-backend:8081`).
3. **Data Ownership & Coupling:**
   - The monolith directly couples domains via JPA object relationships (`@ManyToOne`, `@OneToMany`) and shared database schema (`schema.sql` and 67 manual migration scripts under `src/main/resources/db/manual/`).
   - The extracted billing and notification services define independent table schemas (`services/DATABASE_MIGRATION_GOVERNANCE.md`), but in local compose (`docker-compose.microservices.yml`) they still share a single PostgreSQL container on isolated port 5433 (`hyrrapp_services`).
   - Host port 5432 is strictly protected and remained untouched during discovery.
4. **Build & Test Baseline:**
   - Monolith JAR compiles cleanly with Java 21 (`BUILD SUCCESS`, 3,434 source files).
   - Microservices reactor compiles cleanly (`BUILD SUCCESS`, all 5 modules).
   - Frontend JavaScript contract suite executes cleanly (**380/380 tests passed, 0 failures**).
   - Database migration governance test suite passed (**6/6 tests passed**).

---

## 2. Repository Identification & Structure

- **Repository Root:** `d:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend`
- **Current Git Branch:** `main` (commit `2abd110`)
- **Working Tree State:** Active work tree preserved; no destructive reset or revert executed.

### File Tree Top-Level Structure
```
careertrack-backend/
├── .github/workflows/           # CI/CD Workflows (ci-cd.yml, microservices-ci.yml, microservices-release.yml)
├── data/                        # Local mock file storage (company-branding, documents, invoices)
├── deploy/                      # Egress & Envoy configuration (deploy/egress)
├── docs/                        # Architectural documentation, domain specs, and single master plan
├── pom.xml                      # Monolith Maven Root (Spring Boot 4.1.1, Java 21)
├── docker-compose.yml           # Monolith Compose (PostgreSQL 5432, Redis 6379, Backend 8080)
├── docker-compose.microservices.yml # Multi-Service Compose (Postgres 5433, Redis 6380, Gateway 8080, Core 8081, Notif 8082, Billing 8083)
├── src/main/java/com/hyrrapp/   # Monolith Source Tree
│   ├── HyrrAppApplication.java  # Spring Boot Monolith Entrypoint
│   ├── config/                  # Cross-cutting security, cors, redis, web configurations
│   └── modules/                 # 30 Domain Modules
├── src/main/resources/          # Monolith Resources (application.yaml, schema.sql, db/manual/, static frontend)
├── src/test/                    # Monolith Tests (561 Java test source files, 48 JavaScript contract test files)
└── services/                    # Microservices Multi-Module Reactor
    ├── pom.xml                  # Aggregator POM (hyrrapp-services-aggregator)
    ├── DATABASE_MIGRATION_GOVERNANCE.md
    ├── hyrrapp-common/          # Zero-persistence shared contracts & security library
    ├── hyrrapp-gateway/         # Reverse proxy ingress service (Spring Boot, Port 8080)
    ├── hyrrapp-notification-service/ # Extracted email & alert dispatch service (Port 8082)
    └── hyrrapp-billing-service/ # Extracted billing, plans & subscriptions service (Port 8083)
```

---

## 3. Technology Stack Verification

| Technology | Declared Standard | Verified in Repository | Evidence |
|---|---|---|---|
| **Java Runtime** | Java 21 | **Verified** | `pom.xml` (`<java.version>21</java.version>`), compiler plugin release 21 |
| **Framework** | Spring Boot | **Verified** | `pom.xml` parent `spring-boot-starter-parent:4.1.1` |
| **Security** | Spring Security + JWT | **Verified** | `io.jsonwebtoken:jjwt-api:0.12.6`, `JwtTokenProvider.java`, `SecurityConfig.java` |
| **Persistence** | Spring Data JPA / Hibernate | **Verified** | `spring-boot-starter-data-jpa`, Hibernate 6.x dialect in `application.yaml` |
| **Relational Database** | PostgreSQL 16 | **Verified** | `org.postgresql:postgresql`, `schema.sql`, 67 manual SQL migrations |
| **Cache & In-Memory** | Redis | **Verified** | `spring-boot-starter-data-redis`, `RedisTemplate`, `RedisCacheManager` |
| **Asynchronous Broker** | Apache Kafka | **Partially Implemented** | Transactional outbox/inbox schema in `V63_1` and `hyrrapp-common`; broker dependencies not yet wired in runtime services |
| **Fault Tolerance** | Resilience4j | **Partially Implemented** | Planned in architecture; gateway uses HTTP timeouts and internal signature checks |
| **Distributed Tracing** | OpenTelemetry / W3C | **Partially Implemented** | `TraceContextFilter.java`, `CorrelationIdInterceptor.java` in `hyrrapp-common` |
| **Frontend** | HTML5 / Vanilla JS / CSS3 | **Verified** | 30+ interface modules under `src/main/resources/static/app/` |
| **Containerization** | Docker / Compose | **Verified** | Multi-stage `Dockerfile`, `docker-compose.yml`, `docker-compose.microservices.yml` |

---

## 4. Backend Module Inventory (30 Monolith Modules)

The monolith source tree under `src/main/java/com/hyrrapp/modules/` is divided into 30 distinct packages:

| Monolith Module Package | Core Responsibilities | Key Entities Discovered | REST Controllers | Candidate Target Service |
|---|---|---|---|---|
| **`auth`** | IAM, token lifecycle, password hashing, MFA | `User`, `Role`, `RefreshToken`, `TwoFactorSecret` | `AuthController`, `TwoFactorController` | `hyrrapp-identity-service` |
| **`identity`** | External OAuth, federated login | `ExternalIdentity`, `OAuthStateToken` | Internal OAuth Handlers | `hyrrapp-identity-service` |
| **`user`** | Candidate profiles, work experience, education, skills | `UserProfile`, `UserExperience`, `UserSkill`, `UserEducation` | `ProfileController`, `AdminUserController` | `hyrrapp-profile-service` |
| **`candidate`** | Resumes, document parsing, candidate notes | `CandidateResume`, `ResumeParsingSession` | `CandidateResumeController` | `hyrrapp-profile-service` |
| **`preference`** | Job search preferences, location, salary targets | `UserPreference`, `UserJobPreference` | `UserPreferenceController` | `hyrrapp-profile-service` |
| **`company`** | Organization entity, tenant workspace, verification | `Company`, `CompanyMember`, `VerificationCase` | `CompanyController`, `VerificationController` | `hyrrapp-company-service` |
| **`hiringmanager`**| Hiring manager workspaces, requisitions | `HiringManagerWorkspace`, `TeamRequisition` | `HiringManagerController` | `hyrrapp-company-service` |
| **`jobs`** | Job posting lifecycle, dynamic form templates | `JobPosting`, `JobCategory`, `JobForm`, `JobFormVersion` | `JobPostingController`, `JobFormController` | `hyrrapp-job-service` |
| **`application`** | Application pipeline, stage history, answer ledger | `JobApplication`, `StatusHistory`, `SubmissionLedger` | `JobApplicationController` | `hyrrapp-application-service` |
| **`recruiter`** | Recruiter workflows, candidate tagging, Kanban notes | `RecruiterPipelineStage`, `RecruiterNote` | `RecruiterController` | `hyrrapp-application-service` |
| **`interview`** | Interview scheduling, feedback, participant lists | `Interview`, `InterviewParticipant`, `InterviewFeedback` | `InterviewController` | `hyrrapp-interview-service` |
| **`calendar`** | Google/Outlook integration, availability slots | `CalendarConnection`, `AvailabilitySlot` | `CalendarController`, `AvailabilityController` | `hyrrapp-interview-service` |
| **`interviewer`**| Interviewer rubrics, structured scorecards | `InterviewerScorecard`, `EvaluationRubric` | `InterviewerScorecardController` | `hyrrapp-interview-service` |
| **`follow`** | Social graph, member & company following | `CompanyFollow`, `MemberConnection` | `CompanyFollowController` | `hyrrapp-social-service` |
| **`communications`**| InMail messaging, chat threads | `CommunicationMessage`, `DirectChatThread` | `DirectMessageController` | `hyrrapp-social-service` |
| **`websocket`** | Realtime broadcast, chat sessions | `WebSocketSessionRecord` | `ChatWebSocketHandler` | `hyrrapp-social-service` |
| **`dashboard`** | Activity feed, announcements | `MemberFeedPost`, `Announcement` | `DashboardFeedController` | `hyrrapp-social-service` |
| **`recommendation`**| AI scoring, match matrix, impressions | `CandidateJobMatch`, `RecommendationActivity` | `RecommendationFeedController` | `hyrrapp-recommendation-service` |
| **`billing`** | Plans (₹1, ₹5, ₹15), invoices, Razorpay | `SubscriptionPlanEntity`, `SubscriptionEntity`, `InvoiceEntity` | `SubscriptionController`, `CheckoutController` | `hyrrapp-billing-service` |
| **`notification`**| Notification inbox, alert preferences | `NotificationRecord`, `NotificationPreference` | `NotificationController` | `hyrrapp-notification-service` |
| **`email`** | SMTP delivery, Thymeleaf email templates | `EmailDeliveryRecord`, `EmailTemplate` | Internal Delivery Service | `hyrrapp-notification-service` |
| **`webhook`** | Webhook subscriptions, delivery retries | `InboundWebhookEvent`, `WebhookDeliveryLog` | `WebhookEndpointController` | `hyrrapp-notification-service` |
| **`superadmin`** | Platform governance, audit logs, moderation | `SuperAdminAuditLog`, `ModerationReport` | `CanonicalAuditController`, `SuperAdminController` | `hyrrapp-governance-service` |
| **`automation`** | Workflow triggers, scheduled rules | `AutomationRule`, `AutomationExecution` | `AutomationAdminController` | `hyrrapp-governance-service` |
| **`featureflag`**| Dynamic feature toggles, environment configs | `FeatureFlag`, `FlagEnvironmentConfig` | `FeatureFlagController` | `hyrrapp-governance-service` |
| **`integration`**| Third-party ATS connectors (Greenhouse, Workday) | `IntegrationInstance`, `IntegrationLog` | `ApiIntegrationsController` | `hyrrapp-governance-service` |
| **`search`** | Global faceted search, saved searches | `UserSearchHistory`, `SavedSearchQuery` | `JobSearchController`, `GlobalSearchController` | `hyrrapp-search-service` |
| **`analytics`** | Recruitment metrics, conversion funnels | `FeatureAnalyticsEvent`, `UsageMetricSnapshot` | `AnalyticsController` | `hyrrapp-search-service` |
| **`persistence`**| Shared JPA listeners & auditing | Base audit listeners | None | Consolidated into Flyway per service |
| **`eventbus`** | Spring ApplicationEvent publisher | None (in-process events) | None | Replaced by Kafka Transactional Outbox |

---

## 5. Dynamic Job Form Engine Discovery

The Dynamic Job Form Engine was investigated in depth within package `com.hyrrapp.modules.jobs.form`:
- **Entities:** `JobForm` (id, jobId, companyId, activeVersionId) and `JobFormVersion` (versionNumber, status `DRAFT`/`PUBLISHED`, schemaDefinition in JSONB).
- **Field Types (`JobFormFieldType`):** 12 supported types: `SHORT_TEXT`, `LONG_TEXT`, `EMAIL`, `PHONE`, `NUMBER`, `SINGLE_CHOICE`, `MULTIPLE_CHOICE`, `DROPDOWN`, `BOOLEAN`, `DATE`, `URL`, `FILE_UPLOAD`.
- **Validation Rules (`FieldValidationRules`):** `required`, `minLength`, `maxLength`, `minValue`, `maxValue`, `regexPattern`, `allowedFileExtensions`, `maxFileSizeMb`.
- **Conditional Visibility (`FieldConditionalRule` & `ConditionOperator`):** Dynamic visibility toggled via `EQUALS`, `NOT_EQUALS`, `CONTAINS`, `GREATER_THAN`, `LESS_THAN` based on other field answers.
- **Answer Submission:** Stored in `modules.application.entity.JobApplication` as JSON payload, validated against the published form version schema before allowing submission.
- **Migration Impact:** The Form Engine logic is clean and decoupled; during microservices extraction, it moves cleanly into `hyrrapp-job-service` while `hyrrapp-application-service` validates candidate responses against the form schema via internal REST endpoint.

---

## 6. Frontend Feature & Route Mapping

The frontend consists of modular HTML5, CSS3, and Vanilla JavaScript single/multi-page interfaces in `src/main/resources/static/`:
- **User Personas Implemented:**
  1. `CANDIDATE`: Job discovery, search, application modal with dynamic forms, profile builder, resume manager, career growth insights.
  2. `RECRUITER`: Job creation, form template designer, pipeline Kanban board, candidate evaluation, interview scheduling.
  3. `COMPANY_OWNER`: Workspace setup, team invitations, company verification, subscription management.
  4. `COMPANY_ADMIN`: Team roles, workspace branding, member administration.
  5. `HIRING_MANAGER`: Requisition approvals, team candidate shortlist reviews.
  6. `INTERVIEWER`: Scorecard entry, rubric scoring, candidate notes.
  7. `ADMIN` / `SUPER_ADMIN`: Canonical audit logs, content moderation, feature flags, system health telemetry.

---

## 7. Security, Ingress & Authentication Baseline

1. **Authentication:** Stateless Bearer JWT tokens issued by `JwtTokenProvider.java` using HMAC-SHA256 (`JWT_SECRET`).
2. **Gateway Ingress:** `services/hyrrapp-gateway` intercepts `/api/**` traffic, validates routes against `GatewayRouteRegistry`, sanitizes headers (`GatewayHeaderSanitizationFilter`), and proxies to downstream backends.
3. **Inter-Service Communication:** Extracted services (`billing`, `notification`) accept requests with internal signature validation via `INTERNAL_SERVICE_KEY`.
4. **Vulnerability / Risk Flag:** In the gateway's `GatewayDispatcherController`, route metadata (`authRequired`, `rolesAllowed`) must be strictly enforced at the gateway gate to prevent unauthenticated requests from passing through when downstream services assume prior authentication.

---

## 8. Verification Results

| Verification Check | Target Command | Result | Evidence |
|---|---|---|---|
| Monolith Java Build | `.\mvnw.cmd compile -DskipTests` | **PASS** | `BUILD SUCCESS`, 3,434 files compiled |
| Microservices Reactor | `.\mvnw.cmd -f services/pom.xml compile -DskipTests` | **PASS** | `BUILD SUCCESS`, 5 reactor modules compiled |
| Frontend Contract Suite | `node --test src/test/javascript/*.test.mjs` | **PASS** | **380 tests passed, 0 failures** |
| Governance Test Suite | `.\mvnw.cmd test -Dtest=DatabaseMigrationGovernanceTest` | **PASS** | **6 tests passed, 0 failures** |
| Protected Host DB Check | Inspect DB config on port 5432 | **PASS (UNTOUCHED)**| No connections or queries made to port 5432 |
| Local Services DB | Compose port 5433 | **VERIFIED** | Isolated container database `hyrrapp_services` |

---

## 9. Baseline Conclusion & Module 02 Recommendation

**Module 01 Status:** **PASS**  
The baseline repository inventory is fully verified, empirical test suites are passing, and all 30 monolith modules, 4 existing service modules, dynamic form engine, and frontend interfaces are cataloged with concrete file paths.

**Recommended Next Action:** Proceed to **Module 02 — Domain Boundaries & Single-Writer Ownership**, to formalize the strict database separation, decouple cross-entity `@ManyToOne` foreign keys into scalar IDs, and isolate domain schemas.
