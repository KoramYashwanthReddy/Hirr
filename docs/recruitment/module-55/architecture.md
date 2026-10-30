# Module 55 — Collaborative Hiring Calibration & Decision Consensus Architecture

## 1. System Overview

Module 55 provides a collaborative, structured workspace where recruiters, hiring managers, interviewers, and company administrators align on candidate interview outcomes, examine structured scorecard ratings side-by-side, resolve scoring disparities through moderated discussions, assign action items, and record team consensus.

Crucially, **Module 55 is a collaboration and consensus layer**, not a competing decision engine. It integrates directly with:
- **Module 23 (Structured Interview Scorecards & Evaluations):** Source of truth for interviewer ratings, criteria responses, and qualitative feedback.
- **Module 24 (Hiring Decision Engine & Multi-Tier Approvals):** Canonical system of record for official hiring decisions, approval chains, and offer workflow triggers.
- **Module 49 (Fair Hiring Mode & Blind Screening):** Anonymizes candidate personal identifiers when blind screening is active.
- **Module 33 (Audit & Security Governance):** Logs consensus changes, discussion resolutions, and decision triggers.

```
+---------------------------------------------------------------------------------------------------+
|                                   HIRRAPP PLATFORM ARCHITECTURE                                   |
|                                                                                                   |
|  [ Module 23: Scorecards ] -----> [ MODULE 55: CALIBRATION WORKSPACE ] ----> [ Module 24: Engine ] |
|  - Technical Score                | - Side-by-Side Comparison Matrix |       - Submit Official    |
|  - System Design Score            | - Zero-AI Disparity Rules        |         Decision           |
|  - Problem Solving Score          | - Reviewer Progress Tracking     |       - Multi-tier         |
|  - Communication Score            | - Discussion Topics & Threads    |         Approvals          |
|  - Criterion Responses            | - Calibration Action Items       |       - Audit Logging      |
|                                   | - Immutable Consensus History    |                            |
|                                   | - Decision Readiness Guardrails  |                            |
|                                   +----------------------------------+                            |
|                                                     |                                             |
|                                          [ Module 49: Fair Hiring ]                               |
|                                          - Blind Screening Masking                                |
+---------------------------------------------------------------------------------------------------+
```

## 2. Core Architectural Principles

### 2.1 Zero-AI Compliance
In strict adherence to HirrApp enterprise principles, **no artificial intelligence, machine learning, automated candidate scoring, or algorithmic recommendations** are utilized.
- All evaluation criteria comparisons and disparity flags are calculated using deterministic, transparent mathematical variance:
  $$\text{Variance} = \max(\text{ratings}) - \min(\text{ratings})$$
- When $\text{Variance} \ge 2.0$, a `MATERIAL_DISAGREEMENT` verdict is flagged.
- When $\text{Variance} \ge 1.0$, a `MINOR_VARIANCE` verdict is noted.
- When $\text{Variance} = 0$, an `AGREEMENT` verdict is recognized.

### 2.2 Canonical Authority Separation
- Module 23 owns individual interviewer assessments.
- Module 55 aggregates and compares these evaluations for team deliberation.
- Module 24 records the formal business outcome (`HIRE`, `NO_HIRE`, `HOLD`) and governs executive approvals. Module 55 delegates to `HiringDecisionEngine.submitDecision(...)` once calibration consensus is reached and all blockers are resolved.

### 2.3 Strict Multi-Tenant Isolation
- All tables (`hiring_calibration_workspaces`, `calibration_discussion_topics`, `calibration_discussion_comments`, `calibration_action_items`, `calibration_consensus_history`) are strictly partitioned by `company_id`.
- Every service operation validates the caller's active company membership via `CompanyMemberRepository` and enforces role-based permissions (`COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`).

### 2.4 Fair Hiring & Blind Screening Protection
- Before returning candidate details to the calibration workspace, `FairHiringService.isBlindScreeningActive(app, userEmail)` is verified.
- If blind screening is active, personal identifying information is masked (e.g. `Candidate #100 [Blind Screening Active]`).
