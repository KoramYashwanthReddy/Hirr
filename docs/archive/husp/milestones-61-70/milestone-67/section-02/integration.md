# Module 67: Integration with Module 66 (Skill Matching Engine)

## 1. Architectural Handshake & Separation of Concerns

Module 66 (Skill Matching) and Module 67 (Eligibility Matching) provide complementary but strictly separated intelligence:

| Dimension | Module 66 (Skill Matching) | Module 67 (Eligibility Matching) |
| :--- | :--- | :--- |
| **Domain** | Technical and professional skills | Experience duration, degrees, certifications, employment rules |
| **Output Type**| Quantitative percentage score (0–100%) | Categorical compliance status (`ELIGIBLE`, `INELIGIBLE`, etc.) |
| **Scoring Formula** | $(0.70 \times C_{req}) + (0.30 \times C_{pref})$ | Rule-based Boolean decision tree |
| **Failure Effect** | Lowers composite score | Renders candidate `INELIGIBLE` or `INSUFFICIENT_INFO` |

---

## 2. Reused Module 66 Capabilities

Module 67 directly leverages Module 66 without code duplication:
- **`SkillTaxonomyRegistry`**: Normalizes skill tokens found in candidate employment descriptions.
- **Skill Disaggregation**: Reuses `SkillRequirementType` (`REQUIRED` vs `PREFERRED`) design patterns.
- **Combined Evaluation Endpoint**: The `POST /api/v1/search/eligibility/combined` endpoint invokes both engines in parallel and packages results into `CombinedCandidateEvaluationResponseDto`:
  - `skillMatch`: Complete Module 66 `SkillMatchResponseDto`.
  - `eligibilityMatch`: Complete Module 67 `CandidateEligibilityResponseDto`.

---

## 3. Score Independence Guarantee

The system **never blends** the Module 66 skill match score and Module 67 eligibility status into an arbitrary unified percentage (e.g. "72% overall score"). Doing so would conceal disqualifying criteria (e.g. a candidate with 100% skill match but 0 degrees and an expired certification). Both dimensions remain independently visible and explainable in the UI and API.

