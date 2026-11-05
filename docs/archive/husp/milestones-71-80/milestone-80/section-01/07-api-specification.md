# HUSP Module 80: REST API Specification

## 1. Overview

Module 80 exposes three endpoints under `/api/v1/search/ranking-explanation` for single-item explainability, batch explainability, and scoring model configuration inspection.

---

## 2. Endpoints

### 2.1 Explain Single Search Result Ranking
- **Endpoint**: `POST /api/v1/search/ranking-explanation/explain`
- **Security**: Authenticated user (`ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_COMPANY_ADMIN`, `ROLE_USER`)
- **Request Body**:
```json
{
  "searchQuery": "Backend Developer",
  "entityId": "101",
  "entityType": "CANDIDATE",
  "rankingPosition": 1,
  "totalResults": 24,
  "rawRelevanceScore": 0.95,
  "recruitmentMatchScore": 0.88,
  "candidateTitle": "Senior Backend Developer",
  "candidateSkills": ["Java", "Spring Boot", "PostgreSQL"],
  "candidateLocation": "San Francisco, CA",
  "retrievalOrderIndex": 0,
  "tieBreakingApplied": false
}
```
- **Response**:
```json
{
  "explanationId": "exp-a1b2c3d4",
  "entityId": "101",
  "entityType": "CANDIDATE",
  "rankingPosition": 1,
  "totalResults": 24,
  "finalRelevanceScore": 0.99,
  "recruitmentMatchScore": 0.88,
  "eligibilityStatus": "ELIGIBLE",
  "status": "FULL_EXPLANATION",
  "scoringModelVersion": "v1.0.0",
  "personalizationInfluenced": false,
  "personalizationBoost": 0.0,
  "personalizationFactors": [],
  "requiredSkillsMatched": ["Java", "Spring Boot"],
  "preferredSkillsMatched": ["PostgreSQL"],
  "missingCriteria": [],
  "factorContributions": [
    {
      "category": "QUERY_RELEVANCE",
      "factorName": "Base Retrieval Relevance",
      "direction": "BASELINE",
      "numericalContribution": 0.85,
      "configuredWeight": "0.85 (Base)",
      "description": "Default baseline relevance score for candidates matching query filter",
      "evidenceText": "Candidate retrieved in initial search response for query \"Backend Developer\""
    },
    {
      "category": "ROLE_ALIGNMENT",
      "factorName": "Headline Role Match",
      "direction": "POSITIVE",
      "numericalContribution": 0.10,
      "configuredWeight": "+0.10",
      "description": "Candidate headline matches query terms",
      "evidenceText": "Headline \"Senior Backend Developer\" contains term \"Backend\""
    }
  ],
  "decisionTrace": [
    {
      "stepOrder": 1,
      "stepName": "Initial Candidate Retrieval",
      "explanation": "Candidate retrieved by search engine with baseline score 0.85",
      "scoreAfterStep": 0.85
    },
    {
      "stepOrder": 2,
      "stepName": "Headline Role Match Bonus",
      "explanation": "Added +0.10 for headline match to \"Backend Developer\"",
      "scoreAfterStep": 0.95
    }
  ],
  "calculatedAt": "2026-11-03T02:18:30.833Z"
}
```

---

### 2.2 Batch Explain Search Results
- **Endpoint**: `POST /api/v1/search/ranking-explanation/batch`
- **Request Body**:
```json
{
  "searchQuery": "Backend",
  "items": [
    {
      "entityId": "101",
      "entityType": "CANDIDATE",
      "rankingPosition": 1,
      "rawRelevanceScore": 0.95
    },
    {
      "entityId": "102",
      "entityType": "CANDIDATE",
      "rankingPosition": 2,
      "rawRelevanceScore": 0.85
    }
  ]
}
```
- **Response**:
```json
{
  "searchQuery": "Backend",
  "totalExplained": 2,
  "scoringModelVersion": "v1.0.0",
  "explanations": [ ... ]
}
```

---

### 2.3 Get Explainability System Configuration
- **Endpoint**: `GET /api/v1/search/ranking-explanation/config`
- **Response**:
```json
{
  "scoringModelVersion": "v1.0.0",
  "baselineRetrievalScore": 0.85,
  "nameMatchWeight": 0.14,
  "roleMatchWeight": 0.10,
  "skillMatchWeight": 0.05,
  "maxPersonalizationBoost": 20.0,
  "recruitmentWeights": {
    "REQUIRED_SKILLS": 0.35,
    "PREFERRED_SKILLS": 0.15,
    "EXPERIENCE": 0.25,
    "EDUCATION": 0.15,
    "CERTIFICATIONS": 0.10
  },
  "supportedCategories": [
    "QUERY_RELEVANCE",
    "SKILL_MATCH",
    "ROLE_ALIGNMENT",
    "EXPERIENCE",
    "PERSONALIZATION",
    "RECRUITER_ACTION",
    "TIE_BREAKER",
    "UNKNOWN"
  ]
}
```

