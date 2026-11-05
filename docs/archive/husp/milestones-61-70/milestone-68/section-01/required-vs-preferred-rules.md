# Module 68: Candidate Match Explanation — Required vs. Preferred Rules

## 1. Architectural Principle: Hard Gates vs. Soft Enhancements

A foundational requirement of enterprise recruitment software is the unambiguous, enforceable distinction between **Mandatory (Required)** criteria and **Preferred (Nice-to-Have)** criteria.

HyrrApp Unified Search Platform establishes two non-negotiable rules:
1. **The Non-Compensation Rule**: Deficiencies in mandatory criteria can *never* be compensated by superior performance in preferred criteria.
2. **The Disaggregation Rule**: Match score and eligibility status represent distinct analytical dimensions and must never be conflated or artificially merged into a single ambiguous number.

---

## 2. The Non-Compensation Rule

In standard recruitment workflows, candidates frequently possess exceptional auxiliary skills (e.g. Docker, Kubernetes, AWS, GraphQL) while lacking a mandatory prerequisite (e.g. 5 years of Core Java experience, an active PMP certification, or legal work authorization).

### Enforcement in Engine:
- If a candidate lacks even a single mandatory criterion:
  - Overall `isEligible` flag is set to `false`.
  - `eligibilityStatus` is evaluated as `INELIGIBLE` (or `INSUFFICIENT_INFORMATION` if data was unverifiable).
  - The deficiency is explicitly appended to `unmetMandatoryReasons` (e.g., `Missing mandatory certification: CISSP`).
- The candidate's `overallMatchScore` is calculated based purely on their actual evaluated attributes across dimensions and **is NOT artificially zeroed out**.
  - A candidate who matches 100% of required skills, but lacks a mandatory background security clearance, will exhibit:
    - `overallMatchScore = 96.0` (Quality Tier: `EXCELLENT_MATCH`)
    - `isEligible = false` (`eligibilityStatus = INELIGIBLE`)
    - `unmetMandatoryReasons = ["Missing mandatory work authorization/clearance"]`
- Recruiters see the complete, unbiased picture: an exceptionally skilled candidate who cannot be placed due to a specific administrative or regulatory barrier.

---

## 3. Disaggregation of Score and Eligibility

| Dimension | Scope | Evaluation Basis | Outcome |
| :--- | :--- | :--- | :--- |
| **Match Score** | Qualification alignment | Weighted combination of 5 dimensions (0.0 to 100.0%) | Objective score, quality tier (`EXCELLENT_MATCH`, etc.) |
| **Eligibility Status** | Requisition compliance | Mandatory threshold verification (Module 67) | Boolean `isEligible`, status enum (`ELIGIBLE`, `INELIGIBLE`) |

### Why Merged Scores Harm Enterprise Recruitment
- Conflating score and eligibility (e.g., zeroing out scores for ineligible candidates) destroys search relevance and hides high-potential candidates who could be routed to alternative requisitions.
- Artificially docking points (e.g., deducting 40 points for a missing certificate) produces uninterpretable scores where 50% could mean a mediocre eligible candidate OR a brilliant ineligible candidate.
- HUSP solves this with full disaggregation: clear scoring + clear eligibility verdicts.

---

## 4. Quantitative Requirement Counts

The response DTO provides explicit quantitative counts via `RequirementCountsDto`:

```json
{
  "totalRequired": 6,
  "satisfiedRequired": 5,
  "partiallySatisfiedRequired": 0,
  "missingRequired": 1,
  "insufficientInfoRequired": 0,
  "totalPreferred": 4,
  "satisfiedPreferred": 3,
  "partiallySatisfiedPreferred": 0,
  "missingPreferred": 1,
  "insufficientInfoPreferred": 0
}
```

### Auditing & Reporting Invariants
- $\text{totalRequired} = \text{satisfiedRequired} + \text{partiallySatisfiedRequired} + \text{missingRequired} + \text{insufficientInfoRequired}$.
- $\text{totalPreferred} = \text{satisfiedPreferred} + \text{partiallySatisfiedPreferred} + \text{missingPreferred} + \text{insufficientInfoPreferred}$.
- If $\text{missingRequired} > 0 \implies \text{isEligible} = \text{false}$.

