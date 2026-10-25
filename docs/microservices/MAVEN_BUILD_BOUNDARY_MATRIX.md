# MAVEN MODULE BOUNDARY MATRIX

## HirrApp Microservices Migration — Module 05

**Version:** 1.0.0  
**Phase:** Phase B — Build Foundation & Shared Platform  
**Status:** ACTIVE & ENFORCED  

---

## 1. Overview & Classification Schema

The Maven Module Boundary Matrix defines the architectural identity, boundary invariants, persistence ownership, executable nature, and consumer relationships for every Maven module in HirrApp.

Modules are classified into two categories:
1. **Existing Modules:** Formally present in the repository, compiling and packaging under either the Monolith root build or the Microservices Aggregator reactor.
2. **Planned Target Modules:** Planned future services and contract libraries scheduled for incremental extraction in subsequent migration modules.

---

## 2. Existing Modules Boundary Matrix

| Module Name | Artifact Coordinates | Module Type | Primary Responsibility | Dependencies | Consumers | Executable? | Owns Persistence? | Contains Domain Logic? | Target Service Association | Current Status | Known Violations / Exceptions |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **HirrApp Monolith** | `com.hyrrapp:hyrrapp:0.0.1-SNAPSHOT` | Executable Application (`jar`) | Legacy core monolith; serves core REST APIs and hosts Vanilla JS frontend SPA assets | Spring Boot Starters (Web, Data JPA, Security, Mail, Actuator, Validation), PostgreSQL Driver, Flyway, Redis, Resilience4j, JWT | Browser clients, Frontend SPA, Mobile/External APIs | **YES** (`HyrrApplication.java`) | **YES** (Owns legacy schema on port 5432) | **YES** (Candidate, Jobs, Auth, Applications, Interviews) | Monolith Core (Source for strangulation) | **ACTIVE** (Compiles cleanly) | Broad monolith domain coupling; cross-domain foreign key constraints |
| **Microservices Aggregator** | `com.hyrrapp.services:hyrrapp-services-aggregator:0.0.1-SNAPSHOT` | Aggregator & Parent POM (`pom`) | Reactor build coordination, version centralization, dependency management, and lifecycle execution | None directly; aggregates child modules | Build system (`mvnw -f services/pom.xml`) | **NO** (Packaging `pom`) | **NO** | **NO** | Build Infrastructure | **ACTIVE** (Compiles cleanly) | None |
| **HirrApp Common** | `com.hyrrapp.services:hyrrapp-common:0.0.1-SNAPSHOT` | Shared Platform Library (`jar`) | Reusable platform mechanisms: Event envelopes, cryptographic HMAC signatures, replay guards, circuit breakers, retry policies, correlation filters | Spring Web, Spring Security, Jackson, Micrometer, Resilience4j | `hyrrapp-gateway`, `hyrrapp-notification-service`, `hyrrapp-billing-service` | **NO** (Plain library jar; no repackaging) | **NO** (Zero JPA entities, zero repositories) | **NO** (Only cross-cutting platform infrastructure) | Cross-Cutting Platform | **ACTIVE** (100% test pass: 34/34 tests) | None |
| **HirrApp Gateway Service** | `com.hyrrapp.services:hyrrapp-gateway:0.0.1-SNAPSHOT` | Executable Microservice (`jar`) | Edge routing, reverse proxying, header sanitization, external JWT validation, HMAC egress signing, downstream circuit breaking | `hyrrapp-common`, Spring Boot Starter Web, Actuator, Resilience4j | External clients, Browser SPA | **YES** (`GatewayServiceApplication.java`) | **NO** (Stateless routing engine) | **NO** (Edge proxying and routing only) | Service 00: Edge Gateway (`:8081`) | **ACTIVE** (100% test pass: 6/6 tests) | None |
| **HirrApp Notification Service** | `com.hyrrapp.services:hyrrapp-notification-service:0.0.1-SNAPSHOT` | Executable Microservice (`jar`) | Asynchronous notification delivery, candidate email notifications, webhook dispatch, notification inbox persistence | `hyrrapp-common`, Spring Boot Starter Web, Data JPA, PostgreSQL/H2, Actuator | Gateway, Event Bus (Kafka/Internal HTTP) | **YES** (`NotificationServiceApplication.java`) | **YES** (Owns `notification_db` tables: `notifications`, `webhook_subscriptions`) | **YES** (Notification & delivery domain) | Service 07: Notifications & Email (`:8082`) | **ACTIVE** (100% test pass: 4/4 tests) | None |
| **HirrApp Billing Service** | `com.hyrrapp.services:hyrrapp-billing-service:0.0.1-SNAPSHOT` | Executable Microservice (`jar`) | Commercial subscriptions, pricing plans, Stripe webhook ingestion, invoice generation, entitlement validation | `hyrrapp-common`, Spring Boot Starter Web, Data JPA, PostgreSQL/H2, Actuator | Gateway, Internal Services (Entitlement queries) | **YES** (`BillingServiceApplication.java`) | **YES** (Owns `billing_db` tables: `subscription_plans`, `company_subscriptions`, `invoices`, `payments`) | **YES** (Billing & commercial domain) | Service 10: Billing & Entitlements (`:8083`) | **ACTIVE** (100% test pass: 7/7 tests) | None |

