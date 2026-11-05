# HirrApp — Module 05 Completion Report: Recruitment Domain Model, Service Boundaries & Data Ownership Architecture

## 1. Document Control & Metadata
- **Module Canonical Name:** Module 05 — Recruitment Domain Model, Service Boundaries & Data Ownership Architecture
- **Deliverable:** Deliverable H — Module 05 Final Completion Report
- **Project:** HirrApp Enterprise Recruitment Platform
- **Target Platform Version:** HirrApp 2.0 (50-Module Recruitment Roadmap)
- **Execution Date:** October 2026
- **Auditor Roles:** Principal Software Architect, Enterprise Domain-Driven Design (DDD) Architect, Senior Java 21/Spring Boot Engineer, PostgreSQL Database Architect, Microservices Specialist, DevSecOps Lead, QA Lead
- **Status:** **PASS / READY FOR MODULE 06**

---

## 2. Section A: Executive Summary

Module 05 of HirrApp's approved 50-module recruitment roadmap has established the definitive Domain-Driven Design (DDD) model, single-writer data ownership matrix, service boundary classifications, and architectural schematics for the recruitment platform.

**Current Architectural Baseline:**
HirrApp operates as a Maven-managed modular monolith in Java 21 / Spring Boot 3.3.3. While packages under `com.hyrrapp.modules.*` exhibit logical separation, the persistence layer suffers from tight JPA coupling (`@ManyToOne` entity graph traversals between `JobApplication`, `JobPosting`, and `User`), direct status mutation defects, and missing core entities (`JobOffer`).

**Target Architecture:**
The platform is architected as a **Modular Monolith** adhering to strict DDD Bounded Contexts. Direct cross-domain JPA references are replaced with scalar domain IDs (`candidateId`, `jobId`, `companyId`). State mutations are strictly encapsulated within a single-writer workflow engine (`RecruitmentWorkflowService`). All cross-domain side-effects are decoupled via `TransactionalOutboxService`, establishing a clean strangler fig migration path toward future independently deployable microservices.

---

## 3. Section B: Repository Evidence Inspected

The architecture is grounded directly in the inspected codebase:
1. `src/main/java/com/hyrrapp/modules/application/entity/JobApplication.java`
2. `src/main/java/com/hyrrapp/modules/application/entity/ApplicationStatus.java`
3. `src/main/java/com/hyrrapp/modules/application/entity/RecruitmentStage.java`
4. `src/main/java/com/hyrrapp/modules/application/entity/JobApplicationSubmissionLedger.java`
5. `src/main/java/com/hyrrapp/modules/application/controller/ApplicationPipelineController.java`
6. `src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java` (Inspected lines 381–398)
7. `src/main/java/com/hyrrapp/modules/interview/service/impl/InterviewServiceImpl.java` (Inspected line 562)
8. `src/main/java/com/hyrrapp/modules/recruitment/entity/JobScreeningCriteria.java`
9. `src/main/java/com/hyrrapp/modules/recruitment/entity/HiringDecision.java`
10. `src/main/java/com/hyrrapp/modules/company/service/CompanyAccessPolicyService.java`
11. `src/main/java/com/hyrrapp/modules/automation/service/TransactionalOutboxService.java`
12. `src/main/resources/db/manual/V68_1__job_application_lifecycle_enhancements.sql`
13. `src/main/resources/db/manual/V69_1__recruitment_pipeline_workflow.sql`
14. `src/main/resources/db/manual/V74_1__cumulative_job_application_submission_ledger.sql`
15. `src/main/resources/db/manual/V88_1__advanced_recruitment_workflows_screening_and_hiring_collaboration.sql`
16. Upstream audit deliverables in `docs/recruitment/` (Modules 01, 02, 03, and 04).

---

## 4. Section C: Authoritative Domain Ownership Summary

Single-writer data ownership has been formally established for all core recruitment records:
- **`JobApplication` & Status:** Authoritatively owned by `application` domain (`RecruitmentWorkflowService`). Direct setter mutation from other packages is strictly forbidden.
- **Pipeline Stages:** Authoritatively owned by `application` domain (`RecruitmentStageService`).
- **Screening Criteria & Rubrics:** Authoritatively owned by `recruitment` domain.
- **Interviews & Panelists:** Authoritatively owned by `interview` domain.
- **Scorecards & Evaluations:** Authoritatively owned by `interview` domain; locked upon submission (`is_locked = TRUE`).
- **Hiring Decisions:** Authoritatively owned by `recruitment` domain (`HiringCollaborationService`).
- **Job Offers & Versions:** Authoritatively owned by `offer` domain (`JobOfferService`).
- **Pre-Hire Verifications:** Authoritatively owned by `prehire` domain (`PreHireVerificationService`).
- **Recruitment Messages:** Authoritatively owned by `communications` domain.
- **Notifications:** Authoritatively owned by `notification` domain (asynchronous outbox worker).

---

## 5. Section D: Architectural Findings

1. **Direct JPA Coupling:** `JobApplication` currently navigates `@ManyToOne User` and `JobPosting`, which prevents independent compilation and schema evolution. Target design replaces these with scalar `Long candidateId` and `Long jobId`.
2. **Bypassed Decision Ledger (AUD-RISK-002):** `HiringManagerController.makeHiringDecision()` mutates `status` directly and writes notes as plain text, bypassing `hiring_decisions` table. Target design routes all decisions through `HiringCollaborationService`.
3. **Recruiter Query Defect (AUD-RISK-003):** `InterviewServiceImpl.searchInterviews()` hardcodes candidate ownership, causing recruiter queries to return 0 results. Target design introduces role-aware query branching.
4. **Missing Offer & Pre-Hire Domains (AUD-RISK-001):** Offer management and pre-hire background check models are completely missing in code. Target design introduces `JobOffer` and `PreHireVerification` aggregates.
5. **Dual-Write Hazard (AUD-RISK-004):** Core recruitment transitions bypass `TransactionalOutboxService`. Target design mandates transactional outbox event publishing on all state transitions.

