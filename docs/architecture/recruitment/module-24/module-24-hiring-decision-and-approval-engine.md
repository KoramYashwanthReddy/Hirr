# Module 24 — Hiring Decision, Approval Workflow & Decision Consistency Engine

## Executive Architecture Summary

Module 24 establishes the enterprise recruitment decision engine for HirrApp. Rather than treating hiring decisions as superficial status dropdowns or isolated data updates, Module 24 implements an authoritative, audited, multi-tenant hiring-decision and approval management capability.

The engine integrates structured evidence from candidate evaluations (Module 23), evaluates multi-factor eligibility preconditions, enforces strict separation of duties between decision submitters and executive approvers, and atomically executes canonical status transitions via Module 14's `ApplicationLifecycleEngine`. Furthermore, it publishes a verified downstream contract for offer generation and compensation management in Module 25.

---

## Key System Capabilities

1. **Structured Hiring-Decision Records**:
   - Explicit domain entities capturing decision intent (`HIRE`, `REJECT`, `HOLD`, `ADVANCE_ROUND`), proposed compensation terms, structured rationale, and evaluation evidence snapshots.
   - Distinct separation between recommendation formulation, executive review sign-off, and final lifecycle execution.

2. **Authoritative Decision Eligibility Engine**:
   - Revalidates candidate application state at the point of action.
   - Evaluates terminal state immutability, stage progression rules (`SHORTLISTED`/`INTERVIEW` $\rightarrow$ `OFFER`), and interview evaluation completeness.
   - Prevents duplicate un-superseded decisions on the same application.

3. **Multi-Tier Approval Workflows & Separation of Duties**:
   - Recruiters and Hiring Managers submit decision requests.
   - Decision author identity is cryptographically derived from the authenticated principal; clients cannot spoof decision authors or approvers.
   - Strict separation of duties prevents non-administrative submitters from approving their own hiring proposals.
   - Approvers can explicitly approve, reject the decision request, or return the proposal for revision with mandatory guidance.

4. **Canonical Application Lifecycle Integration (Module 14)**:
   - Module 24 delegates all application status movements to `ApplicationLifecycleEngine.executeTransition(ApplicationTransitionCommand)`.
   - Guaranteed transactional atomicity: if the canonical lifecycle transition fails or encounters an optimistic concurrency conflict, the decision operation rolls back completely.

5. **Evidence Snapshots & Evaluation Integration (Module 23)**:
   - Aggregates interview evaluation completeness and consensus recommendations across all completed rounds.
   - Captures an immutable evidence snapshot at decision time, preventing retroactive evaluation edits from corrupting historical decision records.

6. **Revision, Supersession & Comprehensive Audit Trail**:
   - Decisions cannot be overwritten in place once submitted or approved.
   - Revisions generate new decision records linking `superseded_decision_id` and marking predecessors as `SUPERSEDED` with `is_superseded = TRUE`.
   - Every state transition, draft save, approval, rejection, and override is permanently logged in `hiring_decision_actions`.

7. **Downstream Offer Eligibility Contract (Module 25)**:
   - Publishes `OfferEligibilityResponse`, ensuring downstream compensation and offer-letter modules only process applications that have reached `ApplicationStatus.OFFER` via an authorized, non-superseded `HiringDecision`.

---

## Architectural Component Relationships

```mermaid
flowchart TD
    subgraph Module23 ["Module 23: Evaluations"]
        EVAL[InterviewEvaluationEngine]
        SCORE[EvaluationSummaryContract]
    end

    subgraph Module24 ["Module 24: Decision Engine"]
        ELIG[Decision Eligibility Engine]
        DRAFT[Draft / Submission Engine]
        APPR[Approval & Separation of Duties Engine]
        HIST[Decision Action & Audit History]
        DEC_TBL[(hiring_decisions)]
        ACT_TBL[(hiring_decision_actions)]
    end

    subgraph Module14 ["Module 14: Lifecycle"]
        LC[ApplicationLifecycleEngine]
        APP_TBL[(job_applications)]
    end

    subgraph Module25 ["Module 25: Offer Stage"]
        OFFER_GATE[Offer Eligibility Contract]
    end

    EVAL -->|Evaluation Evidence & Completeness| ELIG
    ELIG -->|Eligibility Verified| DRAFT
    DRAFT -->|Persist Decision & Evidence| DEC_TBL
    DRAFT -->|Record Action| ACT_TBL
    DEC_TBL -->|Approval Request| APPR
    APPR -->|Approve / Reject / Return| ACT_TBL
    APPR -->|Canonical Transition| LC
    LC -->|Atomically Transition Status| APP_TBL
    DEC_TBL -->|Validated Decision Data| OFFER_GATE
```

---

## Verification & Quality Highlights

- **Unit & Integration Tests**: 21/21 tests passing (100% pass rate) across 7 nested suites in `HiringDecisionAndApprovalWorkflowTest.java`.
- **Full Regression Suite**: 211/211 tests passing across Modules 13 through 24 with 0 errors and 0 failures.
- **Strict Constraints**: No AI/automated scoring, zero destructive database changes, PostgreSQL port 5432 preserved, complete multi-tenant isolation.

