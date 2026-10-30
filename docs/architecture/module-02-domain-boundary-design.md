# Module 02: Microservices Domain Boundary Design & Bounded Context Blueprint

## 1. Executive Summary

This document establishes the authoritative Domain-Driven Design (DDD) service boundary decomposition for the HirrApp recruitment platform. Grounded in the empirical findings of **Module 01**, this blueprint defines which capabilities should form autonomous bounded contexts, which capabilities should remain consolidated, the rationale for service ownership, and the domain interaction rules that govern the target architecture.

The current system operates in a **Hybrid Strangler Fig Architecture**: a 32-domain Monolithic Kernel (`com.hyrrapp` in `src/main/java`) coexists alongside 15 independently buildable microservice modules in `services/` and a decoupled vanilla JavaScript/HTML5 frontend in `frontend/`. This design formalizes the boundaries that resolve monolith-level coupling while preserving transactional integrity, operational feasibility, and platform stability.

---

## 2. Findings from Module 01 Affecting Service Boundaries

The Module 01 audit uncovered four fundamental architectural characteristics that directly constrain boundary design:

1. **Dual-Mode Build Topology**:
   - The root Maven project builds `hyrrapp.jar` (monolith kernel) bundling 346 tables, 405 service classes, and 301 REST controllers.
   - The `services/pom.xml` aggregator independently builds 15 child services and 1 common library with 435 passing tests.
   - *Impact*: Boundaries must capitalize on the 15 extracted services already present in `services/` rather than inventing an incompatible topology.

2. **Physical Database Constraints in Monolith**:
   - `schema.sql` (8,805 lines) enforces physical foreign keys linking `job_applications.job_id -> job_postings.id`, `job_applications.candidate_id -> users.id`, and `interviews.application_id -> job_applications.id`.
   - *Impact*: Service boundaries cannot execute physical database-per-service separation until these physical constraints are refactored into logical scalar IDs with application-level consistency checks.

3. **In-Process Communication vs. Edge Gateway**:
   - `services/hyrrapp-gateway` routes public ingress (`/api/v1/billing/**`, `/api/v1/notifications/**`) to microservices while routing general traffic (`/api/v1/**`) to the monolith kernel.
   - Within the monolith, modules communicate via in-memory Spring beans and `EnterpriseEventBus`.
   - *Impact*: Proposed boundaries must specify clear synchronous REST and asynchronous event contracts to eliminate in-process bean sharing.

4. **Cryptographic Inter-Service Security Standard**:
   - Inter-service calls require signed HMAC-SHA256 headers (`X-Caller-Service`, `X-Internal-Timestamp`, `X-Internal-Signature`) with a 5-minute replay window validated via `InternalServiceSecurityFilter.java`.
   - *Impact*: Every proposed service boundary must support this cryptographic contract on all private endpoints (`/internal/**`).

---

## 3. Verified Current Architecture (Current State)

### Diagram 1: Verified Current Architecture (Runtime & Boundaries)

```mermaid
graph TD
    subgraph Clients ["Client Layer (EXISTING)"]
        Browser["Web Clients (Vanilla JS / HTML5 / CSS3)"]
        Mobile3P["Mobile / 3rd-Party Integrations"]
        Webhooks["External Webhooks (Razorpay / Stripe)"]
    end

    subgraph EdgePerimeter ["Edge Perimeter (EXISTING)"]
        Gateway["hyrrapp-gateway (Port 8080)<br/>• Dynamic Route Dispatcher (68 routes)<br/>• Hop-by-Hop Header Sanitizer<br/>• Blocks external /internal/** (403)"]
    end

    subgraph ExtractedSatellites ["Extracted Autonomous Services (TRANSITIONAL)"]
        BillingSvc["hyrrapp-billing-service (Port 8083)<br/>• Commercial Tiers (Free, Premium, Pro)<br/>• Idempotent Deduplication Ledger"]
        NotifSvc["hyrrapp-notification-service (Port 8082)<br/>• Multi-channel dispatch (Email, SMS)<br/>• Delivery logging"]
        OtherServices["12 Extracted Domain Services (Ports 8084-8094)<br/>• Identity, Profile, Company, Jobs, Apps,<br/>• Interview, Social, Messaging, Recs, Search, Gov"]
    end

    subgraph Kernel ["Core Monolithic Kernel (EXISTING / TRANSITIONAL)"]
        Monolith["hyrrapp-core-backend (Port 8081)<br/>• 32 In-Process Bounded Domains<br/>• In-Memory EnterpriseEventBus<br/>• In-Process Repository Injections<br/>• Bundled Static Frontend Assets"]
    end

    subgraph DataLayer ["Persistence & Caching Tier (EXISTING)"]
        PostgresDev["PostgreSQL Dev Host (Port 5432 - Protected)"]
        PostgresServices["PostgreSQL Container (Port 5433 - hyrrapp_services)<br/>• Shared Database Instance across Services"]
        RedisCluster["Redis 7 (Port 6379 Dev / 6380 Container)<br/>• Distributed Cache, Locks, Rate Limiting"]
        KafkaBroker["Kafka KRaft 7.6.0 (Port 9094 - Compose Configured)"]
    end

    Browser -->|HTTP/HTTPS| Gateway
    Mobile3P -->|HTTP/HTTPS| Gateway
    Webhooks -->|POST Webhooks| Gateway

    Gateway -->|/api/v1/billing/**| BillingSvc
    Gateway -->|/api/v1/notifications/**| NotifSvc
    Gateway -->|/api/** (Core Domains)| Monolith

    BillingSvc -.->|HMAC-SHA256 Signed| NotifSvc
    Monolith -.->|HMAC-SHA256 Signed| NotifSvc
    Monolith -.->|HMAC-SHA256 Signed| BillingSvc

    Monolith --> PostgresDev
    Monolith --> RedisCluster
    BillingSvc --> PostgresServices
    NotifSvc --> PostgresServices
    OtherServices --> PostgresServices
```

