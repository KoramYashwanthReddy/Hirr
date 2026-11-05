# HirrApp — Module 07 Deliverable 4: Hiring Decision, Offer & Pre-Hire State Machines

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 07 — Recruitment State Machines, Lifecycle & Transition Architecture
- **Deliverable:** Deliverable 4 — Hiring Decision, Offer & Pre-Hire State Machines
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Role:** Principal Software Architect, Senior Recruitment Workflow Engineer
- **Status:** APPROVED / CANONICAL DECISION & OFFER SPECIFICATION

### Executive Overview
This document specifies the authoritative state machines governing the final phases of recruitment in HirrApp: **Hiring Committee Decisions**, **Formal Job Offers**, and **Pre-Hire Verifications**.

**Critical Architectural Governance (REC-004 & REC-005):**
1. **Decision vs Offer Separation:** An approved hiring decision does not automatically extend an offer; it authorizes offer package drafting within requisition compensation bounds.
2. **Offer Acceptance $\ne$ Confirmed Hire:** A candidate accepting an offer transitions the offer to `ACCEPTED`, but does **NOT** transition the application to `HIRED`.
3. **Mandatory Pre-Hire Gate (REC-005):** The application enters `PRE_HIRE_VERIFICATION`. Only upon formal background clearance (`CLEARED`) and atomic requisition opening decrement does the application transition to `HIRED`.

---

## 2. Hiring Committee Decision Lifecycle

### 2.1 State Flow Diagram (REC-004)

```mermaid
stateDiagram-v2
    [*] --> PENDING_REVIEW : Candidate Completes All Interview Rounds
    
    PENDING_REVIEW --> AWAITING_FEEDBACK : Missing Panelist Scorecards
    AWAITING_FEEDBACK --> PENDING_REVIEW : All Scorecards Submitted (Locked)
    
    PENDING_REVIEW --> CONSENSUS_REACHED : Committee Reviews Summary
    CONSENSUS_REACHED --> APPROVED_FOR_OFFER : Hiring Manager & Lead Affirmative Sign-Off (REC-004)
    CONSENSUS_REACHED --> REJECTED : Committee Decides No-Hire
    CONSENSUS_REACHED --> ON_HOLD : Position Paused / Headcount Freeze
    
    ON_HOLD --> PENDING_REVIEW : Re-open Review
    APPROVED_FOR_OFFER --> [*] : Authorizes Offer Generation
    REJECTED --> [*] : Triggers Application Rejection
```

---

## 3. Formal Job Offer Lifecycle (`JobOfferStateMachine`)

### 3.1 State Flow Diagram (REC-007)

```mermaid
stateDiagram-v2
    [*] --> DRAFT : Recruiter Drafts Offer Package
    
    DRAFT --> PENDING_EXECUTIVE_APPROVAL : Salary > Requisition Band
    PENDING_EXECUTIVE_APPROVAL --> APPROVED : Executive Leadership Sign-off
    PENDING_EXECUTIVE_APPROVAL --> DRAFT : Comp Rejected (Revise terms)
    DRAFT --> APPROVED : Salary within Standard Band
    
    APPROVED --> OFFERED : Deliver Offer Letter to Candidate
    
    OFFERED --> UNDER_NEGOTIATION : Candidate Counters Terms (Generates v2 REC-007)
    UNDER_NEGOTIATION --> APPROVED : Recruiter Updates Terms & Approves
    
    OFFERED --> ACCEPTED : Candidate Signs Electronically
    OFFERED --> DECLINED : Candidate Explicitly Declines
    OFFERED --> EXPIRED : Expiration Deadline Reached (Background Cron)
    OFFERED --> REVOKED : Company Rescinds Offer (Executive Approval)
    
    ACCEPTED --> [*] : Triggers Pre-Hire Verification
    DECLINED --> [*] : Triggers Recruiter Follow-up
    EXPIRED --> [*] : Voids Acceptance Token
    REVOKED --> [*] : Voids Acceptance Token
```

### 3.2 Job Offer Transition Matrix

