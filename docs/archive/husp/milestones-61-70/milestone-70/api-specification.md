# HUSP Module 70 — REST API Specification

## 1. Overview

Module 70 exposes six (6) REST endpoints under the base path `/api/v1/search/comparison`. All endpoints enforce Spring Security authentication and role-based access control (`ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_COMPANY_ADMIN`).

---

## 2. Endpoints Summary

| Method | Path | Summary | Roles Permitted |
|:---|:---|:---|:---|
| `POST` | `/api/v1/search/comparison/evaluate` | Evaluates a candidate cohort against a job requisition | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN` |
| `POST` | `/api/v1/search/comparison/save` | Saves a candidate comparison snapshot | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN` |
| `GET` | `/api/v1/search/comparison/saved` | Lists all saved comparisons for current tenant | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN` |
| `GET` | `/api/v1/search/comparison/saved/{id}`| Retrieves saved comparison metadata and references | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN` |
| `DELETE`| `/api/v1/search/comparison/saved/{id}`| Deletes a saved comparison snapshot | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN` |
| `POST` | `/api/v1/search/comparison/export` | Streams an RFC-4180 CSV export of comparison | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN` |

---

## 3. Detailed Endpoint Contracts

### 3.1 `POST /api/v1/search/comparison/evaluate`

#### Request Body:
```json
{
  "jobId": 101,
  "candidateIds": [1, 2, 3],
  "comparisonName": "Backend Hiring Shortlist",
  "refreshEvaluations": false
}
```

#### Response (200 OK):
```json
{
  "success": true,
  "message": "Candidate comparison evaluated successfully",
  "data": {
    "comparisonName": "Backend Hiring Shortlist",
    "jobId": 101,
    "jobTitle": "Senior Backend Engineer",
    "companyName": "Acme Corp",
    "companyId": 10,
    "evaluatedAt": "2026-11-02T20:30:00",
    "scoringConfigVersion": "v1.0.0",
    "candidateCount": 3,
    "candidates": [
      {
        "candidateId": 1,
        "candidateName": "Alice Developer",
        "currentCompany": "TechCorp",
        "headline": "Senior Java Engineer",
        "overallMatchScore": 88.5,
        "matchQualityTier": "STRONG",
        "eligibilityStatus": "ELIGIBLE",
        "requiredSkillCoveragePercent": 75.0,
        "matchedRequiredSkillsCount": 3,
        "totalRequiredSkillsCount": 4,
        "preferredSkillCoveragePercent": 50.0,
        "totalExperienceYears": 6.0,
        "relevantExperienceYears": 6.0,
        "relevantExperienceStatus": "MET",
        "educationMatchStatus": "QUALIFICATION_MET",
        "certificationMatchStatus": "VERIFIED",
        "verifiedCertificationsCount": 1,
        "competencyCoveragePercent": 42.9,
        "candidateStrengths": ["High Required Skill Coverage (75%)", "Relevant Experience Satisfied (6.0 yrs)"],
        "candidateGaps": ["Missing Required Skills: Docker"]
      }
    ],
    "matrixRows": [
      {
        "dimension": "MATCH_SCORE",
        "criterionKey": "OVERALL_MATCH_SCORE",
        "criterionLabel": "Overall Match Score",
        "required": true,
        "valuesPerCandidate": {
          "1": "88.5 / 100",
          "2": "82.0 / 100",
          "3": "45.0 / 100"
        },
        "statusPerCandidate": {
          "1": "STRONG",
          "2": "STRONG",
          "3": "WEAK"
        }
      }
    ],
    "insights": [
      {
        "type": "SHARED_STRENGTH",
        "dimension": "REQUIRED_SKILLS",
        "title": "Shared Core Skill: Java",
        "description": "All 3 candidates in the comparison cohort satisfy the requirement for 'Java'.",
        "candidateIds": [1, 2, 3],
        "evidence": "100% cohort overlap on canonical skill: Java"
      }
    ],
    "overallSummary": "Evaluated 3 candidates against 'Senior Backend Engineer' (Job ID: 101). 2 of 3 candidates are ELIGIBLE. Cohort average match score is 71.8 / 100."
  }
}
```

---

### 3.2 `POST /api/v1/search/comparison/save`

#### Request Body:
```json
{
  "name": "Q4 Senior Java Shortlist",
  "description": "Final 3 candidates for technical screening",
  "jobId": 101,
  "candidateIds": [1, 2, 3],
  "notes": "Top 2 candidates eligible; Candidate 3 requires education verification."
}
```

#### Response (200 OK):
```json
{
  "success": true,
  "message": "Candidate comparison saved successfully",
  "data": {
    "id": 501,
    "comparisonId": "cmp_4f81c9a0b12d",
    "name": "Q4 Senior Java Shortlist",
    "jobId": 101,
    "jobTitle": "Senior Backend Engineer",
    "candidateIds": [1, 2, 3],
    "candidateCount": 3,
    "tenantId": 10,
    "ownerUserId": 100,
    "createdAt": "2026-11-02T20:30:00",
    "updatedAt": "2026-11-02T20:30:00"
  }
}
```