---

## 4. Evaluation of the 23 Candidate Business Domains

Each candidate business domain identified in Module 1 has been assessed for autonomous service extraction versus co-location:

| Candidate Domain | Existing Implementation Location | Verification Status | Target Boundary Recommendation | DDD Rationalization |
|:---|:---|:---:|:---|:---|
| **1. Identity and Authentication** | `com.hyrrapp.modules.auth`, `hyrrapp-identity-service` | **VERIFIED** | **`hyrrapp-identity-service`** | High security isolation requirement. Manages credentials, tokens, OAuth2 providers. |
| **2. User Profile & Account Management** | `com.hyrrapp.modules.candidate`, `hyrrapp-profile-service` | **VERIFIED** | **`hyrrapp-profile-service`** | Separated from IAM. Profiles contain resumes, skills, career history; distinct change frequency. |
| **3. Company & Organization Management** | `com.hyrrapp.modules.company`, `hyrrapp-company-service` | **VERIFIED** | **`hyrrapp-company-service`** | Authoritative tenant boundary. Manages organization lifecycle, members, and verification status. |
| **4. Job Management** | `com.hyrrapp.modules.jobs`, `hyrrapp-jobs-service` | **VERIFIED** | **`hyrrapp-jobs-service`** | Core recruitment requisition lifecycle, dynamic form templates, taxonomies, and quotas. |
| **5. Job Search and Discovery** | `com.hyrrapp.modules.search`, `hyrrapp-search-service` | **VERIFIED** | **`hyrrapp-search-service`** | Asymmetric read/write ratio. Elasticsearch faceted query offloading. |
| **6. Applications & Candidate Pipeline** | `com.hyrrapp.modules.application`, `hyrrapp-applications-service` | **VERIFIED** | **`hyrrapp-applications-service`** | High write concurrency. Manages ATS pipeline stages, submission cooldowns, and audit trail. |
| **7. Candidate Screening & Evaluation** | `com.hyrrapp.modules.evaluation`, `src/.../recruitment` | **VERIFIED** | **Co-locate with Applications & Interviews** | Screening questions belong to Applications; scorecards and ratings belong to Interviews. |
| **8. Interview Management** | `com.hyrrapp.modules.interview`, `hyrrapp-interview-service` | **VERIFIED** | **`hyrrapp-interview-service`** | Complex scheduling state machine, room reservations, interviewer availability, conflict detection. |
| **9. Hiring Decisions & Offers** | `src/.../modules/recruitment/` | **VERIFIED** | **Co-locate with Applications Service** | Offers, compensation approvals, and pre-hire checks are terminal states of the application pipeline. |
| **10. Subscription & Billing** | `com.hyrrapp.modules.billing`, `hyrrapp-billing-service` | **VERIFIED** | **`hyrrapp-billing-service`** | Financial ledger, payment gateway integrations (Razorpay, Stripe), invoicing, and seat management. |
| **11. Feature Catalog & Entitlements** | `com.hyrrapp.modules.billing.catalog`, `.entitlement` | **VERIFIED** | **Co-locate with Billing Service** | Entitlements and quotas are derived directly from commercial subscription tiers. |
| **12. Notification Management** | `com.hyrrapp.modules.notification`, `hyrrapp-notification-service` | **VERIFIED** | **`hyrrapp-notification-service`** | Event-driven notification dispatch, template rendering, and delivery logs. |
| **13. Email Delivery & Templates** | `com.hyrrapp.modules.email` | **VERIFIED** | **Co-locate with Notification Service** | Email is a delivery channel adapter under the notification domain context. |
| **14. Notification Preferences & Inbox** | `com.hyrrapp.modules.preference`, `notification_preferences` | **VERIFIED** | **Co-locate with Notification Service** | User channel preferences and in-app inbox are core to notification routing decisions. |
| **15. Background Jobs & Scheduling** | `com.hyrrapp.modules.automation`, 62 `@Scheduled` methods | **VERIFIED** | **Distribute per owning domain** | Schedulers belong inside respective bounded contexts (e.g. Job expiration in Jobs Service). |
| **16. Recommendation & Career Insights** | `com.hyrrapp.modules.recommendation`, `hyrrapp-recommendation-service` | **VERIFIED** | **`hyrrapp-recommendation-service`** | Compute-intensive AI matching, vector/TF-IDF similarity, and talent pool clustering. |
| **17. Workflow Automation** | `com.hyrrapp.modules.automation` | **VERIFIED** | **`hyrrapp-applications-service`** | Requisition and ATS stage triggers belong to the pipeline orchestration model. |
| **18. Super Admin & Governance** | `com.hyrrapp.modules.superadmin`, `hyrrapp-governance-service` | **VERIFIED** | **`hyrrapp-governance-service`** | Cross-platform administration, feature flags, maintenance mode, and compliance policies. |
| **19. Audit and Compliance** | `com.hyrrapp.modules.persistence`, `platform_audit_logs` | **VERIFIED** | **Co-locate with Governance Service** | Append-only audit logs with cryptographic hash-chaining belong to platform governance. |
| **20. File and Document Management** | `com.hyrrapp.config.StorageProperties`, resume uploads | **PARTIAL** | **Co-locate with Profile & Application Services** | Storage abstraction in `hyrrapp-common`; resume storage owned by Profile; offer letters by Applications. |
| **21. Reporting and Analytics** | `com.hyrrapp.modules.analytics`, `dashboard` | **VERIFIED** | **Read Models per Service + Search** | Operational KPIs computed via CQRS read models within owning services. |
| **22. API Gateway / Edge Entry Point** | `services/hyrrapp-gateway` | **VERIFIED** | **`hyrrapp-gateway`** | Centralized ingress, JWT authentication verification, header sanitization, circuit breaking. |
| **23. Platform Configuration & Observability**| `com.hyrrapp.config`, Actuator, Micrometer | **VERIFIED** | **`hyrrapp-common` + Central Infrastructure** | Cross-cutting filters, correlation context, and shared DTOs packaged in shared library. |