---

## 3. Planned Target Modules Matrix (Phase B through Phase D)

The following modules represent the target microservices roadmap. They are **NOT** yet declared as physical POM files in Module 05 to prevent premature skeleton proliferation:

| Target Module Name | Planned Coordinates | Module Type | Target Milestone | Intended Scope & Domain Responsibility | Persistence Model | Shared Contracts Dependency |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **HirrApp Shared Contracts** | `com.hyrrapp.contracts:hyrrapp-shared-contracts` | Pure Java Library (`jar`) | **Module 06** | Versioned API DTOs, Kafka domain event schemas (`EventEnvelope<T>`), validation constraints, error codes | **ZERO PERSISTENCE** (Zero JPA, zero SQL) | Self-contained contract root |
| **HirrApp Identity Service** | `com.hyrrapp.services:hyrrapp-identity-service` | Executable Service (`jar`) | Module 07/08 | User authentication, token issuance, password resets, MFA, IAM permissions | Owns `identity_db` (users, credentials, roles) | Consumes `hyrrapp-shared-contracts` |
| **HirrApp Profile Service** | `com.hyrrapp.services:hyrrapp-profile-service` | Executable Service (`jar`) | Module 09 | Candidate resumes, skills, experience, education, portfolio | Owns `profile_db` (candidate profiles, resumes) | Consumes `hyrrapp-shared-contracts` |
| **HirrApp Company & Workspace Service** | `com.hyrrapp.services:hyrrapp-company-service` | Executable Service (`jar`) | Module 10 | Company profiles, multi-tenant workspace isolation, team members | Owns `company_db` (companies, workspaces) | Consumes `hyrrapp-shared-contracts` |
| **HirrApp Job Service** | `com.hyrrapp.services:hyrrapp-job-service` | Executable Service (`jar`) | Module 11/12 | Job requisitions, postings, **Dynamic Job Form Engine schemas** | Owns `job_db` (`jobs`, `job_forms`, `form_versions`) | Consumes `hyrrapp-shared-contracts` |
| **HirrApp Application Service** | `com.hyrrapp.services:hyrrapp-application-service` | Executable Service (`jar`) | Module 13/14 | Candidate applications, submission snapshots, form answer ledgers | Owns `application_db` (`applications`, `answers`) | Consumes `hyrrapp-shared-contracts` |
| **HirrApp Interview Service** | `com.hyrrapp.services:hyrrapp-interview-service` | Executable Service (`jar`) | Module 15/16 | Interview scheduling, interviewer availability, scorecard rubrics | Owns `interview_db` (`interviews`, `scorecards`) | Consumes `hyrrapp-shared-contracts` |
| **HirrApp Social Service** | `com.hyrrapp.services:hyrrapp-social-service` | Executable Service (`jar`) | Module 17/18 | Connections, messaging, networking feed, user activity posts | Owns `social_db` (`connections`, `messages`, `posts`) | Consumes `hyrrapp-shared-contracts` |
| **HirrApp Recommendation Service** | `com.hyrrapp.services:hyrrapp-recommendation-service` | Executable Service (`jar`) | Module 19/20 | Job-to-candidate matching, candidate-to-job matching, ranking | Owns `recommendation_db` (match scores, vectors) | Consumes `hyrrapp-shared-contracts` |
| **HirrApp Governance Service** | `com.hyrrapp.services:hyrrapp-governance-service` | Executable Service (`jar`) | Module 21/22 | Platform audit logs, compliance policies, data retention, GDPR | Owns `governance_db` (audit ledgers, compliance) | Consumes `hyrrapp-shared-contracts` |
| **HirrApp Search Service** | `com.hyrrapp.services:hyrrapp-search-service` | Executable Service (`jar`) | Module 23/24 | Full-text indexing, candidate searching, job search filtering | Owns `search_db` / Elasticsearch / OpenSearch | Consumes `hyrrapp-shared-contracts` |
| **HirrApp Analytics Service** | `com.hyrrapp.services:hyrrapp-analytics-service` | Executable Service (`jar`) | Module 25/26 | Platform usage metrics, hiring funnel analytics, reporting dashboards | Owns `analytics_db` / ClickHouse / TimescaleDB | Consumes `hyrrapp-shared-contracts` |

---

## 4. Architectural Boundary Invariants

1. **Packaging Enforcement:**
   * Libraries (`hyrrapp-common`, future `hyrrapp-shared-contracts`) MUST produce standard library jars without Spring Boot boot-inf nested repackaging.
   * Executable microservices MUST include `spring-boot-maven-plugin` with `repackage` goal to build runnable fat jars.
2. **Database Boundary Enforcement:**
   * No module may declare JPA entities belonging to another service's domain.
   * No module may share a physical JDBC connection or direct database link with another service's database.
3. **Circular Dependency Check:**
   * The dependency graph is strictly a Directed Acyclic Graph (DAG). Maven reactor ordering guarantees:
     `hyrrapp-services-aggregator -> hyrrapp-common -> hyrrapp-gateway -> hyrrapp-notification-service -> hyrrapp-billing-service`.
