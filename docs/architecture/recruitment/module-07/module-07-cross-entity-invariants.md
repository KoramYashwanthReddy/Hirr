# HirrApp — Module 07 Deliverable 5: Cross-Entity Invariants & Enforcement Architecture

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 07 — Recruitment State Machines, Lifecycle & Transition Architecture
- **Deliverable:** Deliverable 5 — Cross-Entity Invariants & Enforcement Architecture
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Role:** Principal Software Architect, Database Integrity Specialist
- **Status:** APPROVED / CANONICAL INVARIANTS SPECIFICATION

### Executive Overview
This document specifies the authoritative business and architectural invariants that must remain universally true across all recruitment entities in HirrApp. Every invariant is defined with an explicit enforcement point (Database Engine Constraint, JPA Entity Listener, or Service Boundary Gate) to guarantee data integrity regardless of concurrent user operations or API ingress paths.

---

## 2. Master Invariants Catalog

### 2.1 Application Integrity Invariants

#### INV-APP-001: Active Application Mutual Exclusion
- **Rule:** A candidate cannot hold more than one non-terminal application (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`) for the same job posting simultaneously.
- **Enforcement Layer:** PostgreSQL Partial Unique Index:
  ```sql
  CREATE UNIQUE INDEX idx_unique_active_app ON job_applications (user_id, job_id) 
  WHERE status IN ('APPLIED', 'SCREENING', 'SHORTLISTED', 'INTERVIEW', 'OFFER');
  ```
- **Failure Behavior:** Database rejects insert with unique constraint violation; service catches and returns HTTP 409 Conflict: `{"error":"ALREADY_APPLIED"}`.

#### INV-APP-002: Reapplication Cooldown Window (REC-001)
- **Rule:** A candidate whose application was `REJECTED` cannot reapply for the same job posting until 180 calendar days have elapsed.
- **Enforcement Layer:** Service Boundary Gate (`JobApplicationSubmissionService`) + PostgreSQL Check Trigger.
- **Failure Behavior:** HTTP 409 Conflict with cooldown expiration date.

#### INV-APP-003: Terminal State Immutability (REC-002)
- **Rule:** Once an application enters `HIRED`, `REJECTED`, or `WITHDRAWN`, no subsequent status update is permitted.
- **Enforcement Layer:** `RecruitmentWorkflowService` state machine guard + JPA Entity PreUpdate Listener.
- **Failure Behavior:** HTTP 409 Conflict: `{"error":"TERMINAL_STATE_IMMUTABLE"}`.

---

### 2.2 Interview & Evaluation Invariants

#### INV-INT-001: Interviewer Double-Booking Mutual Exclusion
- **Rule:** An interviewer cannot have overlapping active interview records across different candidates.
- **Enforcement Layer:** Serializable transaction lock in `InterviewServiceImpl` + PostgreSQL exclusion constraint.
- **Failure Behavior:** HTTP 409 Conflict: `{"error":"DOUBLE_BOOKING"}`.

#### INV-EVAL-001: Scorecard Immutability Lockdown (REC-006)
- **Rule:** Once an interview evaluation is marked `SUBMITTED`, its scores, ratings, and written feedback are permanently read-only.
- **Enforcement Layer:** Entity Listener in `InterviewEvaluationListener` + Database Trigger blocking `UPDATE` when `is_locked = TRUE`.
- **Failure Behavior:** HTTP 403 Forbidden: `{"error":"SCORECARD_LOCKED"}`.

#### INV-EVAL-002: Peer Scorecard Blind Review Isolation (REC-006)
- **Rule:** An assigned interviewer cannot view peer scorecards for an interview round until their own scorecard is submitted and locked.
- **Enforcement Layer:** DTO Projection Filter in `InterviewerController`.
- **Failure Behavior:** Peer scorecards redacted from JSON response.

---

### 2.3 Hiring & Offer Invariants

#### INV-HIR-001: Mandatory Scorecard Consensus Before Decision (REC-004)
- **Rule:** A formal hiring decision extending an offer requires all scheduled interview rounds to have passing scorecards submitted by assigned panelists.
- **Enforcement Layer:** `HiringCollaborationService` validation gate.
- **Failure Behavior:** HTTP 412 Precondition Failed: `{"error":"INCOMPLETE_EVALUATIONS"}`.

#### INV-OFF-001: Single Active Offer Constraint
- **Rule:** An application can have at most one active offer (`DRAFT`, `PENDING_APPROVAL`, `APPROVED`, `OFFERED`, `UNDER_NEGOTIATION`).
- **Enforcement Layer:** PostgreSQL Partial Unique Index on `job_offers(application_id)` where status is active.
- **Failure Behavior:** HTTP 409 Conflict.

#### INV-HIR-002: Canonical Hire Gating on Pre-Hire Clearance (REC-005)
- **Rule:** A candidate application CANNOT transition to `HIRED` unless the candidate has accepted the offer (`job_offers.status = 'ACCEPTED'`) and pre-hire checks are cleared (`pre_hire_verifications.status = 'CLEARED'`).
- **Enforcement Layer:** `RecruitmentWorkflowService.confirmHire()` prerequisite validation.
- **Failure Behavior:** HTTP 412 Precondition Failed: `{"error":"PRE_HIRE_NOT_CLEARED"}`.

#### INV-HIR-003: Requisition Headcount Atomicity
- **Rule:** Transitioning an application to `HIRED` must atomically decrement `job_postings.openings_count`. If `openings_count <= 0`, hiring is blocked.
- **Enforcement Layer:** Database atomic update: `UPDATE job_postings SET openings_count = openings_count - 1 WHERE id = :jobId AND openings_count > 0`.
- **Failure Behavior:** HTTP 409 Conflict: `{"error":"REQUISITION_EXHAUSTED"}`.

---

### 2.4 Tenant Isolation Invariants

#### INV-SEC-001: Strict Cross-Tenant Query Scoping
- **Rule:** Every recruitment query must bind the active `company_id`. A user from Company A can never read or mutate records belonging to Company B.
- **Enforcement Layer:** `CompanyAccessPolicyService.enforceRecruitmentAccess()` + Spring Data JPA Repository query predicates.
- **Failure Behavior:** HTTP 404 Not Found (or HTTP 403 Forbidden); zero cross-tenant data leakage.

#### INV-SEC-002: Anti-Header-Spoofing Gate
- **Rule:** Microservices and controllers must NEVER trust an unverified client-supplied header (`X-Tenant-ID`).
- **Enforcement Layer:** Gateway JWT claim extraction.
- **Failure Behavior:** Stripped at edge; unverified requests rejected with HTTP 401 Unauthorized.