---

## 5. Proposed Target Service Boundaries (Target Architecture)

### Diagram 2: Proposed Target Service Architecture

```mermaid
graph TD
    subgraph ClientPerimeter ["Clients & Ingress (EXISTING / TARGET)"]
        WebClients["Web Clients (Vanilla JS / HTML5)"]
        MobileClients["Mobile & ATS Connectors"]
        Gateway["hyrrapp-gateway (Edge Proxy - Port 8080)<br/>• Stateless JWT Claim Verification<br/>• Ingress Sanitization & Rate Limiting<br/>• Circuit Breaker (Resilience4j)"]
    end

    subgraph CoreServices ["Core Business Microservices (PROPOSED TARGET BOUNDARIES)"]
        IdentitySvc["hyrrapp-identity-service (8084)<br/>• IAM, Auth, OAuth2, Credentials<br/>• DB: identity_db"]
        ProfileSvc["hyrrapp-profile-service (8085)<br/>• Candidate Profiles, Resumes, Skills<br/>• DB: profile_db"]
        CompanySvc["hyrrapp-company-service (8086)<br/>• Tenant Workspaces, Verifications<br/>• DB: company_db"]
        JobsSvc["hyrrapp-jobs-service (8087)<br/>• Requisitions, Form Templates, Taxonomies<br/>• DB: jobs_db"]
        AppsSvc["hyrrapp-applications-service (8088)<br/>• Applications, Pipeline Stages, Offers<br/>• DB: applications_db"]
        InterviewSvc["hyrrapp-interview-service (8089)<br/>• Scheduling, Rooms, Scorecards<br/>• DB: interview_db"]
    end

    subgraph AuxiliaryServices ["Auxiliary & Intelligence Services (PROPOSED TARGET)"]
        BillingSvc["hyrrapp-billing-service (8083)<br/>• Commercial Tiers, Invoices, Webhooks<br/>• DB: billing_db"]
        NotifSvc["hyrrapp-notification-service (8082)<br/>• Email, SMS, Webhooks, Delivery Logs<br/>• DB: notification_db"]
        SocialSvc["hyrrapp-social-service (8090)<br/>• Follows, Connections, User Blocks<br/>• DB: social_db"]
        MessagingSvc["hyrrapp-messaging-service (8091)<br/>• Real-time Chat (STOMP), InMail<br/>• DB: messaging_db"]
        RecSvc["hyrrapp-recommendation-service (8092)<br/>• AI Compatibility Scoring, Talent Pools<br/>• DB: recommendation_db"]
        SearchSvc["hyrrapp-search-service (8093)<br/>• Global Faceted Search (Elasticsearch)<br/>• DB: search_db"]
        GovSvc["hyrrapp-governance-service (8094)<br/>• Audit Logs, Feature Flags, Super Admin<br/>• DB: governance_db"]
    end

    subgraph EventStream ["Asynchronous Event Backbone (TARGET INFRASTRUCTURE)"]
        Kafka["Apache Kafka Event Bus (KRaft)<br/>• Topics: jobs.lifecycle, apps.submission, billing.events"]
        OutboxRelay["Transactional Outbox & Dead-Letter Relays"]
    end

    WebClients -->|HTTPS| Gateway
    MobileClients -->|HTTPS| Gateway

    Gateway -->|/api/v1/auth/**| IdentitySvc
    Gateway -->|/api/v1/profiles/**| ProfileSvc
    Gateway -->|/api/v1/companies/**| CompanySvc
    Gateway -->|/api/v1/jobs/**| JobsSvc
    Gateway -->|/api/v1/applications/**| AppsSvc
    Gateway -->|/api/v1/interviews/**| InterviewSvc
    Gateway -->|/api/v1/billing/**| BillingSvc
    Gateway -->|/api/v1/notifications/**| NotifSvc
    Gateway -->|/api/v1/network/**| SocialSvc
    Gateway -->|/api/v1/messages/**| MessagingSvc
    Gateway -->|/api/v1/recommendations/**| RecSvc
    Gateway -->|/api/v1/search/**| SearchSvc
    Gateway -->|/api/v1/governance/**| GovSvc

    %% Inter-service asynchronous event propagation
    JobsSvc -.->|JobPublishedEvent| Kafka
    AppsSvc -.->|ApplicationSubmittedEvent| Kafka
    InterviewSvc -.->|InterviewScheduledEvent| Kafka
    BillingSvc -.->|PlanUpgradedEvent| Kafka

    Kafka -.-> NotifSvc
    Kafka -.-> RecSvc
    Kafka -.-> SearchSvc
```

