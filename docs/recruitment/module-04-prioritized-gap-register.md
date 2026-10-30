# HirrApp — Module 04 Deliverable D: Prioritized Gap Register

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 04 — Recruitment Requirements Gap Analysis & Traceability Matrix
- **Deliverable:** Deliverable D — Prioritized Gap Register
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Roles:** Principal Software Architect, DevSecOps Lead, QA Lead
- **Status:** APPROVED / CANONICAL AUDIT EVIDENCE

### Executive Overview
This register catalogs, prioritizes, and specifies actionable remediations for every verified gap between HirrApp's recruitment requirements and the actual codebase implementation. Gaps are categorized into **Critical**, **High**, **Medium**, and **Low** based on their impact on data integrity, security, core recruitment operations, and user trust.

---

## 2. Exhaustive Prioritized Gap Specifications

### 2.1 Critical Gaps (Immediate Architectural Risk / Data Inconsistency)

#### GAP-CRIT-001: Complete Absence of Offer Management Subsystem
- **Title:** Missing `job_offers` Entity, Database Table, and Service Layer
- **Category:** Domain Model & Database Schema
- **Severity:** **CRITICAL** | **Priority:** **P0**
- **Business Impact:** Platform cannot issue formal offers, manage candidate compensation packages, track signing bonuses, or manage offer expiration.
- **Security Impact:** Unstructured compensation data leaks into unstructured `notes` text fields without field-level encryption.
- **Data-Integrity Impact:** State machine state `OFFER` exists with zero persistence backing; offers cannot be validated against job requisition compensation bounds.
- **User Impact:** Candidates have no interface to review, accept, or counter-offer; recruiters must manage offers offline via email.
- **Concrete Evidence:** Module 03 Audit Finding AUD-RISK-001; zero occurrences of `@Table(name = "job_offers")` or `JobOfferRepository.java` in repository.
- **Dependencies:** None (Self-contained schema addition).
- **Remediation Module:** Module 25 (Offer Generation, Compensation Rules & Approval Management).
- **Verification Criteria:** `V91_1__job_offers_and_contracts.sql` executes cleanly; `POST /api/offers` creates structured offer record with salary, equity, expiration, and status `DRAFT`.

---

#### GAP-CRIT-002: Direct Status Mutation Bypassing State Machine & Decision Ledger
- **Title:** Unauthorized Status Mutation in `HiringManagerController`
- **Category:** Backend Logic & Auditability
- **Severity:** **CRITICAL** | **Priority:** **P0**
- **Business Impact:** Hiring decisions bypass approval policies and consensus workflows, creating rogue hiring events.
- **Security Impact:** Circumvents role checks and decision signer authorization gates.
- **Data-Integrity Impact:** Direct mutation via `application.setStatus(request.getStatus())` bypasses `hiring_decisions` table and lifecycle event dispatching, corrupting state transition history.
- **User Impact:** No collaborative feedback recorded; recruiter kanban displays status changes without audit reasons.
- **Concrete Evidence:** `src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:394-398` (Finding AUD-RISK-002).
- **Dependencies:** REC-004.
- **Remediation Module:** Module 24 (Hiring Decision, Approval Workflow & Decision Consistency Engine).
- **Verification Criteria:** `makeHiringDecision()` delegates exclusively to `HiringCollaborationService.recordDecision()`; directly invoking setter is removed; decision row written to `hiring_decisions`.

---

### 2.2 High-Priority Gaps (Workflow Breaking / Tenant Defect)

#### GAP-HIGH-001: Recruiter Identity Conflict in Interview Search
- **Title:** Candidate Ownership Predicate Hardcoded in `InterviewServiceImpl.searchInterviews`
- **Category:** Backend Logic & Multi-Tenancy Scoping
- **Severity:** **HIGH** | **Priority:** **P1**
- **Business Impact:** Recruiters and hiring managers cannot view, search, or manage scheduled interviews from their dashboards.
- **Security Impact:** Inappropriate ownership scoping logic based on assumption that caller is always a candidate.
- **Data-Integrity Impact:** Queries fail silently, returning empty collections (`[]`) instead of throwing authorization errors.
- **User Impact:** Recruiter interview calendar view displays zero scheduled interviews despite active bookings existing in the database.
- **Concrete Evidence:** `src/main/java/com/hyrrapp/modules/interview/service/impl/InterviewServiceImpl.java:562` (`predicates.add(cb.equal(root.get("application").get("user").get("id"), user.getId()))`).
- **Dependencies:** None.
- **Remediation Module:** Module 21 (Interview Scheduling, Availability & Conflict Detection).
- **Verification Criteria:** When invoked by `ROLE_RECRUITER`, predicate filters by `application.companyId == user.companyId`; returns full list of company candidate interviews.

---