---

## 6. Section E: Service Boundary Decisions

The 13 candidate services were evaluated against 12 architectural dimensions:
- **Modular Monolith Boundaries (In-Process Packages):**
  - `Application Management Service` (`com.hyrrapp.modules.application`)
  - `Screening & Assessment Service` (`com.hyrrapp.modules.recruitment`)
  - `Interview Management Service` (`com.hyrrapp.modules.interview`)
  - `Evaluation & Scorecard Service` (`com.hyrrapp.modules.interview`)
  - `Hiring Decision Service` (`com.hyrrapp.modules.recruitment`)
  - `Communication Service` (`com.hyrrapp.modules.communications`)
  - `Audit & Compliance Service` (`com.hyrrapp.modules.persistence`)
- **Kept Within Existing Modules:**
  - `Candidate Profile Service` (Kept with user/identity)
  - `Recruitment Pipeline Service` (Kept with application)
  - `Subscription Entitlement Service` (Kept with company access policy)
- **Separation Candidate:**
  - `Offer Management Service` (Implement in monolith Phase 3; future extraction Phase 5)
- **Future Independent Microservices (Asynchronous Edge Services):**
  - `Notification Delivery Service` (Phase 4: High I/O spike isolation)
  - `Recruitment Analytics Service` (Phase 4: Heavy read replica queries)

---

## 7. Section F: Database & Transaction Findings

- **Database Safety:** Host PostgreSQL port 5432 was strictly preserved. No tables were dropped or modified during this architecture module.
- **Transaction Model:** Core operations (Application submission, status advance, interview booking, scorecard submit, offer create) demand **Local ACID Atomicity** in PostgreSQL 16.
- **Concurrency Control:** `JobApplication.version` enforces optimistic locking; interview scheduling leverages exclusion locks to prevent double-booking.
- **Forward Migration Plan:** Schema evolution begins with `V91_1__job_offers_and_interview_tenant_enhancements.sql` in Module 11, adding `company_id` to `interviews` and creating `job_offers` and `job_offer_version_history`.

---

## 8. Section G: Integration & Event Architecture Findings

- **Event Publishing:** Outbox pattern backed by `outbox_events` table guarantees reliable, at-least-once message delivery.
- **Master Events Defined:** 16 canonical domain events specified with full deduplication, partitioning, and payload schemas.
- **Data Privacy & Redaction:** Event payloads strictly redact candidate contact PII and unmasked compensation figures.

---

## 9. Section H: Deliverables Generated

The following 8 canonical architectural deliverables have been authored in `docs/recruitment/`:

1. [`docs/recruitment/module-05-recruitment-domain-model.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-05-recruitment-domain-model.md) — Aggregate roots, business invariants, scalar identity decoupling.
2. [`docs/recruitment/module-05-domain-data-ownership-matrix.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-05-domain-data-ownership-matrix.md) — Authoritative ownership matrix across 22 business records.
3. [`docs/recruitment/module-05-service-boundary-assessment.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-05-service-boundary-assessment.md) — 13 candidate services evaluated across 12 dimensions.
4. [`docs/recruitment/module-05-transaction-consistency-boundaries.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-05-transaction-consistency-boundaries.md) — ACID atomic boundaries, concurrency locks, outbox integration.
5. [`docs/recruitment/module-05-domain-integration-and-event-map.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-05-domain-integration-and-event-map.md) — 16 canonical domain events, schemas, PII redaction rules.
6. [`docs/recruitment/module-05-current-and-target-architecture.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-05-current-and-target-architecture.md) — 6 complete Mermaid architectural diagrams.
7. [`docs/recruitment/module-05-domain-dependency-and-migration-plan.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-05-domain-dependency-and-migration-plan.md) — Phased migration directives, `V91_1` forward migration, backward compatibility.
8. [`docs/recruitment/module-05-completion-report.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-05-completion-report.md) — Canonical Module 05 completion report.

---

## 10. Section I: Open Decisions & Governance Alignment

- **Unresolved Business Decisions:** ZERO. All 8 upstream decisions (`REC-001` through `REC-008`) from Module 02 are completely incorporated into aggregate invariants.
- **Pending Architectural Tasks:** Coordinated hand-off to Module 06 (Microservices Migration Strategy) and Module 07 (Lifecycle & State Machine Architecture).

---

## 11. Section J: Validation & Safety Evidence

| Validation Check | Target / Command | Result | Safety Confirmation |
| :--- | :--- | :--- | :--- |
| **Git Working Tree** | `git status --short` | Preserved user changes; untracked docs isolated in `docs/recruitment/` | Zero user changes discarded |
| **PostgreSQL Port Safety** | Port `5432` inspection | **PRESERVED** | Port 5432 untouched |
| **Java 21 Compilation** | `.\mvnw.cmd test-compile` | **PASS** (627 test sources compiled cleanly) | Zero build errors |
| **Roadmap Invariant** | Exactly 50 modules preserved | **COMPLIANT** (Module 05 canonical name retained) | No Module 51 created |

---

## 12. Section K: Readiness Decision

### Readiness Decision: **READY**

**Justification:**
1. The domain model, aggregate roots, single-writer ownership rules, and transactional boundaries are exhaustively specified.
2. The modular monolith architecture protects the application from premature distributed complexity while providing clear seams for future extraction.
3. Host port 5432 and git working trees were completely preserved.
4. The platform is fully prepared to execute **Module 06: Recruitment Microservices Architecture & Migration Strategy**.

