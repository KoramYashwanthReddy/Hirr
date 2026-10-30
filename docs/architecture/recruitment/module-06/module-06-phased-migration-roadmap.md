# HirrApp — Module 06 Deliverable 9: Phased Migration Roadmap

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 06 — Recruitment Microservices Architecture & Migration Strategy
- **Deliverable:** Deliverable 9 — Phased Migration Roadmap
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Role:** Enterprise Modernization Lead, Principal Architect
- **Status:** APPROVED / CANONICAL MIGRATION ROADMAP

### Executive Overview
This document specifies the progressive, 7-stage roadmap (Stages A through G) to evolve HirrApp from a monolithic architecture into a resilient, migration-ready recruitment platform. 

Every stage establishes clear prerequisites, detailed work packages, verifiable acceptance criteria, rollback checkpoints, and explicit **NO-GO conditions** that prevent premature or destabilizing extractions.

---

## 2. Master Phased Migration Sequence

```mermaid
graph TD
    StageA[Stage A: Modular Monolith Baseline - Phase 2] --> StageB[Stage B: Build & Runtime Independence - Phase 3]
    StageB --> StageC[Stage C: Data Ownership & Decoupling - Phase 3]
    StageC --> StageD[Stage D: Controlled Inter-Service Comms - Phase 4]
    StageD --> StageE[Stage E: First Extraction - Notification Worker - Phase 4]
    StageE --> StageF[Stage F: Progressive Extraction - Analytics & Offers - Phase 5]
    StageF --> StageG[Stage G: Complete Production Acceptance - Phase 5]
```

---

## 3. Detailed Stage Specifications

### Stage A: Establish the Modular Monolith Baseline (Roadmap Phase 2)
- **Objective:** Enforce strict domain encapsulation within the existing single Maven project.
- **Prerequisites:** Completion of Modules 01–05.
- **Work Packages:**
  1. Terminate direct status mutation in `HiringManagerController:394` (AUD-RISK-002); route all transitions through `RecruitmentWorkflowService`.
  2. Fix recruiter ownership filter bug in `InterviewServiceImpl:562` (AUD-RISK-003).
  3. Author forward database migration `V91_1` creating `job_offers` and adding `company_id` to `interviews` (AUD-RISK-001, AUD-RISK-005).
- **Acceptance Criteria:** `mvn test` passes cleanly; zero cross-package direct entity status mutations.
- **NO-GO Condition:** If any controller bypasses `RecruitmentWorkflowService` to mutate application status, halt extraction.

---

### Stage B: Establish Build & Runtime Independence (Roadmap Phase 3)
- **Objective:** Convert single Maven project to a Maven Multi-Module Monorepo.
- **Prerequisites:** Stage A complete and verified.
- **Work Packages:**
  1. Author root `pom.xml` with `<modules>`: `hyrrapp-common-contracts`, `hyrrapp-core-monolith`.
  2. Extract shared POJO DTOs and event envelopes into `hyrrapp-common-contracts` (zero JPA dependencies).
  3. Configure independent `Dockerfile` blueprints for future services.
- **Acceptance Criteria:** `hyrrapp-core-monolith` builds and packages independently without relying on parent source trees.
- **NO-GO Condition:** If `hyrrapp-common-contracts` imports Hibernate, JPA, or entity classes, fail build immediately.

---

### Stage C: Establish Authoritative Data Ownership (Roadmap Phase 3)
- **Objective:** Eliminate cross-domain JPA joins and establish single-writer tables.
- **Prerequisites:** Stage B complete.
- **Work Packages:**
  1. Replace `@ManyToOne User` and `JobPosting` in `JobApplication.java` with scalar `Long candidateId` and `Long jobId`.
  2. Implement `JobOffer` and `PreHireVerification` aggregates within the monolith.
  3. Grant dedicated schema-level database roles.
- **Acceptance Criteria:** No entity in `application` imports entities from `jobs` or `identity`.
- **NO-GO Condition:** If an application query requires a cross-domain write, abort decoupling.

---

### Stage D: Controlled Inter-Service Communication & Outbox (Roadmap Phase 4)
- **Objective:** Wire all recruitment state transitions to the Transactional Outbox.
- **Prerequisites:** Stage C complete.
- **Work Packages:**
  1. Inject `TransactionalOutboxService` into `RecruitmentWorkflowService` (AUD-RISK-004).
  2. Configure Resilience4j circuit breakers, connection timeouts, and bulkheads on all external calendar integrations.
  3. Deploy Redis Streams broker for asynchronous event delivery.
- **Acceptance Criteria:** All 16 canonical domain events generate `outbox_events` rows upon state transition.
- **NO-GO Condition:** If an external integration failure rolls back a committed recruitment database transaction, fail stage gate.

---

### Stage E: Extract the First Production Candidate — Notification Worker (Roadmap Phase 4)
- **Objective:** Extract `service-notification-worker` into an independently deployed container.
- **Justification (Scored 45/50 in Matrix):** Pure asynchronous event consumer; zero transactional database coupling; isolates high-latency SMTP I/O spikes from the core ATS API.
- **Work Packages:**
  1. Create `service-notification-worker` Maven module and independent Spring Boot main entry point.
  2. Author consumer listening to Redis Streams / Kafka topics.
  3. Deploy container on port 8081 with independent health check `/actuator/health`.
- **Acceptance Criteria:** Monolith no longer makes direct SMTP calls; notification delivery worker operates independently.
- **Rollback Checkpoint:** If worker fails, redirect event publisher back to monolith in-process email listener via feature flag.

---

### Stage F: Progressive Extraction — Analytics & Offers (Roadmap Phase 5)
- **Objective:** Extract read-heavy Analytics and compliance-sensitive Offer services.
- **Work Packages:**
  1. Deploy `service-analytics-readmodel` container backed by PostgreSQL read-replica.
  2. Extract `service-offer-management` container with dedicated database schema.
  3. Route ingress traffic via API Gateway namespaces.
- **Acceptance Criteria:** P95 response latency on recruiter Kanban loads drops below 150ms.

---

### Stage G: Production Acceptance & Certification (Roadmap Phase 5)
- **Objective:** Formal verification of independent builds, deployments, canary shifts, and rollbacks across all services.
- **Deliverables:** Complete verification evidence in Module 45.