#### GAP-HIGH-002: Recruitment Events Bypass Transactional Outbox (Dual-Write Hazard)
- **Title:** Unreliable Synchronous Event Dispatching for Recruitment Workflows
- **Category:** Reliability & Distributed Consistency
- **Severity:** **HIGH** | **Priority:** **P1**
- **Business Impact:** Lost candidate emails, unnotified recruiters, and missed interview bookings when external email/calendar services glitch.
- **Security Impact:** None.
- **Data-Integrity Impact:** Dual-write inconsistency: database updates commit successfully, but downstream notifications and integration events fail with no retry record.
- **User Impact:** Candidates do not receive offer letters or interview reschedule links.
- **Concrete Evidence:** Module 03 Audit Finding AUD-RISK-004; zero calls to `TransactionalOutboxService` inside `application` or `recruitment` packages.
- **Dependencies:** None (Outbox infrastructure already exists in `com.hyrrapp.modules.automation`).
- **Remediation Module:** Module 29 (Recruitment Transactional Outbox & Reliable Event Publishing).
- **Verification Criteria:** Every state transition and interview schedule generates a corresponding `outbox_events` record in the same atomic database transaction.

---

#### GAP-HIGH-003: Lack of Pre-Hire Verification Subsystem
- **Title:** Missing Pre-Hire Verification Entity and Clearance Gates
- **Category:** Functional & Business Rules
- **Severity:** **HIGH** | **Priority:** **P1**
- **Business Impact:** Platform allows candidates to be marked `HIRED` without completing background, education, or employment verifications, violating REC-005.
- **Security Impact:** Unvetted personnel onboarded into corporate systems.
- **Data-Integrity Impact:** No schema or entity exists to track verification statuses (`PENDING`, `IN_PROGRESS`, `CLEARED`, `FAILED`).
- **User Impact:** Recruiters have no mechanism to track third-party background checks.
- **Concrete Evidence:** Module 03 Audit Table 16.2 (`pre_hire_verifications` missing).
- **Dependencies:** REC-005.
- **Remediation Module:** Module 27 (Pre-Hire Verification, Onboarding Prerequisites & Final Hiring Confirmation).
- **Verification Criteria:** Transition to `HIRED` throws 412 Precondition Failed if `PreHireVerification` is not `CLEARED`.

---

#### GAP-HIGH-004: Lack of Blind Screening & Candidate PII Redaction
- **Title:** Candidate PII Exposure to Interviewers Prior to Scorecard Submission
- **Category:** Security & Fair Hiring
- **Severity:** **HIGH** | **Priority:** **P1**
- **Business Impact:** Exposes hiring teams to unconscious bias lawsuits and unfair hiring practices.
- **Security Impact:** Violates least-privilege principles by giving interviewers candidate personal phone numbers and home addresses.
- **Data-Integrity Impact:** None.
- **User Impact:** Candidate demographic details visible to all interviewers.
- **Concrete Evidence:** Module 03 Audit Finding AUD-RISK-006; `InterviewerController` returns full `JobApplicationResponse`.
- **Dependencies:** REC-006.
- **Remediation Module:** Module 49 (Fair Hiring Mode: Blind Screening & Structured Bias Guardrails).
- **Verification Criteria:** When job has blind review active, interviewer endpoints return `BlindReviewCandidateDto` with redacted name, contact info, and demographic details.

---

### 2.3 Medium-Priority Gaps (Operational Impediments / Usability)

#### GAP-MED-001: Absence of Direct `company_id` on `interviews` Table
- **Title:** Missing Tenant Column on Interview Records
- **Category:** Database Design & Performance
- **Severity:** **MEDIUM** | **Priority:** **P2**
- **Business Impact:** Slower interview calendar queries; requires joins against `job_applications` and `job_postings`.
- **Security Impact:** Increased risk of accidental cross-tenant queries if deep join is omitted.
- **Data-Integrity Impact:** Relational denormalization gap.
- **User Impact:** Slower calendar view load times under high data volumes.
- **Concrete Evidence:** `interviews` table schema inspection.
- **Dependencies:** None.
- **Remediation Module:** Module 11 (Recruitment Domain Foundation & Database Integrity Implementation).
- **Verification Criteria:** `V91_1` adds `company_id BIGINT` with index `idx_interviews_company`.

---

#### GAP-MED-002: Dual Fragmented Evaluation Models
- **Title:** Inconsistent Scorecard Storage Across `application` and `interview` Domains
- **Category:** Domain Model Duplication
- **Severity:** **MEDIUM** | **Priority:** **P2**
- **Business Impact:** Inconsistent candidate scoring reports; evaluations stored in two different tables with different rating scales.
- **Security Impact:** None.
- **Data-Integrity Impact:** Data duplication across `candidate_evaluations` and `interview_evaluations`.
- **User Impact:** Recruiters must consult multiple tabs to view complete candidate evaluations.
- **Concrete Evidence:** Coexistence of `CandidateEvaluation.java` and `InterviewEvaluation.java`.
- **Dependencies:** None.
- **Remediation Module:** Module 23 (Interview Evaluation, Scorecards & Structured Feedback Engine).
- **Verification Criteria:** Unified scorecard service aggregating both initial screening evaluations and round-specific scorecards into single normalized schema.

---

