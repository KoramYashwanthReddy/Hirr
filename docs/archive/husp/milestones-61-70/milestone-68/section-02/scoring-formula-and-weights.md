# Module 68: Candidate Match Explanation — Scoring Formula & Weights

## 1. Mathematical Framework

The match score calculation is an explainable, deterministic linear combination of evaluated candidate attributes across five core dimensions. Every candidate evaluation yields a transparent mathematical proof demonstrating how each dimension contributed to the final score ($0.0$ to $100.0$).

---

## 2. Dimension Weights & Baseline Model

The default scoring model (`v1.0.0`) assigns baseline weights ($w_i$) totaling $1.00$ ($100\%$):

| Dimension Key | Default Weight ($w_i$) | Dimension Description |
| :--- | :--- | :--- |
| `REQUIRED_SKILLS` | **0.35** (35%) | Satisfaction of mandatory technical and functional skills defined on the requisition. |
| `PREFERRED_SKILLS` | **0.10** (10%) | Satisfaction of optional, nice-to-have skills that augment candidate suitability. |
| `RELEVANT_EXPERIENCE`| **0.25** (25%) | Candidate's verified experience in the specific domain or role compared against required minimums. |
| `EDUCATION` | **0.15** (15%) | Academic qualification attainment relative to the requisition's minimum degree level. |
| `CERTIFICATIONS` | **0.15** (15%) | Possession of active, valid professional credentials or licenses required/preferred. |
| **Sum** | **1.00** (100%) | Baseline Total |

---

## 3. Dynamic Weight Redistribution Algorithm

Requisitions vary widely in their requirements:
- A junior software developer requisition may specify required skills and education, but zero required or preferred certifications.
- An urgent contractor requisition may specify required skills and experience, but zero preferred skills and zero education requirements.

### Non-Penalization Guarantee
A candidate must never be penalized (e.g. capped at 85% or 70%) simply because a job requisition did not define any criteria for a given dimension.

### Normalization Formula
When a dimension $k$ is marked as non-applicable ($applicable = false$):
1. Let $\mathcal{A}$ be the set of applicable dimensions for requisition $J$.
2. Compute the sum of baseline weights for all applicable dimensions:
   $$W_{\text{active}} = \sum_{j \in \mathcal{A}} w_j$$
3. For each active dimension $i \in \mathcal{A}$, calculate its normalized effective weight ($w'_i$):
   $$w'_i = \frac{w_i}{W_{\text{active}}}$$
4. For non-applicable dimensions $k \notin \mathcal{A}$, effective weight $w'_k = 0.0$.
5. Verification invariant:
   $$\sum_{i \in \mathcal{A}} w'_i = 1.00$$

### Example: Requisition with No Certifications and No Preferred Skills
- Applicable dimensions:
  - `REQUIRED_SKILLS` ($w = 0.35$)
  - `RELEVANT_EXPERIENCE` ($w = 0.25$)
  - `EDUCATION` ($w = 0.15$)
- $W_{\text{active}} = 0.35 + 0.25 + 0.15 = 0.75$.
- Normalized weights:
  - $w'_{\text{REQUIRED\_SKILLS}} = \frac{0.35}{0.75} \approx 0.4667$ (46.67%)
  - $w'_{\text{RELEVANT\_EXPERIENCE}} = \frac{0.25}{0.75} \approx 0.3333$ (33.33%)
  - $w'_{\text{EDUCATION}} = \frac{0.15}{0.75} = 0.2000$ (20.00%)
  - Total effective weight = $0.4667 + 0.3333 + 0.2000 = 1.0000$ ($100\%$).

---

## 4. Overall Match Score Calculation

The overall candidate match score is calculated as:
$$\text{OverallScore} = \sum_{i \in \mathcal{A}} \left(\text{RawScore}_i \times w'_i\right)$$

Where:
- $\text{RawScore}_i \in [0.0, 100.0]$ is the raw dimension performance percentage.
- $w'_i$ is the normalized effective weight.
- The resulting $\text{OverallScore}$ is rounded to one decimal place ($[0.0, 100.0]$).

### Human-Readable Formula Representation
The engine constructs and outputs an explicit formula string in every response:
```text
Score = (ReqSkills: 90.0 * 0.467) + (RelExp: 100.0 * 0.333) + (Edu: 100.0 * 0.200) = 95.3%
```

---

## 5. Match Quality Tiers

Candidates are classified into deterministic quality tiers based on their rounded overall match score:

| Score Range | Match Quality Tier | UX Badge Color | Semantic Interpretation |
| :--- | :--- | :--- | :--- |
| **90.0 – 100.0** | `EXCELLENT_MATCH` | Green (`#10b981`) | Exceptional fit satisfying virtually all mandatory and preferred criteria. |
| **75.0 – 89.9** | `STRONG_MATCH` | Indigo (`#3b82f6`) | Strong fit meeting all mandatory requirements with minor preferred gaps. |
| **60.0 – 74.9** | `MODERATE_MATCH` | Amber (`#f59e0b`) | Solid foundation; meets primary requirements with some experience/skill deficiencies. |
| **40.0 – 59.9** | `LIMITED_MATCH` | Orange (`#f97316`) | Significant requirement gaps; requires substantial upskilling or role tailoring. |
| **0.0 – 39.9** | `POOR_MATCH` | Red (`#ef4444`) | Minimal alignment with requisition requirements. |