---

## 6. Functional Responsibilities per Proposed Service

### 1. `hyrrapp-identity-service` (Port 8084)
- **Included**: User registration, credential authentication, JWT token minting/refresh, password reset tokens, OAuth2 identity federation (Google, GitHub), multi-factor OTP verification.
- **Excluded**: Candidate resumes, candidate career history (delegated to Profile Service), company memberships (delegated to Company Service).
- **Core Invariant**: Authoritative master of user account status and authentication credentials.

### 2. `hyrrapp-profile-service` (Port 8085)
- **Included**: Candidate career profiles, parsed resume storage, skills inventory, work history, education, career passport, and portfolio links.
- **Excluded**: User credentials/passwords, job application history.
- **Core Invariant**: Every profile belongs to a single scalar `userId` authenticated via Identity Service.

### 3. `hyrrapp-company-service` (Port 8086)
- **Included**: Company profiles, employer branding, domain verification, company workspaces, team invitations, and company member role assignments (`COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`).
- **Excluded**: Billing and payment processing (delegated to Billing Service), job requisition postings (delegated to Jobs Service).
- **Core Invariant**: Authoritative owner of tenant boundary and active company member authorization.

### 4. `hyrrapp-jobs-service` (Port 8087)
- **Included**: Job requisitions lifecycle state machine (`DRAFT`, `PENDING_APPROVAL`, `ACTIVE`, `PAUSED`, `CLOSED`), dynamic application form schemas, job taxonomy (categories, skills, location types), job posting quotas check, and SEO syndication.
- **Excluded**: Candidate application submissions, candidate screening answers.
- **Core Invariant**: A job cannot transition to `ACTIVE` without quota authorization from Billing Service.

