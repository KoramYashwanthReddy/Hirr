# Module 24 — Module 23 Evaluation Integration

## 1. Architectural Boundary

Module 23 owns interview scorecards, rating rubrics, feedback submission, and evaluation completeness tracking.
Module 24 owns hiring decisions and approvals.

Module 24 consumes evaluation records strictly across the service boundary via `InterviewEvaluationEngine.getEvaluationSummaryForHiringDecision(interviewId, currentUserId)`.

---

## 2. Evaluation Summary Contract Consumption

Module 23 exposes the `EvaluationSummaryContract` DTO:
- `interviewId`: Target round.
- `roundName` / `roundType`: Round categorization.
- `isComplete`: Boolean completeness flag.
- `completenessStatus`: `NOT_EVALUATED`, `PARTIALLY_EVALUATED`, `FULLY_EVALUATED`.
- `assignedInterviewerCount` / `submittedEvaluationCount`.
- `aggregateScore`: Weighted average score (1.00 to 5.00).
- `consensusRecommendation`: Panel consensus (`STRONG_HIRE`, `HIRE`, `CONSIDER`, `HOLD`, `NO_HIRE`).
- `outstandingInterviewerNames`: Panelists who have not yet submitted feedback.

---

## 3. Evidence Snapshotting & Immutability

To prevent subsequent evaluation edits, score changes, or revisions from corrupting historical decision records, Module 24 captures an immutable evaluation evidence snapshot at decision time:

1. **Extraction**:
   - Queries all interviews for the application.
   - Summarizes round names, completion states, aggregate scores, and recommendations.
2. **Snapshot Persistence**:
   - Serialized as JSON into `hiring_decisions.evidence_summary`.
   - Aggregate score saved into `hiring_decisions.aggregate_evaluation_score`.
   - Consensus recommendation saved into `hiring_decisions.consensus_recommendation`.
3. **Audit Integrity**:
   - Even if an interviewer subsequently reopens an evaluation under Module 23's revision workflow, the hiring decision retains the exact state and ratings that informed the decision at the time of submission and approval.

