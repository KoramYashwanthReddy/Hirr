# HirrApp — Module 03 Deliverable G: Risk & Remediation Register

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 03 — Non-Destructive Repository, Database & Migration Audit
- **Deliverable:** Deliverable G — Risk & Remediation Register
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Audit Date:** October 2026
- **Auditor Role:** Principal Software Architect, DevSecOps Lead, Risk Governance Lead
- **Status:** APPROVED / CANONICAL AUDIT EVIDENCE

### Executive Overview
This register catalogs all architectural vulnerabilities, defects, schema gaps, security risks, and operational impediments discovered during the comprehensive non-destructive audit of HirrApp's recruitment system. Every finding is assigned a unique identifier, an objective severity rating, concrete code evidence, an analysis of the affected roadmap modules, and an actionable remediation specification.

---

## 2. In-Depth Audit Findings & Remediation Specifications

### Finding AUD-RISK-001: Missing `job_offers` Entity and Database Table
- **Category:** Database Schema & Domain Modeling
- **Severity:** **HIGH**
- **Description:** `ApplicationStatus.OFFER` is an active enum state in `com.hyrrapp.modules.application.entity.ApplicationStatus`, but no corresponding `JobOffer` entity or `job_offers` PostgreSQL table exists. 
- **Impact:** Attempting to issue offers forces compensation packages, start dates, expiration timers, and signoff records into unstructured text columns or unverified status shifts, preventing enterprise offer management.
- **Evidence:** Codebase scan reveals zero occurrences of `@Table(name = "job_offers")` or `JobOfferRepository.java`.
- **Root Cause:** Early prototypes treated `OFFER` as an application status flag rather than a distinct domain entity with a lifecycle.
- **Impacted Modules:** Module 04, Module 33, Module 34, Module 35.
- **Remediation Action:** Create `V91_1__job_offers_and_contracts.sql` migration and author `JobOffer` entity with status, salary, equity, expiration, and audit fields in Module 04 / Module 33.

---

### Finding AUD-RISK-002: Direct Status Mutation in `HiringManagerController`
- **Category:** Backend Architecture & Data Integrity
- **Severity:** **HIGH**
- **Description:** `HiringManagerController.makeHiringDecision()` directly executes `application.setStatus(request.getStatus())` and formats notes into a plain-text string, completely bypassing the `hiring_decisions` table and collaborative consensus workflow.
- **Impact:** Undermines auditability, circumvents validation guards in `RecruitmentWorkflowService`, and prevents structured analytics on hiring decisions and rejection reasons.
- **Evidence:** `src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:394-398`.
- **Root Cause:** Rapid frontend-backend wiring in Module 28 that skipped the centralized workflow engine.
- **Impacted Modules:** Module 24, Module 28, Module 31.
- **Remediation Action:** Refactor `makeHiringDecision()` in Module 31 to invoke `HiringCollaborationService.recordDecision()` and delegate status updates to the state machine.

---

### Finding AUD-RISK-003: Recruiter Scoping Defect in `InterviewServiceImpl.searchInterviews`
- **Category:** Functional Defect & Multi-Tenancy Scoping
- **Severity:** **HIGH**
- **Description:** The search predicate in `InterviewServiceImpl.searchInterviews()` asserts `application.user.id == user.getId()`, where `user` is resolved from the caller's email.
- **Impact:** When a recruiter or hiring manager invokes the endpoint, `user.getId()` evaluates to the recruiter, comparing recruiter ID against candidate ID. This causes the search to return 0 results for recruiters.
- **Evidence:** `src/main/java/com/hyrrapp/modules/interview/service/impl/InterviewServiceImpl.java:562`.
- **Root Cause:** Endpoint was initially authored for candidate self-service without role branching.
- **Impacted Modules:** Module 25 (Interview Scheduling), Module 29 (Recruiter Dashboard).
- **Remediation Action:** Branch predicate logic based on principal roles: if `ROLE_RECRUITER` or `ROLE_HIRING_MANAGER`, filter by `application.companyId`; if `ROLE_USER`, filter by candidate ownership.

---

### Finding AUD-RISK-004: Dual-Write Risk from Bypassing Transactional Outbox
- **Category:** Reliability & Distributed Consistency
- **Severity:** **MEDIUM**
- **Description:** Status transitions and interview events in `application` and `recruitment` modules do not publish through `TransactionalOutboxService`, using synchronous or in-memory Spring events instead.
- **Impact:** If external notifications (SMTP email, calendar invite) fail or if the server terminates abruptly, events are lost permanently, causing inconsistencies between database state and candidate notifications.
- **Evidence:** Zero references to `TransactionalOutboxService` inside `com.hyrrapp.modules.application` or `com.hyrrapp.modules.recruitment`.
- **Root Cause:** Outbox infrastructure was developed in `automation` module but never wired into core recruitment services.
- **Impacted Modules:** Module 24, Module 25, Module 30, Module 34.
- **Remediation Action:** Mandate that all recruitment lifecycle state transitions write domain events to `TransactionalOutboxService` in Module 24.

