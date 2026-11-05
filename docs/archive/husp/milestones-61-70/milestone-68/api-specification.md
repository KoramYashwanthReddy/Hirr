# Module 68: Candidate Match Explanation — API Specification

## 1. Endpoint Overview

All Candidate Match Explanation APIs are exposed under the base path `/api/v1/search/match-explanation` on the Search Service.

| Method | Endpoint | Description | Security / Role |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/search/match-explanation/evaluate` | Evaluates single candidate against a job requisition with full evidence breakdown. | `RECRUITER`, `HIRING_MANAGER`, `ADMIN` |
| `POST` | `/api/v1/search/match-explanation/batch` | Evaluates and ranks a cohort of candidates (up to 50) against a job requisition. | `RECRUITER`, `HIRING_MANAGER`, `ADMIN` |
| `POST` | `/api/v1/search/match-explanation/compare` | Compares 2 to 5 candidates side-by-side against a job requisition. | `RECRUITER`, `HIRING_MANAGER`, `ADMIN` |
| `GET` | `/api/v1/search/match-explanation/config` | Retrieves the active match scoring configuration and dimension weights. | Authenticated Users |
| `PUT` | `/api/v1/search/match-explanation/config` | Updates scoring dimension weights (requires weights to sum to 1.00). | `ADMIN` only |

---

## 2. API Contracts & Payloads

### 2.1 Single Candidate Evaluation (`POST /evaluate`)

#### Request
```json
{
  "candidateId": "cand-9872",
  "jobId": "job-401",
  "includeDetailedEvidence": true,
  "scoringConfig": null
}
```

#### Response (`200 OK`)
```json
{
  "candidateId": "cand-9872",
  "jobId": "job-401",
  "overallMatchScore": 95.3,
  "matchQualityTier": "EXCELLENT_MATCH",
  "isEligible": true,
  "eligibilityStatus": "ELIGIBLE",
  "unmetMandatoryReasons": [],
  "scoringFormula": "Score = (ReqSkills: 90.0 * 0.467) + (RelExp: 100.0 * 0.333) + (Edu: 100.0 * 0.200) = 95.3%",
  "dimensionScores": [
    {
      "dimension": "REQUIRED_SKILLS",
      "rawScore": 90.0,
      "weight": 0.4667,
      "weightedContribution": 42.0,
      "applicable": true,
      "statusExplanation": "Matched 9 of 10 required skills."
    },
    {
      "dimension": "PREFERRED_SKILLS",
      "rawScore": 0.0,
      "weight": 0.0,
      "weightedContribution": 0.0,
      "applicable": false,
      "statusExplanation": "No preferred skills specified on requisition; weight redistributed."
    },
    {
      "dimension": "RELEVANT_EXPERIENCE",
      "rawScore": 100.0,
      "weight": 0.3333,
      "weightedContribution": 33.33,
      "applicable": true,
      "statusExplanation": "4.5 years relevant experience satisfies 3.0 year minimum."
    },
    {
      "dimension": "EDUCATION",
      "rawScore": 100.0,
      "weight": 0.2000,
      "weightedContribution": 20.0,
      "applicable": true,
      "statusExplanation": "Candidate has Bachelors degree, matching minimum requirement."
    },
    {
      "dimension": "CERTIFICATIONS",
      "rawScore": 0.0,
      "weight": 0.0,
      "weightedContribution": 0.0,
      "applicable": false,
      "statusExplanation": "No certifications specified on requisition; weight redistributed."
    }
  ],
  "requirementCounts": {
    "totalRequired": 12,
    "satisfiedRequired": 11,
    "partiallySatisfiedRequired": 1,
    "missingRequired": 0,
    "insufficientInfoRequired": 0,
    "totalPreferred": 0,
    "satisfiedPreferred": 0,
    "partiallySatisfiedPreferred": 0,
    "missingPreferred": 0,
    "insufficientInfoPreferred": 0
  },
  "matchedRequirements": [
    {
      "evidenceId": "ev-skill-java",
      "category": "REQUIRED_SKILL",
      "requirementName": "Java",
      "requiredValue": "ADVANCED",
      "candidateValue": "EXPERT",
      "status": "MATCHED",
      "mandatory": true,
      "contributionPoints": 10.0,
      "weight": 0.1,
      "plainEnglishExplanation": "Candidate has Java at EXPERT level (Required: ADVANCED). Fully matches.",
      "sourceSubsystem": "MODULE_66_SKILL_ENGINE",
      "verified": true
    }
  ],
  "partiallyMatchedRequirements": [],
  "missingRequirements": [],
  "algorithmicTransparencyDisclaimer": "Evaluation generated deterministically by HUSP Module 68 against configured requisition requirements. This is an informational assessment and does not constitute an automated employment decision."
}
```

---

### 2.2 Batch Evaluation & Candidate Ranking (`POST /batch`)

#### Request
```json
{
  "candidateIds": ["cand-101", "cand-102", "cand-103"],
  "jobId": "job-401",
  "sortBy": "ELIGIBILITY_AND_SCORE",
  "includeDetailedEvidence": false
}
```

#### Response (`200 OK`)
```json
{
  "jobId": "job-401",
  "totalEvaluated": 3,
  "rankedCandidates": [
    {
      "candidateId": "cand-101",
      "jobId": "job-401",
      "overallMatchScore": 95.3,
      "matchQualityTier": "EXCELLENT_MATCH",
      "isEligible": true,
      "eligibilityStatus": "ELIGIBLE"
    },
    {
      "candidateId": "cand-103",
      "jobId": "job-401",
      "overallMatchScore": 82.0,
      "matchQualityTier": "STRONG_MATCH",
      "isEligible": true,
      "eligibilityStatus": "ELIGIBLE"
    },
    {
      "candidateId": "cand-102",
      "jobId": "job-401",
      "overallMatchScore": 88.5,
      "matchQualityTier": "STRONG_MATCH",
      "isEligible": false,
      "eligibilityStatus": "INELIGIBLE"
    }
  ],
  "executionTimeMs": 14
}
```

*Ranking Note*: In `ELIGIBILITY_AND_SCORE` sorting mode, candidates with `ELIGIBLE` status rank before `INELIGIBLE` candidates regardless of technical match score, ensuring compliant prioritization.

---

### 2.3 Candidate Comparison (`POST /compare`)

#### Request
```json
{
  "candidateIds": ["cand-101", "cand-102"],
  "jobId": "job-401",
  "includeEvidenceBreakdown": true
}
```

#### Response (`200 OK`)
```json
{
  "jobId": "job-401",
  "candidateEvaluations": [ ... ],
  "dimensionComparison": [
    {
      "dimension": "REQUIRED_SKILLS",
      "scoresByCandidate": {
        "cand-101": 90.0,
        "cand-102": 85.0
      }
    },
    {
      "dimension": "RELEVANT_EXPERIENCE",
      "scoresByCandidate": {
        "cand-101": 100.0,
        "cand-102": 90.0
      }
    }
  ],
  "relativeAdvantages": {
    "cand-101": ["Higher required skills score (90% vs 85%)", "Meets all mandatory criteria"],
    "cand-102": ["Higher total experience (8 yrs vs 4.5 yrs)"]
  }
}
```

---

### 2.4 Scoring Configuration (`GET / PUT /config`)

#### Request (`PUT /config`)
```json
{
  "configVersion": "v1.1.0",
  "requiredSkillsWeight": 0.40,
  "preferredSkillsWeight": 0.10,
  "relevantExperienceWeight": 0.25,
  "educationWeight": 0.15,
  "certificationsWeight": 0.10
}
```

#### Validation Invariant
The weights must sum to exactly $1.000 \pm 0.001$. If $\sum \ne 1.00$, the endpoint returns `400 Bad Request` with `Weights must sum to 1.00`.

