# Module 69: Multi-Candidate Job Requirement Comparison

## 1. Overview

Recruitment workflows often require comparing a shortlisted cohort of 2 to 10 candidates against the exact requirements of an open job requisition. Rather than evaluating each candidate in isolation, recruiters need to see:
1. Which mandatory skills are satisfied by **all** candidates.
2. Which mandatory skills are satisfied by **only one** candidate (unique strengths).
3. Which critical requirements are **missing across the entire cohort** (common talent gaps).

---

## 2. Requisition Skill Extraction & Partitioning

Job requisition requirements are sourced from `search_job_projections` (`JobSearchProjection`) and partitioned via Module 66 conventions:
- **Mandatory Requirements (`REQUIRED`)**: Core non-negotiable prerequisites (first 65% of requisition skills or explicitly flagged).
- **Soft Requirements (`PREFERRED`)**: Advantageous auxiliary skills (remaining 35% of requisition skills).

---

## 3. Cohort Requirement Classification Logic

For each required or preferred job skill $R_j$:

| Condition | Classification | Outcome |
| :--- | :--- | :--- |
| Present in **all** $K$ candidate profiles | `sharedJobSkills` | Baseline requirement met by entire cohort. |
| Present in **exactly 1** candidate profile | `candidateStrengths[candidateId]` | Competitive differentiator for that candidate. |
| Present in **0** candidate profiles | `commonGaps` | Requisition risk: no candidate in cohort meets this requirement. |
| Present in $2 \dots K-1$ candidate profiles | `Partially Satisfied` | Available in candidate subset. |

---

## 4. Requisition Matrix Representation

The response DTO (`CandidateJobComparisonResponseDto`) outputs a structured comparison matrix (`requirementComparisonMatrix`):

```json
{
  "jobId": 401,
  "jobTitle": "Senior Backend Engineer",
  "companyName": "Acme Corp",
  "requiredSkills": ["Java", "Spring Boot", "PostgreSQL", "Kubernetes"],
  "preferredSkills": ["Docker", "AWS"],
  "sharedJobSkills": ["Java", "Spring Boot"],
  "candidateStrengths": {
    "101": ["PostgreSQL"],
    "102": ["Docker"]
  },
  "commonGaps": ["Kubernetes"],
  "comparisonSummary": "Comparison of 2 candidates against Senior Backend Engineer (Acme Corp). 2 required skills shared by all candidates: Java, Spring Boot. Critical gaps missing across all profiles: Kubernetes."
}
```

