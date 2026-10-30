# Module 23: Competency Rubrics, Rating Validation & Evidence Rules

## 1. Executive Summary

A core objective of Module 23 is eliminating ungrounded, arbitrary ratings. Instead of allowing interviewers to enter arbitrary numbers without justification, the evaluation engine enforces:
1. **Bounded Rating Validation**: Every submitted score must satisfy $\text{ratingScaleMin} \le \text{score} \le \text{ratingScaleMax}$.
2. **Mandatory Evidence Constraints**: For critical competencies, written justifications are required to meet minimum character lengths (e.g., $\ge 20$ characters of specific code review or architecture rationale).
3. **Deterministic Score Calculation**: Overall scores are computed using weighted averages with round-half-up precision ($0.1$ scale).
4. **Separation of Assessment from Hiring Decisions**: An overall recommendation (`STRONG_HIRE`, `HIRE`, `CONSIDER`, `HOLD`, `NO_HIRE`) is treated as structured evidence for the hiring committee (Module 24), not an automatic hire/reject action.

---

## 2. Competency Categories & Standard Rubrics

| Competency Category | Core Focus | Example Evaluation Guidance | Required Evidence? |
|:---|:---|:---|:---:|
| `TECHNICAL_SKILLS` | Coding proficiency, syntax, framework idioms | 1 = Inadequate, 3 = Meets Standard, 5 = Role Model | Yes (Min 20 chars) |
| `PROBLEM_SOLVING` | Algorithmic analysis, time/space complexity | Evaluates edge cases, optimization, data structure choice | Yes (Min 20 chars) |
| `SYSTEM_DESIGN` | Scalability, trade-off analysis, persistence | Evaluates caching, replication, fault tolerance | Optional |
| `COMMUNICATION` | Clarity of thought, structured explanation | Evaluates active listening, articulate technical descriptions | Optional |
| `CULTURE_ADD` | Growth mindset, ethical engineering, ownership | Evaluates team alignment, curiosity, and mentoring | Optional |
| `LEADERSHIP` | Mentorship, cross-functional drive | Evaluates stakeholder alignment and initiative | Optional |

---

## 3. Deterministic Scoring Algorithm

The overall score is calculated as the weighted arithmetic mean of all scored criteria:

$$\text{OverallScore} = \text{round}\left(\frac{\sum_{i=1}^{n} (\text{weight}_i \times \text{score}_i)}{\sum_{i=1}^{n} \text{weight}_i}, 1\right)$$

- **Rounding**: `RoundingMode.HALF_UP` to 1 decimal place (e.g., $4.27 \to 4.3$).
- **Bounds**: Always clamped within $1.0$ and $5.0$.
- **Optional Criteria**: If an optional criterion is not scored, its weight is excluded from the denominator.
- **Strict Prohibition**: Missing scores are never silently coerced to 0 or negative numbers.

---

## 4. Overall Recommendation Enum

```java
public enum EvaluationRecommendation {
    STRONG_HIRE,   // Unambiguous positive endorsement, top percentile
    HIRE,          // Meets all technical and behavioral requirements
    CONSIDER,      // Mixed signals, requires review or follow-up probe
    HOLD,          // Borderline or talent pool hold
    NO_HIRE        // Did not meet fundamental bar for the role
}
```

- Every final evaluation submission **must** include an explicit `recommendation`.
- The recommendation is attributed to the specific interviewer and submitted along with written summary comments, strengths, and weaknesses/concerns.