### 5. `hyrrapp-applications-service` (Port 8088)
- **Included**: Application submission, submission cooldown enforcement, ATS pipeline stage transitions (`APPLIED`, `SCREENING`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`), custom form answers, candidate notes, job offer generation, compensation approvals, and pre-hire checks.
- **Excluded**: Interview room and calendar slot booking (delegated to Interview Service).
- **Core Invariant**: Duplicate applications for the same job and candidate within the configured cooldown period are strictly rejected.

### 6. `hyrrapp-interview-service` (Port 8089)
- **Included**: Interview scheduling, reschedule workflows, multi-interviewer assignment, calendar availability calculation, conflict detection, interview room reservations, and structured evaluator feedback scorecards.
- **Excluded**: Overall hiring decision approval (delegated to Applications Service).
- **Core Invariant**: Strict double-booking prevention across both interviewer availability slots and interview rooms.

### 7. `hyrrapp-billing-service` (Port 8083)
- **Included**: Commercial pricing plans (Free, Premium, Pro), company subscriptions, seat licenses, invoice generation, payment gateway webhook ingestion (Razorpay, Stripe), payment idempotency deduplication ledger, and dynamic plan builder.
- **Excluded**: Enforcing recruitment pipeline rules.
- **Core Invariant**: Payment transactions enforce a unique constraint on `idempotency_key` ensuring zero double-charging.

### 8. `hyrrapp-notification-service` (Port 8082)
- **Included**: Multi-channel notification delivery (Email via SMTP, SMS via Twilio, Webhooks), HTML email template rendering, user channel preferences, notification read/unread state tracking, and delivery failure retries.
- **Excluded**: Generating business notifications (notifications are requested via events or internal REST).
- **Core Invariant**: Notifications respect user preference opt-outs and tenant suppression lists.

### 9. `hyrrapp-social-service` (Port 8090)
- **Included**: Professional networking, following companies, connecting with candidates, user blocking, and abuse/profile reporting.
- **Excluded**: InMail and real-time chat (delegated to Messaging Service).

### 10. `hyrrapp-messaging-service` (Port 8091)
- **Included**: 1:1 direct candidate-recruiter messaging, InMail messaging, real-time STOMP over WebSocket communication, and message read receipts.
- **Excluded**: System email notifications (delegated to Notification Service).

### 11. `hyrrapp-recommendation-service` (Port 8092)
- **Included**: Candidate-to-job compatibility scoring, skills gap analysis, talent pool clustering, candidate rediscovery, and recommendation explainability breakdowns.
- **Excluded**: Mutating candidate profiles or job descriptions.

### 12. `hyrrapp-search-service` (Port 8093)
- **Included**: Full-text candidate search, job discovery search, faceted filtering (salary, location, remote, experience), and search query analytics.
- **Excluded**: Authoritative entity storage (all search documents are projections of primary databases).

### 13. `hyrrapp-governance-service` (Port 8094)
- **Included**: Platform-wide audit logs with HMAC hash-chaining, feature flag registry, tenant feature overrides, system maintenance mode controls, and super admin platform metrics.
- **Excluded**: Day-to-day company-level user administration.

---

## 7. Service Candidate Evaluation Matrix

Each proposed service boundary was evaluated across the 12 architectural criteria established in Section 7 of the specification:

| Evaluation Criterion | Identity | Profile | Company | Jobs | Applications | Interview | Billing | Notification | Social | Messaging | Recs | Search | Governance |
|:---|:---:|:---:|:---:|:---:|:---:|:---:|:---:|:---:|:---:|:---:|:---:|:---:|:---:|
| **1. Business Cohesion** | High | High | High | High | High | High | High | High | High | High | High | High | High |
| **2. Data Ownership Feasibility** | High | High | High | High | Medium | Medium | High | High | High | High | High | High | High |
| **3. Dependency Decoupling Effort**| Low | Low | Low | Medium | High | High | Low | Low | Low | Low | Medium | Low | Low |
| **4. Transactional Coupling** | Low | Low | Low | Medium | High | Medium | Low | Low | Low | Low | Low | Low | Low |
| **5. API Readiness** | High | High | High | High | High | High | High | High | High | High | High | High | High |
| **6. Security Isolation Value** | Critical| High | Critical| High | High | High | Critical| High | Medium | High | Medium | Medium | Critical|
| **7. Deployment Independence** | High | High | High | High | High | High | High | High | High | High | High | High | High |
| **8. Independent Scaling Value** | High | High | Medium | High | High | High | Low | High | Medium | High | Critical| Critical| Low |
| **9. Operational Complexity Cost** | Low | Low | Low | Medium | High | Medium | Low | Low | Low | Medium | Medium | Medium | Low |
| **10. Testing Readiness** | Verified| Verified| Verified| Verified| Verified| Verified| Verified| Verified| Verified| Verified| Verified| Verified| Verified|
| **11. Migration Risk** | Low | Low | Low | Medium | High | Medium | Low | Low | Low | Low | Low | Low | Low |
| **12. Business Value of Boundary** | Critical| High | Critical| Critical| Critical| High | Critical| High | Medium | High | High | High | Critical|

---

## 8. Domain Interaction Rules

To prevent architectural decay and ensure distributed stability, all services must adhere to four strict interaction invariants:

1. **Rule 1: Direct Database Access Prohibition**:
   - A microservice must never connect to or execute SQL queries against a database owned by another microservice. All data queries must flow through published REST endpoints or event subscriptions.

2. **Rule 2: Asynchronous Event Preference**:
   - Workflows that do not require an immediate blocking response (e.g. sending notifications, updating search indexes, computing recommendation scores, logging audit events) must use asynchronous events over Kafka topics.

3. **Rule 3: Resilient Synchronous Inter-Service REST**:
   - When an immediate response is mandatory (e.g. Jobs checking posting quotas with Billing, Applications checking candidate eligibility with Identity), communication must use `InternalRestClientFactory` with circuit breaking (Resilience4j), strict 5-second timeouts, and cryptographic HMAC signing.

4. **Rule 4: Zero Mutable Entity Sharing**:
   - Domain JPA entities (`@Entity`) must remain private to their owning service. Only immutable data transfer objects (`ApiResponse<T>`, domain event payloads) defined in `hyrrapp-common` may be shared.

---

## 9. Architecture Decision Records (ADRs)

### ADR-01: Retention of 14 Domain Services + Gateway Architecture
- **Context**: The repository contains 15 Maven modules in `services/`. An alternative was to collapse the system into fewer (e.g. 4 coarse-grained) services.
- **Decision**: Retain the 14 business services + 1 Edge Gateway architecture established in `services/pom.xml`.
- **Rationale**: The 15 services already compile independently and pass 435 tests. Merging them back into coarse services would destroy existing boundary isolation and waste verified work.

### ADR-02: Co-Location of Screening and Offers within Applications Service
- **Context**: Hiring decisions, job offers, and pre-hire checks were candidates for a standalone "Offer Service".
- **Decision**: Co-locate Screening, Stage Transitions, Offers, and Pre-Hire Checks within `hyrrapp-applications-service`.
- **Rationale**: The application lifecycle represents a continuous state machine (`APPLIED -> SCREENING -> INTERVIEW -> OFFER -> HIRED`). Separating offers would introduce distributed two-phase commits across tightly bound state transitions.

### ADR-03: Co-Location of Email and Templates within Notification Service
- **Context**: Email delivery could be treated as a separate microservice from in-app notifications.
- **Decision**: Co-locate Email Delivery, Template Rendering, and User Preferences inside `hyrrapp-notification-service`.
- **Rationale**: Email is an egress delivery channel, not a distinct business capability. Combining them prevents unnecessary network hops for template rendering.

---

## 10. Explicitly Unresolved Decisions & Limitations

1. **Unresolved: Physical Database Hosting Model**:
   - *Status*: Open for decision in Module 4.
   - *Question*: Will production use separate PostgreSQL database clusters per service, separate logical databases on a shared PostgreSQL instance, or separate schemas?
   - *Recommendation*: Separate logical databases on a shared PostgreSQL instance for staging/development, moving to dedicated managed database instances (e.g. AWS RDS / Google Cloud SQL) for high-scale services (Jobs, Applications, Search).

2. **Unresolved: Kafka vs. Redis Pub/Sub for Real-Time Chat**:
   - *Status*: Open for decision in Module 36.
   - *Question*: Should real-time chat messages route through Kafka or Redis Pub/Sub?
   - *Recommendation*: Use Redis Pub/Sub for low-latency ephemeral chat presence and Kafka for durable InMail persistence.

