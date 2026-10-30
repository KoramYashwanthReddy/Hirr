# Module 17 — Qualification Evaluation Decision Matrix

## 1. Decision Matrix Overview

The `CandidateScreeningRulesEngine` processes candidates through a deterministic decision matrix. The evaluation outcome is computed from individual item outcomes, required criterion satisfaction, and overall weighted score comparison against `minimumPassingScore`.

---

## 2. Item Evaluation Decision Matrix

| Category | Input Candidate Data | Condition Evaluated | Outcome | Reason Code |
|:---|:---|:---|:---:|:---|
| **EXPERIENCE** | `totalYearsOfExperience` | Candidate exp >= minScore threshold | `PASS` | `EXPERIENCE_THRESHOLD_MET` |
| | | Candidate exp < minScore threshold | `FAIL` | `EXPERIENCE_BELOW_THRESHOLD` |
| | | Candidate exp is null / unspecified | `INCOMPLETE` | `EXPERIENCE_DATA_MISSING` (missingData=true) |
| **SKILL** | `skills` | Profile contains skill matching name (case-insensitive) | `PASS` | `SKILL_REQUIREMENT_MATCHED` |
| | | Profile has skills, but skill not present | `FAIL` | `SKILL_NOT_FOUND` |
| | | Profile skills list is null or empty | `INCOMPLETE` | `SKILL_DATA_MISSING` (missingData=true) |
| **QUALIFICATION** | `educations` | Degree or field of study matches requirement | `PASS` | `QUALIFICATION_MATCHED` |
| | | Degree requires equivalence verification (optional) | `NEEDS_REVIEW` | `QUALIFICATION_REQUIRES_REVIEW` |
| | | Profile has no education entries | `INCOMPLETE` | `EDUCATION_DATA_MISSING` (missingData=true) |
| **CERTIFICATION**| `certifications` | Candidate holds verified certification | `PASS` | `CERTIFICATION_VERIFIED` |
| | | Candidate lacks certification (required) | `FAIL` | `CERTIFICATION_MISSING` |
| | | Candidate certifications not listed | `INCOMPLETE` | `CERTIFICATION_DATA_MISSING` (missingData=true) |
| **WORK_AUTH** | `formAnswersJson` / Profile | Confirmed legal authorization (yes, citizen, PR) | `PASS` | `WORK_AUTH_CONFIRMED` |
| | | Explicitly lacks work authorization | `FAIL` | `WORK_AUTH_INELIGIBLE` |
| | | Unanswered or ambiguous | `NEEDS_REVIEW` | `WORK_AUTH_UNSPECIFIED` |
| **LOCATION** | Profile location & preferences | Aligns with job location or job is remote | `PASS` | `LOCATION_COMPATIBLE` |
| | | Remote mismatch / on-site verification needed | `NEEDS_REVIEW` | `LOCATION_REQUIRES_REVIEW` |
| **QUESTION** | `formAnswersJson` | Answer satisfies question criteria | `PASS` | `SCREENING_QUESTION_PASSED` |
| | | Answer does not satisfy criteria / negative | `FAIL` | `SCREENING_QUESTION_FAILED` |
| | | Answer missing (required question) | `INCOMPLETE` | `QUESTION_ANSWER_MISSING` (missingData=true) |

---

## 3. Overall Outcome Determination

```
                     ┌──────────────────────────────────┐
                     │   Evaluate All Criteria Items    │
                     └────────────────┬─────────────────┘
                                      │
            ┌─────────────────────────┼─────────────────────────┐
            │                         │                         │
     Any Required Item         Any Required Item         Any Required Item
          Failed?                 Incomplete?             Needs Review?
            │                         │                         │
            ▼ (YES)                   ▼ (YES)                   ▼ (YES)
    ┌───────────────┐         ┌───────────────┐         ┌───────────────┐
    │ Overall: FAIL │         │  INCOMPLETE   │         │ NEEDS_REVIEW  │
    └───────────────┘         └───────────────┘         └───────────────┘
            │ (NO)                    │ (NO)                    │ (NO)
            └─────────────────────────┼─────────────────────────┘
                                      │
                                      ▼
                        Calculate Weighted Total Score
                                      │
                         ┌────────────┴────────────┐
                         │                         │
            Score >= minimumPassingScore?       Score < minimumPassingScore?
                         │                         │
                         ▼                         ▼
                 ┌───────────────┐         ┌───────────────┐
                 │ Overall: PASS │         │ Overall: FAIL │
                 │ isQualified=T │         │ isQualified=F │
                 └───────────────┘         └───────────────┘
```

---

## 4. Distinction Between Failure and Missing Data

To prevent unfair candidate discrimination:
- **`FAIL`**: Explicit evidence confirms the candidate does not meet a requirement (e.g., candidate entered "2 years" when 5 years required).
- **`INCOMPLETE`**: The candidate profile or application lacks the necessary input data to evaluate the criterion (`missingData = true`). It indicates an informational gap, not a confirmed disqualification.
- **`TECHNICAL_ERROR`**: Under zero circumstances is a technical evaluation error (e.g., database timeout) converted to a candidate `PASS`.

