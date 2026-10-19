# Module 09: Skill Matching Engine & Taxonomy Foundations

## 1. Scope & Objective

The Skill Matching capability in Module 09 provides deterministic, reproducible skill-to-job matching algorithms for candidate evaluation and job recommendation filters without prematurely implementing the complete candidate-to-job scoring engine assigned to Module 16.

Key requirements:
1. Normalize canonical skill names consistently (case-insensitive, trimmed, title-cased).
2. Distinguish required job skills from preferred/optional skills.
3. Compute exact skill coverage percentages.
4. Categorize match strength into standardized tiers (`HIGH_MATCH`, `MODERATE_MATCH`, `LOW_MATCH`, `INSUFFICIENT_DATA`).
5. Account for experience alignment between candidate tenure and job seniority requirements.
6. Handle missing, empty, or unstructured job requirements without false negative conclusions.

---

## 2. Skill Matching Algorithm

### 2.1 Formula & Calculation

$$\text{Total Applicable Skills} = N_{\text{required}} + N_{\text{preferred}}$$

$$\text{Matched Skills Count} = |S_{\text{user}} \cap (S_{\text{required}} \cup S_{\text{preferred}})|$$

$$\text{Coverage Percentage} = \begin{cases} 
0.0\% & \text{if } \text{Total Applicable Skills} = 0 \text{ (INSUFFICIENT\_DATA)} \\
\text{round}\left(\frac{\text{Matched Skills Count}}{\text{Total Applicable Skills}} \times 100, 1\right) & \text{otherwise}
\end{cases}$$

### 2.2 Match Status Tiers

| Coverage Range | Match Status | Description | Recommendation Impact |
|---|---|---|---|
| $\ge 75.0\%$ | `HIGH_MATCH` | Candidate possesses $\ge 3/4$ of required/preferred competencies. | High ranking boost in job recommendation feed. |
| $50.0\% - 74.9\%$ | `MODERATE_MATCH` | Core competencies covered with minor skill gaps. | Standard candidate placement; eligible for skill gap recommendations. |
| $< 50.0\%$ | `LOW_MATCH` | Major skill gaps identified across required tech stack. | Lower placement; suggested for upskilling/learning paths. |
| $0$ Job Skills | `INSUFFICIENT_DATA` | Job posting has no structured skill requirements specified. | Neutral rank; no penalty applied to candidate. |

---

## 3. Handling Edge Cases & Data Integrity

1. **Duplicate Skills**: Normalized into lowercase sets before comparison; a duplicate skill in job or user profile is counted exactly once.
2. **Missing User Skills**: If a user has no skills recorded, returns 0.0% coverage with missing skills list, but does not label as unsuited for employment.
3. **Jobs Without Skills**: Returns `INSUFFICIENT_DATA` status with neutral 0.0% coverage rather than failing or hallucinating requirements.
4. **Additional User Skills**: Skills possessed by the candidate that are not in the job requirements are identified and surfaced in `additionalUserSkills` as bonus domain competencies.
