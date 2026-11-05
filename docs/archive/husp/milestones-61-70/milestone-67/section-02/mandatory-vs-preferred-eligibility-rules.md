# Module 67: Mandatory vs Preferred Eligibility Rules

## 1. Disaggregation Principles

A fundamental principle of Module 67 is the strict disaggregation of mandatory requirements from preferred qualifications:

1. **Mandatory Criteria (`REQUIRED`)**:
   - Must be satisfied for the candidate to perform the role (e.g. minimum 3 years experience, Bachelor's degree, active AWS certification).
   - Failing any mandatory criterion results in an immediate verdict of **`INELIGIBLE`**.
   - Preferred qualifications can **never** compensate for or override a failed mandatory rule.
2. **Preferred Criteria (`PREFERRED`)**:
   - Desirable secondary qualifications (e.g. Master's degree preferred, bonus certification).
   - Missing preferred criteria does not penalize eligibility or cause disqualification.
   - When all mandatory criteria pass and preferred criteria are missing, the candidate is marked **`ELIGIBLE`**.

---

## 2. Decision Matrix

| Mandatory Criteria Status | Preferred Criteria Status | Overall Eligibility Status |
| :---: | :---: | :---: |
| **All Met & Verified** | All Met | **`ELIGIBLE`** |
| **All Met & Verified** | Partially Met / Missing | **`ELIGIBLE`** |
| **All Met, but Unverified Certs** | Any | **`POTENTIALLY_ELIGIBLE`** |
| **One or More Failed** | Any | **`INELIGIBLE`** |
| **Mandatory Info Missing** | Any | **`INSUFFICIENT_INFORMATION`** |
| **No Requirements Defined** | Any | **`NOT_EVALUATED`** |

---

## 3. Separation from Percentage Scoring

Unlike skill matching (which computes a percentage coverage score), eligibility is a **rule-based compliance decision**. Module 67 does not calculate arbitrary eligibility percentages (e.g. "80% eligible"). A candidate either satisfies mandatory prerequisites, fails them, or requires manual human review.

