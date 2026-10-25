# Domain Boundary & Microservices Architecture Decision Records (ADRs)
## Formal Architecture Decision Log for HirrApp Microservices Migration

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** MIGRATION-DELIVERABLE-05  
**Module:** 02 of 50 — Domain Boundaries & Single-Writer Ownership  
**Date:** 2026-10-24  

---

## Index of Architecture Decision Records

1. [ADR-001: Strict Single-Writer Ownership Across All 13 Microservices](#adr-001-strict-single-writer-ownership-across-all-13-microservices)
2. [ADR-002: Elimination of Cross-Domain JPA Entity Graphs in Favor of Scalar Identifiers](#adr-002-elimination-of-cross-domain-jpa-entity-graphs-in-favor-of-scalar-identifiers)
3. [ADR-003: Dynamic Job Form Engine Boundary: Job Schema Ownership vs Application Answer Ownership](#adr-003-dynamic-job-form-engine-boundary-job-schema-ownership-vs-application-answer-ownership)
4. [ADR-004: Dual-Write Elimination via Transactional Outbox and Apache Kafka](#adr-004-dual-write-elimination-via-transactional-outbox-and-apache-kafka)
5. [ADR-005: Decentralized RBAC & JWT Claims Propagation via API Gateway](#adr-005-decentralized-rbac--jwt-claims-propagation-via-api-gateway)
6. [ADR-006: Consolidation of Duplicate Entities in SuperAdmin Package](#adr-006-consolidation-of-duplicate-entities-in-superadmin-package)
7. [ADR-007: Event-Driven Materialized Views for Search & Recommendations vs Direct Joins](#adr-007-event-driven-materialized-views-for-search--recommendations-vs-direct-joins)
8. [ADR-008: Strangler Fig Migration Sequencing: Leaf Services First](#adr-008-strangler-fig-migration-sequencing-leaf-services-first)

---

### ADR-001: Strict Single-Writer Ownership Across All 13 Microservices

- **Status:** Accepted (Architecture Standard)
- **Context:**
  In the current monolith, tables such as `users`, `companies`, and `job_applications` are directly queried and updated from multiple Spring modules (`superadmin`, `application`, `company`, `jobs`). In a microservices architecture, shared databases create tight coupling, uncoordinated schema migrations, and race conditions.
- **Decision:**
  Each business aggregate must have exactly one authoritative service that controls its lifecycle and physical database tables. All other services requiring data from an aggregate must consume it via:
  1. Synchronous REST APIs (read-only point-in-time checks).
  2. Asynchronous Domain Events via Kafka (eventual consistency projections).
  3. Context headers injected by the API Gateway (`X-Auth-User-Id`, `X-Auth-User-Role`).
  No service may ever connect to or issue SQL queries against another service's private PostgreSQL database.
- **Evidence:**
  `com.hyrrapp.modules.superadmin.controller.*` currently calls repositories of `user`, `company`, and `job` directly.
- **Alternatives Considered:**
  - *Shared Database with Schema Isolation (Multi-schema PostgreSQL):* Rejected. Fails to enforce service autonomy, encourages sneaky cross-schema SQL joins, and prevents independent database scaling.
- **Consequences:**
  - Microservices can be deployed, scaled, and backed up independently.
  - Transactions spanning multiple services must use Saga patterns and eventual consistency instead of ACID transactions.
- **Follow-up Modules:** Module 03 (Contracts), Module 04 (Data Separation).

---

### ADR-002: Elimination of Cross-Domain JPA Entity Graphs in Favor of Scalar Identifiers

- **Status:** Accepted (Implementation Standard)
- **Context:**
  Several entity classes contain `@ManyToOne` or `@OneToOne` associations across proposed domain boundaries. For example:
  - `CompanyMember` references `User` and `Company`.
  - `JobApplication` references `User` (candidate) and `User` (assigned recruiter).
  - `Interview` references `JobApplication`.
  Hibernate requires all participating entity tables to reside within the same database session, which physically prevents schema extraction.
- **Decision:**
  All cross-domain entity associations must be converted to scalar surrogate keys:
  - `private User user;` -> `private Long userId;`
  - `private Company company;` -> `private Long companyId;`
  - `private JobPosting job;` -> `private Long jobId;`
  - `private JobApplication application;` -> `private Long applicationId;`
  Intra-domain entity relationships (e.g., `JobPosting` to `JobRequirement`, or `Company` to `CompanyLocation`) will remain intact.
- **Evidence:**
  `com.hyrrapp.modules.company.entity.CompanyMember:33-39`, `com.hyrrapp.modules.user.entity.UserProfile:22-26`.
- **Alternatives Considered:**
  - *Keep JPA entities with read-only `@NotFound(action = IGNORE)`:* Rejected. Still requires shared tables and violates schema isolation.
- **Consequences:**
  Eliminates lazy loading across domains; requires explicit service calls or event-driven read caches when enriched data is needed.
- **Follow-up Modules:** Module 06 (Job Service), Module 07 (Identity/Company Service).

---

### ADR-003: Dynamic Job Form Engine Boundary: Job Schema Ownership vs Application Answer Ownership

- **Status:** Accepted (Domain Architecture)
- **Context:**
  The Dynamic Job Form Engine (`job_forms`, `job_form_versions`) defines dynamic candidate screening questionnaires. Both the Job and Application domains participate in the form lifecycle: recruiters configure questions when creating a job; candidates answer those questions when applying.
- **Decision:**
  1. `hyrrapp-job-service` authoritatively owns `job_forms`, `job_form_versions`, question schemas, field types, validation rules, conditional logic, and version publication.
  2. Published versions (`JobFormVersion`) are strictly **IMMUTABLE**. Once published, a version's schema cannot be altered or deleted.
  3. `hyrrapp-application-service` authoritatively owns candidate submissions. It stores `form_version_id` (scalar FK to the schema used) and `form_answers_json` (immutable candidate answer snapshot).
  4. Candidate submission validation is performed server-side by `hyrrapp-job-service` via an internal REST API (`POST /internal/v1/jobs/{id}/form-schema/validate`).
- **Evidence:**
  `com.hyrrapp.modules.jobs.form.entity.JobFormVersion:45`, `com.hyrrapp.modules.application.entity.JobApplication:87-91`.
- **Alternatives Considered:**
  - *Application Service owns Form Definitions:* Rejected. Form definitions are configured by recruiters as part of job requisition creation, which belongs squarely in the Job domain.
- **Consequences:**
  Candidate answers are protected from retroactive changes when recruiters update job questions. Clean API contract between Job and Application services.
- **Follow-up Modules:** Module 03 (API Contracts), Module 06 (Job Service Implementation).

---

### ADR-004: Dual-Write Elimination via Transactional Outbox and Apache Kafka

- **Status:** Accepted (Reliability Pattern)
- **Context:**
  In microservices, updating a database and publishing a message to a broker (e.g., Kafka) is a distributed transaction. If the database commit succeeds but the message publish fails (network glitch, broker reboot), the system enters a corrupted, out-of-sync state.
- **Decision:**
  Implement the **Transactional Outbox Pattern** in all 13 microservices:
  1. The business record and the outbox event row are written in the *exact same local PostgreSQL transaction*.
  2. An asynchronous worker (`OutboxEventPublisher`) reads pending events using `SELECT ... FOR UPDATE SKIP LOCKED` and publishes them to Apache Kafka.
  3. Consumer services maintain an idempotent `consumer_inbox` table to guarantee exactly-once processing semantics despite at-least-once transport.
- **Evidence:**
  `JobApplicationServiceImpl:688` currently triggers in-process Spring events; if extracted, network calls to an external broker could fail after DB commit.
- **Alternatives Considered:**
  - *Two-Phase Commit (XA/2PC):* Rejected. Poor performance, low availability, unsupported by modern cloud databases and Kafka.
  - *Direct Kafka publishing inside Spring `@Transactional`:* Rejected. Vulnerable to dual-write failures on network partitions.
- **Consequences:**
  Guarantees zero event loss across all inter-service integrations.
- **Follow-up Modules:** Module 05 (Event Broker & Outbox Infrastructure).

---

### ADR-005: Decentralized RBAC & JWT Claims Propagation via API Gateway

- **Status:** Accepted (Security Architecture)
- **Context:**
  Currently, every Spring request in the monolith evaluates Spring Security filters by looking up the `User` entity and roles from the database. In microservices, having 12 downstream services query `hyrrapp-identity-service` on every single HTTP request would create an unacceptable network bottleneck.
- **Decision:**
  1. `hyrrapp-gateway` validates the asymmetric JWT signature (using public keys provided by Identity Service).
  2. Gateway extracts verified claims and propagates them downstream via standardized HTTP headers:
     - `X-Auth-User-Id`: Subject ID (`Long`)
     - `X-Auth-User-Email`: Candidate/User email
     - `X-Auth-User-Role`: Platform role (`ADMIN`, `RECRUITER`, `CANDIDATE`, etc.)
     - `X-Auth-Company-Id`: Active company context (if recruiter/company admin)
  3. Downstream services do NOT query the database to verify identity. They trust headers signed or stripped/injected exclusively by the gateway.
- **Evidence:**
  Gateway routes defined in `docker-compose.microservices.yml` and `hyrrapp-gateway/src/main/resources/application.yml`.
- **Alternatives Considered:**
  - *Every service validates JWT with DB lookup:* Rejected. Triples latency and overburdens Identity database.
- **Consequences:**
  Downstream services remain stateless and fast; identity lookup network traffic drops to zero during request execution.
- **Follow-up Modules:** Module 07 (Gateway and Identity Hardening).

---

### ADR-006: Consolidation of Duplicate Entities in SuperAdmin Package

- **Status:** Accepted (Refactoring Prerequisite)
- **Context:**
  Inspection revealed that `com.hyrrapp.modules.superadmin.entity.JobPosting` and `com.hyrrapp.modules.superadmin.entity.Company` are duplicate entity definitions mirroring `com.hyrrapp.modules.jobs.entity.JobPosting` and `com.hyrrapp.modules.company.entity.Company`.
- **Decision:**
  Consolidate and eliminate duplicate entity declarations in `superadmin`. SuperAdmin views will consume standard domain APIs or query governance read models rather than mapping their own duplicate JPA entity definitions over other domains' tables.
- **Evidence:**
  `src/main/java/com/hyrrapp/modules/superadmin/entity/JobPosting.java` and `Company.java`.
- **Alternatives Considered:**
  - *Retain duplicate entities:* Rejected. Schema changes in `jobs` break `superadmin` silently.
- **Consequences:**
  Prevents ORM mapping conflicts and establishes single source of truth for entity schemas.
- **Follow-up Modules:** Module 14 (Super Admin & Governance Service).

---

### ADR-007: Event-Driven Materialized Views for Search & Recommendations vs Direct Joins

- **Status:** Accepted (Scalability Pattern)
- **Context:**
  Recruiter candidate search and job recommendations currently rely on PostgreSQL SQL queries joining `users`, `user_profiles`, `skills`, and `job_postings`. In microservices, these tables reside in separate databases.
- **Decision:**
  1. `hyrrapp-search-service` consumes `JobPublishedEvent` and `ProfileUpdatedEvent` from Kafka, indexing denormalized documents into Elasticsearch / OpenSearch.
  2. `hyrrapp-recommendation-service` consumes the same events and maintains local vector embeddings / score matrices.
  3. Neither service ever performs cross-database queries or synchronous bulk REST requests.
- **Evidence:**
  Current monolith queries in `com.hyrrapp.modules.recommendation.service` join across multiple package tables.
- **Alternatives Considered:**
  - *Distributed Cross-Database Joins via Presto/Trino:* Rejected. Excessive infrastructure complexity for transactional application traffic.
- **Consequences:**
  Search and recommendation queries are decoupled from operational transactional load. Sub-millisecond search latencies.
- **Follow-up Modules:** Module 10 (Recommendation Service), Module 12 (Search Service).

---

### ADR-008: Strangler Fig Migration Sequencing: Leaf Services First

- **Status:** Accepted (Migration Strategy)
- **Context:**
  Extracting highly-coupled core services (like Jobs or Applications) first introduces severe risk to live platform operations.
- **Decision:**
  Follow an evidence-based Strangler Fig extraction sequence:
  - **Phase 1: Gateway & Core IAM (P0):** `hyrrapp-gateway`, `hyrrapp-identity-service`.
  - **Phase 2: Leaf & Asynchronous Consumers (P1):** `hyrrapp-notification-service`, `hyrrapp-billing-service`.
  - **Phase 3: Core Domain Extraction (P2):** `hyrrapp-company-service`, `hyrrapp-profile-service`, `hyrrapp-job-service`.
  - **Phase 4: Complex Workflow & Query Services (P3):** `hyrrapp-application-service`, `hyrrapp-interview-service`, `hyrrapp-recommendation-service`, `hyrrapp-search-service`, `hyrrapp-social-service`, `hyrrapp-governance-service`.
- **Evidence:**
  Dependency analysis in `DOMAIN_DEPENDENCY_MATRIX.md`. Notification and Billing have minimal incoming synchronous dependencies.
- **Alternatives Considered:**
  - *Big Bang Migration:* Rejected. High probability of downtime, data corruption, and business disruption.
- **Consequences:**
  Features remain fully operational throughout migration. Low-risk services validate the pipeline and infrastructure first.
- **Follow-up Modules:** Modules 06 through 15.
