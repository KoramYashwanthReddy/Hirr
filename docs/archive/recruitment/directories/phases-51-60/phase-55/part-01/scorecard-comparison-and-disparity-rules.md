# Module 55 — Scorecard Comparison & Disparity Analysis Rules (Zero-AI)

## 1. Zero-AI Principle & Motivation

HirrApp strictly forbids artificial intelligence, black-box machine learning models, and automated candidate ranking. Disparities in interviewer assessments must be identified and presented using transparent, reproducible, and deterministic mathematical rules.

The Collaborative Hiring Calibration workspace acts as a spotlight on differing perspectives—prompting the hiring committee to discuss tangible evidence rather than relying on an automated algorithm to flatten or decide candidate qualifications.

---

## 2. Evaluation Criteria Aggregation

For any candidate application:
1. All scheduled interviews are retrieved from Module 20/25 (`InterviewRepository`).
2. Canonical evaluations submitted by interviewers are fetched from Module 23 (`InterviewEvaluationRepository`).
3. Core scorecard criteria are aggregated across rounds:
   - **Technical Competency** (`technicalScore`, 1.0 to 5.0)
   - **Problem Solving & Coding** (`problemSolvingScore`, 1.0 to 5.0)
   - **System Design & Architecture** (`systemDesignScore`, 1.0 to 5.0)
   - **Communication & Collaboration** (`communicationScore`, 1.0 to 5.0)
   - **Overall Round Recommendation** (`STRONG_HIRE`, `HIRE`, `WEAK_HIRE`, `NO_HIRE`, `STRONG_NO_HIRE`)
   - Specific role scorecard criteria (from `criterionResponsesJson` or `scorecard_criteria`)

---

## 3. Deterministic Variance and Verdict Formula

For each evaluated criterion, let $R = \{r_1, r_2, \dots, r_n\}$ be the set of numeric ratings submitted by $n$ interviewers ($n \ge 1$).

### 3.1 Variance Calculation
$$\text{Variance}(R) = \begin{cases} 
0, & \text{if } n \le 1 \\
\max(R) - \min(R), & \text{if } n > 1 
\end{cases}$$

### 3.2 Verdict Rules
```
IF recommendations contain both ('STRONG_HIRE' or 'HIRE') AND ('STRONG_NO_HIRE' or 'NO_HIRE') AND Variance >= 1.5:
    Verdict = OPPOSING_RECOMMENDATIONS (Disparity = TRUE)
ELSE IF Variance >= 2.0:
    Verdict = MATERIAL_DISAGREEMENT (Disparity = TRUE)
ELSE IF Variance >= 1.0:
    Verdict = MINOR_VARIANCE (Disparity = FALSE)
ELSE:
    Verdict = AGREEMENT (Disparity = FALSE)
```

| Criterion Verdict | Variance Condition | Panel Action Triggered |
|---|---|---|
| `AGREEMENT` | $\Delta \le 0.5$ | No discussion required; consensus is aligned. |
| `MINOR_VARIANCE` | $0.5 < \Delta < 2.0$ | Minor difference; reviewed informally without blocking decision. |
| `MATERIAL_DISAGREEMENT` | $\Delta \ge 2.0$ | **Disparity Flagged!** Recommendation: Open a structured discussion topic to align on the standard. |
| `OPPOSING_RECOMMENDATIONS` | Split recommendations + $\Delta \ge 1.5$ | **Disparity Flagged!** High priority deliberation required before final consensus. |

---

## 4. UI Representation

In the Scorecard Comparison Matrix:
- Rows represent individual evaluation criteria.
- Columns represent assigned interviewers, displaying their assigned round name, numeric score (e.g. `4.5/5`), and written justifications.
- Color-coded verdict badges visually flag agreement vs material disagreement.
- Disparities automatically highlight the table row (`row-disparity`) and update the workspace summary indicator.