#### GAP-MED-003: Generic Route Matchers for Application APIs
- **Title:** Overly Permissive Security Route Matchers in `SecurityConfig`
- **Category:** Security & Authorization
- **Severity:** **MEDIUM** | **Priority:** **P2**
- **Business Impact:** Relies entirely on service-level checks to prevent candidates from invoking recruiter endpoints.
- **Security Impact:** Increased attack surface for Insecure Direct Object References (IDOR).
- **Data-Integrity Impact:** None if service guards hold.
- **User Impact:** None.
- **Concrete Evidence:** `SecurityConfig.java:189-190` (`.requestMatchers("/api/applications/**").authenticated()`).
- **Dependencies:** None.
- **Remediation Module:** Module 32 (Recruitment API Gateway, Service Authentication & Access Control).
- **Verification Criteria:** Route matchers strictly segregated: `/api/candidate/**` requires `ROLE_USER`; `/api/recruitment/**` requires `hasAnyRole("RECRUITER", "HIRING_MANAGER")`.

---

#### GAP-MED-004: Missing Redis Caching on Recruitment Analytics
- **Title:** Expensive Real-Time Analytical Queries Against Transactional Tables
- **Category:** Performance & Scalability
- **Severity:** **MEDIUM** | **Priority:** **P2**
- **Business Impact:** Heavy recruiter dashboard usage can degrade database throughput for live job applications.
- **Security Impact:** None.
- **Data-Integrity Impact:** Read-only queries; no data loss.
- **User Impact:** Sluggish analytics dashboard load times (>2s) for enterprise companies with large candidate pools.
- **Concrete Evidence:** `RecruitmentAnalyticsController.java:35`.
- **Dependencies:** None.
- **Remediation Module:** Module 35 (Recruitment Analytics, Reporting & Read-Model Optimization).
- **Verification Criteria:** Analytics endpoints cached in Redis with 5-minute sliding TTL; P95 response latency drops below 200ms.

---

### 2.4 Low-Priority Gaps (Minor Gaps / Edge Cases)

#### GAP-LOW-001: Missing 409 Conflict Mapping for Optimistic Lock Failures
- **Title:** Generic 500 Response on Concurrent Application Updates
- **Category:** API Contracts & Error Handling
- **Severity:** **LOW** | **Priority:** **P3**
- **Business Impact:** Recruiters experience unexpected generic error messages if modifying the same candidate simultaneously.
- **Remediation Module:** Module 11 (Recruitment Domain Foundation & Database Integrity Implementation).
- **Verification Criteria:** Global exception handler returns 409 Conflict with message "Record was modified by another user. Please refresh."

#### GAP-LOW-002: In-App Chat Not Tied to Recruitment Applications
- **Title:** Recruitment Context Missing from Communications Module
- **Category:** Functional & UI
- **Severity:** **LOW** | **Priority:** **P3**
- **Business Impact:** Recruiters must use external email or general user messaging rather than application-anchored message threads.
- **Remediation Module:** Module 28 (Candidate, Recruiter & Interview Communication Management).
- **Verification Criteria:** Messaging drawer inside candidate modal stores messages linked to `application_id`.

---

## 3. Prioritized Gap Summary Matrix

| Gap ID | Title | Category | Severity | Remediation Roadmap Module | Target Phase |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **GAP-CRIT-001** | Missing `job_offers` Entity & Schema | Domain / Schema | **CRITICAL** | Module 25 (Offer Generation) | Phase 3 |
| **GAP-CRIT-002** | Direct Status Mutation in `HiringManagerController` | Backend / Integrity | **CRITICAL** | Module 24 (Hiring Decision Engine) | Phase 3 |
| **GAP-HIGH-001** | Recruiter Ownership Defect in Interview Search | Backend / Multi-Tenancy| **HIGH** | Module 21 (Interview Scheduling) | Phase 3 |
| **GAP-HIGH-002** | Recruitment Events Bypass Transactional Outbox | Reliability / Events | **HIGH** | Module 29 (Transactional Outbox) | Phase 4 |
| **GAP-HIGH-003** | Missing Pre-Hire Verification Subsystem | Domain / Rules | **HIGH** | Module 27 (Pre-Hire Verification) | Phase 3 |
| **GAP-HIGH-004** | Lack of Blind Screening / PII Masking | Security / Privacy | **HIGH** | Module 49 (Fair Hiring Mode) | Phase 6 |
| **GAP-MED-001** | Missing `company_id` on `interviews` Table | Database Design | **MEDIUM** | Module 11 (Domain Foundation) | Phase 2 |
| **GAP-MED-002** | Dual Fragmented Evaluation Models | Domain Model | **MEDIUM** | Module 23 (Scorecard Engine) | Phase 3 |
| **GAP-MED-003** | Generic Route Matchers for Application APIs | Security / RBAC | **MEDIUM** | Module 32 (API Gateway & Access) | Phase 4 |
| **GAP-MED-004** | Missing Redis Caching on Analytics | Performance | **MEDIUM** | Module 35 (Recruitment Analytics) | Phase 4 |
| **GAP-LOW-001** | Missing 409 Mapping for Optimistic Lock | API / Error Handling | **LOW** | Module 11 (Domain Foundation) | Phase 2 |
| **GAP-LOW-002** | In-App Chat Not Tied to Applications | Comms / UI | **LOW** | Module 28 (Communication Management)| Phase 3 |

