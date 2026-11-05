# HUSP Module 70 — Comparison Dimensions and Evaluation Framework

## 1. Overview

Module 70 unifies seven (7) primary recruitment dimensions plus two derived meta-dimensions into a standardized, consistent evaluation framework.

Each candidate in a comparison cohort ($2 \le K \le 10$) is evaluated against identical requirements defined in the common job requisition.

---

## 2. Standardized Evaluation Dimensions

| Dimension | Originating Module | Benchmark Requirement | Candidate Status Classifications |
|:---|:---:|:---|:---|
| **`REQUIRED_SKILLS`** | Module 66 | 100% Mandatory Skills | `SATISFIED`, `PARTIAL`, `MISSING`, `UNRECOGNIZED` |
| **`PREFERRED_SKILLS`** | Module 66 | Preferred Requisition Skills | `SATISFIED`, `PARTIAL`, `MISSING`, `NOT_EVALUATED` |
| **`TOTAL_EXPERIENCE`** | Module 67 | Total Cumulative Career Tenure | Recorded Years (e.g. `6.5 Years`) |
| **`RELEVANT_EXPERIENCE`** | Module 67 | Requisition Relevant Threshold | `MET`, `EXCEEDS`, `BELOW`, `INSUFFICIENT_INFORMATION` |
| **`EDUCATION`** | Module 67 | Minimum Required Degree Level | `QUALIFICATION_MET`, `QUALIFICATION_PARTIAL`, `QUALIFICATION_NOT_MET`, `QUALIFICATION_NOT_PROVIDED` |
| **`CERTIFICATIONS`** | Module 67 | Required/Preferred Certifications | `VERIFIED`, `EXPIRED`, `NOT_RECORDED`, `NOT_EVALUATED` |
| **`ELIGIBILITY`** | Module 67 | Mandatory Compliance Gates | `ELIGIBLE`, `POTENTIALLY_ELIGIBLE`, `INSUFFICIENT_INFORMATION`, `INELIGIBLE` |
| **`COMPETENCY_COVERAGE`**| Module 69 | 7 Functional Competencies | `SATISFIED`, `MISSING` |
| **`MATCH_SCORE`** | Module 68 | Calibrated Weighted Formula | Quantitative `0.0 - 100.0` Score and Quality Tier |

---

## 3. Side-by-Side Matrix Structure

In the comparison matrix ([`ComparisonMatrixRowDto`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-search-service/src/main/java/com/hyrrapp/search/comparison/ComparisonMatrixRowDto.java)), every criterion is represented as a structured row:

```json
{
  "dimension": "REQUIRED_SKILLS",
  "criterionKey": "REQ_SKILL_JAVA",
  "criterionLabel": "Skill: Java",
  "required": true,
  "requirementBenchmark": "Required",
  "valuesPerCandidate": {
    "1": "Satisfied (Java)",
    "2": "Satisfied (Java)",
    "3": "Missing"
  },
  "statusPerCandidate": {
    "1": "SATISFIED",
    "2": "SATISFIED",
    "3": "MISSING"
  }
}
```

### Visual Representation in Frontend:
| Dimension | Requirement / Criterion | Benchmark | Candidate 1 (Alice) | Candidate 2 (Bob) | Candidate 3 (Charlie) |
|:---|:---|:---:|:---:|:---:|:---:|
| **MATCH_SCORE** | Overall Match Score | 100.0 Max | **88.5 / 100** (STRONG) | **82.0 / 100** (STRONG) | **45.0 / 100** (WEAK) |
| **ELIGIBILITY** | Eligibility Decision | Mandatory Gates | **ELIGIBLE** | **ELIGIBLE** | **INSUFFICIENT_INFO** |
| **REQUIRED_SKILLS**| Required Skills Coverage | 100% Target | **75% (3/4)** | **50% (2/4)** | **25% (1/4)** |
| REQUIRED_SKILLS | Skill: Java | Required | ✅ Satisfied (Java) | ✅ Satisfied (Java) | ✅ Satisfied (Java) |
| REQUIRED_SKILLS | Skill: Spring Boot | Required | ✅ Satisfied (Spring Boot) | ✅ Satisfied (Spring Boot) | ❌ Missing |
| REQUIRED_SKILLS | Skill: PostgreSQL | Required | ✅ Satisfied (PostgreSQL) | ❌ Missing | ❌ Missing |
| REQUIRED_SKILLS | Skill: Docker | Required | ❌ Missing | ❌ Missing | ❌ Missing |
| **PREFERRED_SKILLS**| Preferred Skills Coverage | Preferred | **50% (1/2)** | **100% (2/2)** | **0% (0/2)** |
| **RELEVANT_EXP** | Relevant Experience Match | 3.0 Yrs Min | **6.0 Yrs (MET)** | **8.0 Yrs (EXCEEDS)** | **2.0 Yrs (BELOW)** |
| **EDUCATION** | Educational Qualification | Bachelor's | B.Tech CS (MET) | M.S. SE (MET) | Not Provided |
| **CERTIFICATIONS** | Verified Certifications | Certifications | 1 Verified (CKA) | 1 Verified (AWS) | None Recorded |
| **COMPETENCIES** | Competency: Backend | Engineering | ✅ Covered | ✅ Covered | ❌ Missing |

---

## 4. Preservation of Evaluative Distinction

1. **Eligibility vs Numerical Match**: Eligibility reflects binary compliance (work authorization, mandatory qualification), whereas match score reflects dimensional alignment. An ineligible candidate may have high skill overlap, but remains non-compliant.
2. **Missing Information vs Disqualification**: When educational credentials or employment intervals are missing in a candidate profile, the engine records `QUALIFICATION_NOT_PROVIDED` or `INSUFFICIENT_INFORMATION`. It does not automatically penalize the candidate as fraudulent or permanently ineligible.
3. **Requirement Freshness**: Every comparison records `evaluatedAt` and `scoringConfigVersion` to prevent cached results from appearing valid across requirement edits.