---

### Finding AUD-RISK-005: Absence of Denormalized `company_id` on `interviews` Table
- **Category:** Database Architecture & Query Performance
- **Severity:** **MEDIUM**
- **Description:** The `interviews` table does not contain a direct `company_id` column. Tenant filtering requires joining against `job_applications` and `job_postings`.
- **Impact:** Deep join overhead on high-frequency calendar queries, increasing slow-query risks and complicating row-level tenant security.
- **Evidence:** Inspection of `interviews` table schema and `Interview.java` entity.
- **Root Cause:** Relational normalization favored deriving company ownership via the parent application.
- **Impacted Modules:** Module 04, Module 25.
- **Remediation Action:** Add `company_id BIGINT` with index `idx_interviews_company` in `V91_1` migration.

---

### Finding AUD-RISK-006: Candidate PII Exposure to Interviewers (Lack of Blind Review)
- **Category:** Security & Candidate Privacy
- **Severity:** **MEDIUM**
- **Description:** Interviewers receive unredacted candidate contact details, demographic indicators, and full resume files prior to submitting scorecard ratings.
- **Impact:** Introduces unconscious bias into evaluations and violates least-privilege data access principles.
- **Evidence:** `InterviewerController` returns full `JobApplicationResponse` including candidate phone and email.
- **Root Cause:** Absence of a dedicated role-scoped DTO projection for interviewers.
- **Impacted Modules:** Module 27, Module 28, Module 47.
- **Remediation Action:** Create `BlindReviewCandidateDto` that redacts candidate name, email, phone, and demographic markers in Module 27.

---

### Finding AUD-RISK-007: Generic Route Matchers for Application APIs
- **Category:** Security & Authorization
- **Severity:** **MEDIUM**
- **Description:** Routes matching `/api/applications/**` and `/api/interviews/**` are mapped to generic `authenticated()` in `SecurityConfig.java`.
- **Impact:** Any authenticated user (including candidates) can reach controller endpoints unless individual controller methods rigorously assert `@PreAuthorize` or `CompanyAccessPolicyService`.
- **Evidence:** `src/main/java/com/hyrrapp/config/SecurityConfig.java:189-190`.
- **Root Cause:** Shared path prefixes used for both candidate self-service and recruiter administrative actions.
- **Impacted Modules:** Module 25, Module 26.
- **Remediation Action:** Explicitly split URL namespaces: `/api/candidate/applications/**` (for candidates) vs `/api/recruitment/applications/**` (with `hasAnyRole("RECRUITER", "HIRING_MANAGER")`).

---

## 3. Summary Table 16.4: Risk & Remediation Register Summary

| Risk ID | Category | Severity | Description | Impacted Roadmap Modules | Remediation Strategy | Target Module | Residual Risk |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **AUD-RISK-001** | Database Schema | **HIGH** | Missing `job_offers` entity and database table | Mod 04, 33, 34, 35 | Add forward migration `V91_1` and create `JobOffer` entity | Module 04 / 33 | Low |
| **AUD-RISK-002** | Backend Integrity | **HIGH** | Direct status mutation in `HiringManagerController` | Mod 24, 28, 31 | Refactor to invoke `HiringCollaborationService` | Module 31 | Low |
| **AUD-RISK-003** | Multi-Tenancy Defect | **HIGH** | Recruiter search bug in `InterviewServiceImpl` | Mod 25, 29 | Implement role-aware search predicate branching | Module 25 | Low |
| **AUD-RISK-004** | Reliability | **MEDIUM** | Bypassing `TransactionalOutboxService` on events | Mod 24, 25, 30, 34 | Connect state machine transitions to outbox | Module 24 | Low |
| **AUD-RISK-005** | Database Design | **MEDIUM** | Missing `company_id` denormalization on `interviews` | Mod 04, 25 | Add `company_id` column and index via migration | Module 04 | Low |
| **AUD-RISK-006** | Privacy / Bias | **MEDIUM** | Lack of blind review candidate PII masking | Mod 27, 28, 47 | Author `BlindReviewCandidateDto` projection | Module 27 | Low |
| **AUD-RISK-007** | Authorization | **MEDIUM** | Generic `authenticated()` matchers on application APIs | Mod 25, 26 | Namespace candidate vs recruiter endpoints | Module 26 | Low |
| **AUD-RISK-008** | Performance | **LOW** | Absence of Redis caching on recruitment analytics | Mod 45, 46 | Introduce 5-minute sliding Redis metric cache | Module 45 | Low |

---

## 4. Verification & Governance Protocol
- **Non-Destructive Enforcement:** All remediations must use additive migrations and non-breaking contract extensions.
- **Port 5432 Protection:** Database migrations must be validated against containerized test instances (port 5433 or in-memory H2) before applying to staging or production.
- **Automated Validation:** Every remediation must be accompanied by automated integration tests asserting correct status transitions, authorization boundaries, and idempotency guarantees.
