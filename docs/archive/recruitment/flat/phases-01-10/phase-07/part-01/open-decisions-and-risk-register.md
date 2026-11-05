# HirrApp — Module 07 Deliverable 10: Open Decisions & State Machine Risk Register

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 07 — Recruitment State Machines, Lifecycle & Transition Architecture
- **Deliverable:** Deliverable 10 — Open Decisions & State Machine Risk Register
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Role:** Enterprise Governance Lead, Principal Systems Architect
- **Status:** APPROVED / CANONICAL RISK SPECIFICATION

### Executive Overview
This document records technical risks, implementation dependencies, and governance requirements governing the deployment of state machines across HirrApp's recruitment subsystem. 

All 8 foundational business decisions (**REC-001** through **REC-008**) were formally resolved in Module 02. This register confirms that zero business decisions remain unresolved, while identifying critical technical transition risks that subsequent implementation modules must remediate.

---

## 2. Upstream Business Decision Status Confirmation

| Decision ID | Canonical Decision Title | Status | Implementation State Machine Impact |
| :--- | :--- | :---: | :--- |
| **REC-001** | Reapplication Window & Cooldown Policy | **APPROVED** | Enforces 180-day rejection cooldown in `JobApplicationStateMachine`. |
| **REC-002** | Terminal State Mutability & Reopening | **APPROVED** | Enforces permanent immutability on `HIRED`, `REJECTED`, `WITHDRAWN`. |
| **REC-003** | Stage Skipping & Fast-Tracking Rules | **APPROVED** | Enforces linear progression; fast-track requires mandatory reason. |
| **REC-004** | Hiring Manager Authority vs Committee | **APPROVED** | Enforces multi-signer consensus in `HiringDecisionStateMachine`. |
| **REC-005** | Canonical Definition of `HIRED` State | **APPROVED** | Mandates pre-hire clearance and requisition openings check before hire. |
| **REC-006** | Scorecard Immutability & Blind Review | **APPROVED** | Enforces scorecard lockdown (`is_locked = TRUE`) and reviewer blinding. |
| **REC-007** | Offer Expiration & Negotiation Governance | **APPROVED** | Mandates versioned counter-offers and background expiration voiding. |
| **REC-008** | Inactive Job Ingestion Policy | **APPROVED** | Rejects application submissions to closed or paused job postings. |

---

## 3. Technical State Machine Risk Register

| Risk ID | Risk Scenario & Evidence | Severity | Likelihood | Impact on Roadmap | Preventive Control & Remediation |
| :--- | :--- | :---: | :---: | :--- | :--- |
| **SM-RISK-001** | **Direct Status Mutation Bypassing State Guards:** Controllers setting `application.setStatus()` directly (e.g. `HiringManagerController:394`). | **CRITICAL** | High | Module 14, 24 | Package-private status mutators; mandate that all status shifts pass exclusively through `RecruitmentWorkflowService`. |
| **SM-RISK-002** | **Rogue Hiring Without Pre-Hire Clearance:** Candidate marked `HIRED` before background check clears, violating REC-005. | **CRITICAL** | Medium | Module 27 | Hard precondition check in `confirmHire()`: throws HTTP 412 if `PreHireVerification` is not `CLEARED`. |
| **SM-RISK-003** | **Interviewer Double-Booking Race Condition:** Concurrent booking requests schedule the same interviewer in overlapping slots. | **HIGH** | High | Module 21 | PostgreSQL Exclusion Constraint using GiST range types on `(interviewer_id, tsrange(start, end))`. |
| **SM-RISK-004** | **Scorecard Tampering After Submission:** Reviewer modifies feedback ratings after viewing peer scores or candidate interviews. | **HIGH** | Medium | Module 23 | Database trigger blocking `UPDATE` on `interview_evaluations` where `is_locked = TRUE` (REC-006). |
| **SM-RISK-005** | **Lost Updates During Kanban Drag-and-Drop:** Two recruiters move the same candidate card simultaneously. | **HIGH** | High | Module 14, 26 | Optimistic locking on `JobApplication.version`; return HTTP 409 Conflict with refreshed snapshot. |
| **SM-RISK-006** | **Dual-Write Event Loss on State Shifts:** Database transaction commits status change, but notification dispatch fails. | **HIGH** | Medium | Module 24, 29 | Atomically insert domain event into `outbox_events` table within the same local database transaction. |
| **SM-RISK-007** | **Offer Expiration Race Condition:** Candidate accepts offer at the exact millisecond background expiration job runs. | **MEDIUM** | Medium | Module 26 | Conditional atomic SQL update: `UPDATE job_offers ... WHERE id = ? AND expires_at >= NOW() AND status = 'OFFERED'`. |
| **SM-RISK-008** | **Requisition Over-Hiring Race:** Simultaneous final hires exceed authorized job headcount. | **HIGH** | Low | Module 27 | Atomic SQL decrement: `UPDATE job_postings SET openings_count = openings_count - 1 WHERE openings_count > 0`. |

---

## 4. Governance & Hand-Off Directives
1. **Zero Premature Implementation:** Modules 07–10 are architectural design modules. Implementation of these state machines and guards is formally assigned to **Modules 13, 14, 20, 21, 23, 24, 25, 26, and 27**.
2. **API Alignment:** Module 08 (API Contracts) must use the transition matrices and RFC 7807 error codes defined herein for all REST OpenAPI 3.0 specifications.
