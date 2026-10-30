# HirrApp — Module 03 Deliverable F: Microservices Migration Readiness Assessment

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 03 — Non-Destructive Repository, Database & Migration Audit
- **Deliverable:** Deliverable F — Microservices Migration Readiness Assessment
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Audit Date:** October 2026
- **Auditor Role:** Principal Software Architect, Microservices Migration Specialist
- **Status:** APPROVED / CANONICAL AUDIT EVIDENCE

### Executive Overview
This assessment evaluates the architectural feasibility and operational readiness of decomposing HirrApp's recruitment domain from a modular monolith into independent microservices.

**Canonical Verdict:** **NOT CURRENTLY READY FOR DIRECT PHYSICAL MICROSERVICE EXTRACTION.**
While the codebase exhibits logical package modularity (`com.hyrrapp.modules.*`), tight coupling at the persistence layer (shared PostgreSQL database, cross-domain foreign keys, and direct JPA `@ManyToOne` entity references) makes immediate physical microservice extraction dangerous and counterproductive. Attempting to extract independent microservices today would produce a distributed monolith with severe network overhead, distributed transaction failures, and data inconsistency.

The recommended architectural path is:
1. **Modules 01–20:** Harden logical domain boundaries, establish clear DTO contracts, and eliminate direct entity references within the monolith.
2. **Modules 21–35:** Introduce asynchronous event publishing via `TransactionalOutboxService` for all cross-domain side effects.
3. **Module 06:** Author the comprehensive migration blueprint specifying the strangler fig migration sequence.

---

## 2. Evaluation Across 11 Microservices Readiness Dimensions

### 2.1 Dimension 1: Data Coupling & Foreign Key Dependencies
- **Status:** **HIGH COUPLING (Risk: High)**
- **Audit Evidence:** `job_applications` maintains direct PostgreSQL foreign keys to `job_postings(id)`, `companies(id)`, and `users(id)`. Deleting or cascading changes in one domain immediately locks rows across another domain.

### 2.2 Dimension 2: Database Topology (Shared Schema vs Database-Per-Service)
- **Status:** **SHARED SCHEMA (Risk: High)**
- **Audit Evidence:** All 31 modules reside within the single public schema in PostgreSQL 16. No logical schemas (`recruitment.*`, `interview.*`, `identity.*`) exist yet to enforce database-level access boundaries.

### 2.3 Dimension 3: Direct JPA Entity Associations
- **Status:** **TIGHT IN-MEMORY COUPLING (Risk: High)**
- **Audit Evidence:** `JobApplication.java` contains direct `@ManyToOne` references to `User` and `JobPosting`. Services access `application.getJobPosting().getTitle()` or `application.getUser().getEmail()` directly, creating lazy-loading runtime dependencies across modules.
- **Target Architecture:** Replace direct JPA associations with primitive ID references (`Long candidateId`, `Long jobId`) and explicit domain-boundary DTO adapters.

### 2.4 Dimension 4: Transactional Boundaries & Distributed Transactions
- **Status:** **MONOLITHIC ACID TRANSACTIONS (Risk: High)**
- **Audit Evidence:** Operations like `HiringManagerController.makeHiringDecision` execute under a single `@Transactional` boundary spanning `JobApplication`, notes updates, and status changes. Extracting microservices would require replacing ACID transactions with eventual consistency and Saga orchestrators.

### 2.5 Dimension 5: Event-Driven Communication
- **Status:** **PARTIALLY PREPARED (Risk: Medium)**
- **Audit Evidence:** HirrApp has a functional `TransactionalOutboxService` and Kafka-ready publisher structure, but recruitment workflows currently bypass it, relying on in-memory synchronous method calls.

### 2.6 Dimension 6: Shared Libraries & Common Models
- **Status:** **ACCEPTABLE (Risk: Low)**
- **Audit Evidence:** `com.hyrrapp.common` provides reusable utility classes (`ApiResponse`, `PageResponse`, `ResourceNotFoundException`). These can easily be published as an internal Maven artifact (`hyrrapp-common-core.jar`).

