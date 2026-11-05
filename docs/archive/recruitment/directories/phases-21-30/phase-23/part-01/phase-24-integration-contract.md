# Module 23: Module 24 Integration Contract — Hiring Decision Data Bridge

## 1. Executive Summary

Module 23 does not make final hiring decisions. Its architectural responsibility is producing structured, uncorrupted, auditable evaluation evidence that enables **Module 24 (Hiring Decision, Approval Workflow & Decision Consistency Engine)** to evaluate candidate fitness objectively.

To prevent Module 24 from parsing free-text comments or guessing panel completeness, Module 23 provides the formal contract `EvaluationSummaryContract`.

---

## 2. Integration Data Contract: `EvaluationSummaryContract`

```java
public class EvaluationSummaryContract {
    private Long interviewId;
    private Long applicationId;
    private Long companyId;
    private String roundName;
    private InterviewRoundType roundType;

    // Completeness Governance
    private EvaluationCompletenessStatus completenessStatus; // NOT_EVALUATED, PARTIALLY_EVALUATED, FULLY_EVALUATED
    private Boolean isComplete;
    private Integer assignedInterviewerCount;
    private Integer requiredEvaluationCount;
    private Integer submittedEvaluationCount;

    // Scorecard & Rubric Data
    private BigDecimal aggregateScore;                          // e.g. 4.2
    private EvaluationRecommendation consensusRecommendation;   // e.g. HIRE

    // Submitted Panel Evidence
    private List<StructuredEvaluationResponse> submittedEvaluations;
    private List<String> outstandingInterviewerNames;

    // Gate for Hiring Committee
    private Boolean isLockedForHiringDecision;
}
```

---

## 3. Consensus Recommendation Derivation Algorithm

Consensus recommendation is computed deterministically across all submitted panel evaluations without any AI or black-box heuristics:
1. **`NO_HIRE` Veto**: If any required panelist submits `NO_HIRE`, the preliminary consensus recommendation is flagged as `NO_HIRE` for committee scrutiny.
2. **`HOLD` Flag**: If no `NO_HIRE` exists but any panelist selected `HOLD`, consensus is `HOLD`.
3. **Unanimous `STRONG_HIRE`**: If all submitted recommendations are `STRONG_HIRE`, consensus is `STRONG_HIRE`.
4. **Majority `HIRE`**: If a majority recommends `HIRE` or `STRONG_HIRE` without a `NO_HIRE`, consensus is `HIRE`.
5. **Default**: Otherwise, `CONSIDER`.

---

## 4. Contract Usage by Module 24

Module 24 checks:
```java
EvaluationSummaryContract summary = evaluationEngine.getEvaluationSummaryForHiringDecision(interviewId, hiringManagerId);

if (!Boolean.TRUE.equals(summary.getIsLockedForHiringDecision())) {
    throw new IllegalStateException("Hiring decision cannot proceed: Interview evaluations are incomplete ("
            + summary.getSubmittedEvaluationCount() + "/" + summary.getRequiredEvaluationCount() + " submitted)");
}
```
This guarantees that hiring decisions can never be finalized prematurely on incomplete or draft evaluation data.

