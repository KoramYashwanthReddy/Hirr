# Module 17 — Assessment Engine & Scoring Rules

## 1. Overview

HirrApp supports structured assessments and rubrics configured per job posting. Assessments serve two complementary roles in the recruitment funnel:
1. **Automated Qualification Screening**: Instant, deterministic rule checking performed on candidate profile credentials and dynamic application form answers.
2. **Reviewer Scorecards & Assessment Submission**: Authorized recruiters and hiring managers grade candidate responses across configured criteria items using standardized rating scales, pass/fail gates, or numeric scores.

---

## 2. Server-Controlled Scoring Semantics

To guarantee data integrity and prevent candidate score inflation, all scoring calculations are strictly computed server-side:

### 2.1 Weighting and Percentage Normalization
Every criterion item carries an integer weight (`weight`, default 20) and a min/max score range (e.g. 1 to 5).
- **Item Percentage**:
  - For `PASS_FAIL`: `passed ? 100.0 : 0.0`
  - For `RATING_SCALE` / `NUMERIC_THRESHOLD`:
    $$\text{itemPercent} = \max\left(0.0, \min\left(100.0, \frac{\text{score}}{\text{maxScore}} \times 100.0\right)\right)$$
- **Total Weighted Percentage**:
  $$\text{totalScore} = \frac{\sum (\text{itemPercent}_i \times \text{weight}_i)}{\sum \text{weight}_i}$$
  Rounded to 2 decimal places using `RoundingMode.HALF_UP`.

### 2.2 Qualification Gate
A candidate is evaluated as qualified (`isQualified = true`) if and only if:
1. Every criterion marked as mandatory (`isRequired = true`) is satisfied (`passed = true`).
2. The calculated `totalScore` meets or exceeds `minimumPassingScore` (default 70.0%).

---

## 3. Human Review & Second Review Workflow

HirrApp enforces human oversight for all screening decisions:
1. **Draft State (`IN_PROGRESS`)**:
   Reviewers can save partial evaluations without triggering automated status transitions.
2. **Second Review Request (`NEEDS_REVIEW`)**:
   When candidate qualifications are ambiguous or near the margin, the primary reviewer can request a second opinion (`isSecondReviewRequested = true`, `secondReviewerId`). The application is flagged for secondary review without premature progression.
3. **Completed Submission (`COMPLETED`)**:
   Finalizes item scores, overall score, and recommendation (`SHORTLIST`, `REJECT`, `NEEDS_MORE_INFO`, `ESCALATE`).
4. **Auditable Override**:
   Reviewers can override automated evaluation outcomes by providing mandatory `summaryNotes`. Every override records the actor, timestamp, previous score, and new score in `SuperAdminAuditLog`.

---

## 4. Anti-Tampering & Security Controls

- **Candidate Immutability**: Candidates cannot submit or alter assessment scores.
- **Hidden Answer Keys**: Internal scoring thresholds and reviewer evaluation notes are never exposed via candidate-facing APIs.
- **No AI Ranking**: Scores reflect purely mathematical calculations over explicit rubric weights and human evaluations.