| Current State | Requested Action | Target State | Initiating Role | Permissions Required | Preconditions & Invariants | Atomic Operations | Side Effects & Outbox Events |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **`[*]`** | `DRAFT_OFFER` | `DRAFT` | `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN` | `CAN_CREATE_OFFER` | Decision is `APPROVED_FOR_OFFER`; no active offer exists | `INSERT job_offers (version = 1, status = 'DRAFT')` | None (Private draft) |
| **`DRAFT`** | `SUBMIT_FOR_APPROVAL`| `PENDING_EXECUTIVE_APPROVAL`| `ROLE_RECRUITER` | `CAN_CREATE_OFFER` | `baseSalary > job.maxSalary`; justification notes provided | `UPDATE job_offers SET status = 'PENDING_EXECUTIVE_APPROVAL'` | Publish `OfferApprovalRequested`; email CFO/Exec |
| **`DRAFT`** | `AUTO_APPROVE` | `APPROVED` | `ROLE_RECRUITER` | `CAN_CREATE_OFFER` | `baseSalary <= job.maxSalary`; within requisition bounds | `UPDATE job_offers SET status = 'APPROVED'` | Publish `OfferApproved` |
| **`PENDING_APPROVAL`**| `APPROVE_COMP` | `APPROVED` | `ROLE_COMPANY_OWNER`, `ROLE_ADMIN` | `CAN_APPROVE_COMPENSATION`| Executive approver identity | `UPDATE job_offers SET status = 'APPROVED', approved_by = ?` | Publish `OfferApproved`; alert recruiter |
| **`APPROVED`** | `DELIVER_TO_CANDIDATE`| `OFFERED` | `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN` | `CAN_DELIVER_OFFER` | Offer approved; valid expiration timestamp (> NOW) | `UPDATE job_offers SET status = 'OFFERED', delivered_at = NOW()` | Publish `OfferDelivered`; send offer letter email |
| **`OFFERED`** | `COUNTER_OFFER`| `UNDER_NEGOTIATION`| `ROLE_USER` (Candidate) | `CAN_RESPOND_TO_OFFER` | Candidate owner; counter-terms text provided | `INSERT job_offer_version_history`, `UPDATE job_offers SET status = 'UNDER_NEGOTIATION'` | Publish `OfferCounterProposed`; alert recruiter |
| **`OFFERED`** | `ACCEPT_OFFER` | `ACCEPTED` | `ROLE_USER` (Candidate) | `CAN_RESPOND_TO_OFFER` | Candidate owner; valid signature; `NOW() <= expires_at` | `UPDATE job_offers SET status = 'ACCEPTED', signed_at = NOW()` | Publish `OfferAccepted`; trigger Pre-Hire |
| **`OFFERED`** | `DECLINE_OFFER`| `DECLINED` | `ROLE_USER` (Candidate) | `CAN_RESPOND_TO_OFFER` | Candidate owner; decline reason optional | `UPDATE job_offers SET status = 'DECLINED'` | Publish `OfferDeclined`; alert hiring team |
| **`OFFERED`** | `EXPIRE_OFFER` | `EXPIRED` | System Scheduler (Cron) | `SYSTEM_INTERNAL` | `CURRENT_TIMESTAMP > expires_at` AND status = `OFFERED` | `UPDATE job_offers SET status = 'EXPIRED'` | Publish `OfferExpired`; void candidate token |
| **`OFFERED`** | `RESCIND_OFFER`| `REVOKED` | `ROLE_COMPANY_OWNER`, `ROLE_ADMIN` | `CAN_RESCIND_OFFER` | Executive sign-off; written justification text mandatory | `UPDATE job_offers SET status = 'REVOKED', revocation_reason = ?` | Publish `OfferRevoked`; notify candidate |

---

## 4. Pre-Hire Verification Lifecycle & Canonical Hire Gate (`REC-005`)

### 4.1 State Flow Diagram

```mermaid
stateDiagram-v2
    [*] --> INITIATED : Candidate Accepts Offer (OfferAcceptedEvent)
    
    INITIATED --> IN_PROGRESS : Verification Vendor Webhook Received
    IN_PROGRESS --> CLEARED : Background / Ref Checks Pass Successfully
    IN_PROGRESS --> FAILED : Adverse Action / Discrepancy Found
    IN_PROGRESS --> WAIVED_WITH_JUSTIFICATION : HR Compliance Lead Override
    
    CLEARED --> [*] : UNBLOCKS CANONICAL HIRED TRANSITION
    WAIVED_WITH_JUSTIFICATION --> [*] : UNBLOCKS CANONICAL HIRED TRANSITION
    FAILED --> [*] : BLOCKS HIRE (Triggers Offer Rescission)
```

### 4.2 The Canonical `HIRED` Invariant Guard
In strict accordance with **REC-005**, transitioning a candidate's `JobApplication` to `HIRED` requires executing the following atomic validation:
```java
// Precondition check before setting status = HIRED
if (!jobOffer.getStatus().equals(OfferStatus.ACCEPTED)) {
    throw new PreconditionFailedException("Offer must be in ACCEPTED status before confirming hire.");
}
if (!preHireVerification.getStatus().equals(VerificationStatus.CLEARED) &&
    !preHireVerification.getStatus().equals(VerificationStatus.WAIVED_WITH_JUSTIFICATION)) {
    throw new PreconditionFailedException("Pre-hire verification is not cleared. Hiring blocked.");
}
if (jobPosting.getOpeningsCount() <= 0) {
    throw new RequisitionExhaustedException("Job requisition has zero remaining openings.");
}

// Atomic commit
jobApplication.setStatus(ApplicationStatus.HIRED);
jobApplication.setHiredAt(Instant.now());
jobPosting.setOpeningsCount(jobPosting.getOpeningsCount() - 1);
if (jobPosting.getOpeningsCount() == 0) {
    jobPosting.setStatus(JobStatus.FILLED);
}
```
If any check fails, the transaction is rejected, preventing rogue hiring without verified compliance credentials.
