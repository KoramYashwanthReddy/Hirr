# HirrApp — Module 05 Deliverable G: Domain Dependency & Migration Plan

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 05 — Recruitment Domain Model, Service Boundaries & Data Ownership Architecture
- **Deliverable:** Deliverable G — Domain Dependency & Migration Plan
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Roles:** Principal Software Architect, Migration Specialist, Database Architect
- **Status:** APPROVED / CANONICAL MIGRATION BLUEPRINT

### Executive Overview
This document delivers an actionable, risk-managed migration plan to transition HirrApp's recruitment subsystem from its current tightly-coupled state to the target modular monolith architecture, while establishing prerequisites for future microservices extraction.

The migration strictly enforces zero downtime, non-destructive database evolution, preservation of host port 5432, and continuous backward compatibility across all 50 roadmap modules.

---

## 2. Architectural Migration Sequence & Phased Roadmap

```mermaid
graph TD
    subgraph Step 1: Database Foundation & Decoupling (Modules 11 - 13)
        M1[V91_1 Migration: Create job_offers & add company_id to interviews]
        M2[Decouple JPA Entities: Replace User/Job entities with scalar IDs in DTOs]
    end

    subgraph Step 2: Core State Machine & Decision Unification (Modules 14, 21, 24)
        M3[Fix InterviewServiceImpl recruiter search bug AUD-RISK-003]
        M4[Refactor HiringManagerController:394 to use HiringCollaborationService AUD-RISK-002]
        M5[Centralize State Machine in RecruitmentWorkflowService]
    end

    subgraph Step 3: Offer & Pre-Hire Delivery (Modules 25 - 27)
        M6[Author JobOffer aggregate, repository, and service layer]
        M7[Author PreHireVerification aggregate and clearance gates REC-005]
    end

    subgraph Step 4: Transactional Outbox Integration (Modules 28 - 30)
        M8[Wire all recruitment lifecycle transitions to TransactionalOutboxService AUD-RISK-004]
        M9[Deploy asynchronous notification & calendar workers]
    end

    M1 --> M3
    M2 --> M4
    M3 --> M5
    M4 --> M5
    M5 --> M6
    M6 --> M7
    M7 --> M8
    M8 --> M9
```

---

## 3. Detailed Step-by-Step Migration Directives

### 3.1 Step 1: Forward Database Migration (`V91_1`)
- **Prerequisite:** Preserving PostgreSQL port 5432; testing via in-memory H2 or container port 5433.
- **Migration Script:** `src/main/resources/db/manual/V91_1__job_offers_and_interview_tenant_enhancements.sql`.
- **Target Schema Actions:**
  1. Add `company_id BIGINT` and index `idx_interviews_company` to `interviews` table.
  2. Create `job_offers` table with columns: `id`, `application_id`, `company_id`, `version`, `base_salary`, `currency`, `signing_bonus`, `equity_shares`, `status`, `expires_at`, `created_at`, `updated_at`.
  3. Create `job_offer_version_history` table for historical audit snapshots.
  4. Add foreign keys `fk_job_offers_application` and `fk_job_offers_company` with `ON DELETE CASCADE`.
- **Downstream Module:** Module 11 (Recruitment Domain Foundation & Database Integrity Implementation).

### 3.2 Step 2: Recruiter Search Predicate Remediation
- **Target Class:** `src/main/java/com/hyrrapp/modules/interview/service/impl/InterviewServiceImpl.java` (Line 562).
- **Remediation:** Replace hardcoded candidate check with role-aware predicate:
  ```java
  if (currentUser.hasRole("RECRUITER") || currentUser.hasRole("HIRING_MANAGER")) {
      predicates.add(cb.equal(root.get("companyId"), currentUser.getCompanyId()));
  } else {
      predicates.add(cb.equal(root.get("application").get("user").get("id"), currentUser.getId()));
  }
  ```
- **Downstream Module:** Module 21 (Interview Scheduling, Availability & Conflict Detection).

### 3.3 Step 3: Elimination of Direct Status Mutation in `HiringManagerController`
- **Target Class:** `src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java` (Lines 394–398).
- **Remediation:** Delete direct `application.setStatus()` call; inject `HiringCollaborationService` and delegate:
  ```java
  HiringDecision decision = hiringCollaborationService.recordDecision(
      id, request.getStatus(), request.getFeedback(), userPrincipal.getId()
  );
  recruitmentWorkflowService.transitionStatus(id, resolveTargetStatus(request.getStatus()), userPrincipal.getUsername());
  ```
- **Downstream Module:** Module 24 (Hiring Decision, Approval Workflow & Decision Consistency Engine).

### 3.4 Step 4: Transactional Outbox Wiring for Recruitment Lifecycle
- **Target Classes:** `RecruitmentWorkflowService.java`, `InterviewServiceImpl.java`.
- **Remediation:** Inject `TransactionalOutboxService`. After persisting state changes in local database transaction, insert domain events into `outbox_events` (AUD-RISK-004):
  ```java
  transactionalOutboxService.publishEvent(
      "RECRUITMENT.APPLICATION.STAGE_CHANGED",
      application.getId().toString(),
      eventPayload
  );
  ```
- **Downstream Module:** Module 29 (Recruitment Transactional Outbox & Reliable Event Publishing).

### 3.5 Step 5: Entity Decoupling & Scalar Domain Identifiers
- **Target Pattern:** In `JobApplication.java`, transition from eager/lazy `@ManyToOne` joins to scalar IDs for cross-domain boundaries:
  - Keep `Long candidateId` instead of loading entire `User` object.
  - Keep `Long jobId` instead of loading entire `JobPosting` object.
- **Backward Compatibility:** Provide helper getter methods (`getJobId()`, `getCandidateId()`) during transitional phases so legacy code continues functioning without compilation breakages.

---

## 4. Architectural Compatibility & Fallback Protocols

1. **Database Backward Compatibility:**
   - No columns will be renamed or dropped.
   - Any new columns introduced (e.g. `company_id` on `interviews`) will be nullable or provide safe default values.
2. **REST API Contract Preservation:**
   - Existing endpoints (e.g. `/api/applications`, `/api/applications/pipeline/{jobId}`) retain exact JSON response structures.
   - New capabilities (Offer Management, Pre-Hire) introduce dedicated versioned endpoints (`/api/offers/v1/**`).
3. **Rollback Strategy:**
   - If a new feature experiences failure in production, the modular monolith architecture allows feature-flag disabling via `com.hyrrapp.modules.featureflag` without requiring rollbacks of the entire deployment JAR.

