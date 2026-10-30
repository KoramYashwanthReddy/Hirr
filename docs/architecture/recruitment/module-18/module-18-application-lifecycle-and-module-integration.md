# Module 18 — Application Lifecycle & Module Integration Report

## 1. Scope & Objective

This document defines how Module 18 integrates cleanly with preceding modules—specifically Module 14 (Lifecycle Engine), Module 15 (ATS Pipeline), Module 16 (Job Integration), and Module 17 (Screening Rules Engine)—without circumventing existing boundaries or duplicating capabilities.

---

## 2. Integration with Module 14 (Application Lifecycle Engine)

**Core Architectural Rule**:
> Module 18 NEVER directly mutates `JobApplication.status` or issues raw SQL updates against application state columns. Module 14 (`ApplicationLifecycleEngine.executeTransition(...)`) is the sole authority governing status transitions.

```mermaid
flowchart LR
    M18["Module 18<br/>RecruitmentWorkflowAutomationService"]
    Cmd["ApplicationTransitionCommand<br/>- applicationId<br/>- targetStatus<br/>- reason<br/>- expectedVersion<br/>- actorRole"]
    M14["Module 14<br/>ApplicationLifecycleEngine"]
    App[("PostgreSQL<br/>job_applications")]
    Audit[("PostgreSQL<br/>application_lifecycle_audit_logs")]

    M18 -->|Builds| Cmd
    Cmd -->|Invokes| M14
    M14 -->|Validates Invariants & Role| M14
    M14 -->|Persists State Change| App
    M14 -->|Emits Audit Log| Audit
```

### Transition Scenarios Governed:
1. **Application Submission**:
   - Automated routing converts `APPLIED` to `SCREENING`.
   - Command emitted with reason: `"Automated workflow: application submitted and routed to initial screening"`.
2. **Qualified Screening**:
   - Deterministic rule evaluates candidate score $\ge$ passing threshold.
   - Command emitted to transition `SCREENING` $\to$ `SHORTLISTED`.
3. **Disqualified Screening**:
   - Knockout failure or sub-threshold score detected by Module 17 rules engine.
   - Command emitted to transition `SCREENING` $\to$ `REJECTED`.
4. **Borderline / Ambiguous Screening**:
   - Score in tolerance band or manual review required.
   - No invalid lifecycle jump is requested; application remains in `SCREENING` and a `SECOND_OPINION` task is created.

---

## 3. Integration with Module 17 (Screening Rules Engine)

Module 18 consumes `CandidateScreeningRulesEngine.evaluateApplication(Long applicationId)`:
- Returns `CandidateScreeningEvaluationResultDto` containing `overallResult` (`PASS`, `FAIL`, `NEEDS_REVIEW`, `INCOMPLETE`), `totalScore`, `passingScore`, and `isQualified`.
- Zero AI models or heuristic guesses are utilized; outcomes are 100% deterministic based on job screening criterion items.

---

## 4. Integration with Module 15 (ATS Pipeline & SLA Metrics)

Module 18 directly feeds into the ATS recruiter workspace:
- `getWorkflowSummary(companyId)`: Supplies active pipeline metrics, pending vs completed screening counts, interview loads, and active task assignment counts.
- `getSlaMetrics(companyId)`: Aggregates turn-around times, overdue counts, and SLA compliance percentages to give recruiting leadership visibility into bottlenecked stages.