### 2.7 Dimension 7: Authentication & Token Propagation
- **Status:** **READY (Risk: Low)**
- **Audit Evidence:** Stateless HMAC-SHA512 JWT tokens encapsulate user ID, email, roles, and company ID. Any independent microservice can validate these tokens statelessly using the shared signing secret.

### 2.8 Dimension 8: Service-to-Service Contracts & API Gateway
- **Status:** **INITIAL SKELETON PRESENT (Risk: Medium)**
- **Audit Evidence:** A gateway package exists under `com.hyrrapp.gateway`, but currently acts as an internal routing layer. A full API Gateway (Spring Cloud Gateway or Kong) is not yet active in production.

### 2.9 Dimension 9: Operational & Deployment Complexity
- **Status:** **HIGH OPERATIONAL OVERHEAD IF SPLIT (Risk: High)**
- **Audit Evidence:** Currently packaged as a single 78MB JAR file deployed with standard Docker containers. Splitting into 6 recruitment microservices would multiply CI/CD pipelines, container images, port allocations, and Kubernetes pod management by 6x.

### 2.10 Dimension 10: Observability, Distributed Tracing & Logging
- **Status:** **MODERATE (Risk: Medium)**
- **Audit Evidence:** Correlation IDs are passed via `SafeHttpLoggingFilter` and `CorrelationFilter`, providing trace headers. Distributed tracing tools (OpenTelemetry, Micrometer Tracing, Zipkin/Jaeger) are partially configured.

### 2.11 Dimension 11: Data Consistency & Distributed Rollback (Saga)
- **Status:** **UNPREPARED (Risk: High)**
- **Audit Evidence:** No compensation transactions or Saga choreographies are implemented for recruitment workflows. If an offer creation succeeds in an offer service but notification fails in a notification service, no rollback occurs.

---

## 3. Summary Table 16.3: Microservices Migration Readiness Assessment

| Domain Boundary | Data Coupling Risk | Shared Entity References | Cross-Domain Transactions | Event-Driven Readiness | Service Extraction Complexity | Readiness Score (1-10) | Recommended Migration Phase |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Candidate Identity & Profile** | Low | `User` entity linked across all domains | Minimal | Medium | Medium | **7 / 10** | Phase 4 (Candidate Service) |
| **Job Management & Requisitions**| High | `JobPosting` referenced by applications & stages | Moderate | Medium | High | **5 / 10** | Phase 3 (Jobs Service) |
| **Application Pipeline** | Critical | Direct `@ManyToOne` to User, Job, Stage | High | Low | Very High | **4 / 10** | Phase 2 (Logical Modularization) |
| **Interview Coordination** | Moderate | Joined to `job_applications`, lacks `company_id` | Low | Medium | Medium | **6 / 10** | Phase 4 (Interview Service) |
| **Evaluation & Scorecards** | Low | Dual models (`candidate_evaluations`, `interview_evaluations`) | Low | Low | Medium | **6 / 10** | Phase 3 (Evaluation Service) |
| **Decisions & Offers** | High | Missing `job_offers` entity; direct status mutation in HM controller | High | Very Low | Very High | **3 / 10** | Phase 2 (Entity Foundation) |
| **Recruitment Analytics** | Low | Reads across all tables; needs read replica/data warehouse | None (Read-only) | Low | Low | **7 / 10** | Phase 5 (Analytics Service) |

---

## 4. Strategic Recommendations for Module 06 Migration Blueprint
1. **Preserve Monolith During Foundation:** Complete all functional recruitment features (Modules 04 through 35) within the existing modular monolith structure.
2. **Decouple JPA Entities First:** Replace all `@ManyToOne JobPosting` and `@ManyToOne User` in recruitment entities with scalar ID fields (`Long jobId`, `Long candidateUserId`) to break JPA persistence cycles.
3. **Eventify Cross-Domain Communication:** Wire all status transitions to `TransactionalOutboxService` before attempting physical microservice separation.
4. **Strangler Fig Migration:** In Module 06, architect the phased extraction starting with edge services (Analytics and Notifications) before extracting the core Pipeline service.
