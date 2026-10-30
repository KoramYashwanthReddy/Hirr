# State Invariants Specification

## 1. Overview

This document formally specifies the mathematical and domain invariants guaranteed to hold true for each entity state across the recruitment lifecycle. Any system state violating these invariants is considered inconsistent and strictly prevented by the domain model and database constraints.

---

## 2. Invariants by Aggregate

### 2.1 Job Posting Invariants

$$\forall jp \in \text{JobPosting}:$$

1. **Identifier & Tenancy**:
   $$\text{jp.id} \neq \text{null} \land \text{jp.companyId} \neq \text{null}$$
2. **Version & Concurrency**:
   $$\text{jp.version} \ge 0$$
3. **State Invariants**:
   - $\text{jp.status} = \text{DRAFT} \implies \text{jp.title} \neq \text{null}$
   - $\text{jp.status} \in \{\text{ACTIVE}, \text{PUBLISHED}\} \implies \text{jp.title} \neq \text{null} \land \text{jp.description} \neq \text{null} \land \text{jp.department} \neq \text{null}$
   - $\text{jp.status} = \text{ARCHIVED} \implies \forall s \in \text{JobPostingStatus} \setminus \{\text{DRAFT}\}, \ \neg \text{canTransitionTo}(s)$
   (An archived job posting can only transition to DRAFT).

---

### 2.2 Application Invariants

$$\forall a \in \text{Application}:$$

1. **Linkage Invariants**:
   $$\text{a.jobPostingId} \neq \text{null} \land \text{a.candidateId} \neq \text{null}$$
2. **Terminal State Immutability**:
   $$\text{a.status} \in \{\text{HIRED}, \text{REJECTED}, \text{WITHDRAWN}\} \implies \forall s \in \text{ApplicationStatus}, \ \neg \text{canTransitionTo}(s)$$
3. **Rejection Justification**:
   $$\text{a.status} = \text{REJECTED} \implies \text{a.rejectionReason} \neq \text{null} \land \text{length}(\text{a.rejectionReason}) \ge 3$$
4. **Withdrawal Provenance**:
   $$\Delta(\text{a.status}) \to \text{WITHDRAWN} \implies \text{actor.id} = \text{a.candidateId}$$
5. **Hiring Authority**:
   $$\Delta(\text{a.status}) \to \text{HIRED} \implies \text{actor.roles} \cap \{\text{COMPANY\_ADMIN}, \text{COMPANY\_OWNER}, \text{SUPER\_ADMIN}\} \neq \emptyset$$

---

### 2.3 Interview Invariants

$$\forall i \in \text{Interview}:$$

1. **Scheduling Constraints**:
   $$\text{i.applicationId} \neq \text{null} \land \text{i.jobPostingId} \neq \text{null} \land \text{i.interviewerId} \neq \text{null}$$
2. **Terminal Invariance**:
   $$\text{i.status} \in \{\text{COMPLETED}, \text{CANCELLED}\} \implies \neg \text{canReschedule}(i) \land \neg \text{canCancel}(i)$$
3. **Completion Guarantee**:
   $$\text{i.status} = \text{COMPLETED} \implies \text{i.completedAt} \neq \text{null}$$

---

### 2.4 Job Offer Invariants

$$\forall o \in \text{JobOffer}:$$

1. **Eligibility Precondition**:
   $$\text{exists}(o) \implies \exists d \in \text{HiringDecision} : d.\text{applicationId} = o.\text{applicationId} \land d.\text{status} = \text{APPROVED}$$
2. **Financial Positivity**:
   $$o.\text{baseSalary} > 0 \land o.\text{currency} \neq \text{null}$$
3. **Delivery Precondition**:
   $$\Delta(o.\text{status}) \to \text{DELIVERED} \implies o.\text{status}_{\text{pre}} = \text{APPROVED} \land \exists \text{attempt} : \text{attempt.idempotencyKey} \neq \text{null}$$
4. **Candidate Acceptance Precondition**:
   $$\Delta(o.\text{status}) \to \text{ACCEPTED} \implies o.\text{status}_{\text{pre}} = \text{DELIVERED} \land \text{now}() < o.\text{expirationDate}$$
5. **Expiration Enforcement**:
   $$\text{now}() \ge o.\text{expirationDate} \land o.\text{status} = \text{DELIVERED} \implies \neg \text{canAccept}(o)$$

---

### 2.5 Pre-Hire Verification Invariants

$$\forall w \in \text{PreHireWorkflow}:$$

1. **Workflow Linkage**:
   $$w.\text{offerId} \neq \text{null} \land w.\text{applicationId} \neq \text{null}$$
2. **Readiness Invariant**:
   $$w.\text{status} = \text{READY\_FOR\_FINAL\_CONFIRMATION} \iff \forall c \in w.\text{cases} : c.\text{mandatory} = \text{true} \implies c.\text{status} \in \{\text{VERIFIED}, \text{WAIVED}\}$$
3. **Final Confirmation Coupling**:
   $$\Delta(w.\text{status}) \to \text{COMPLETED} \implies \Delta(a.\text{status}) \to \text{HIRED} \land o.\text{status} = \text{ACCEPTED}$$

