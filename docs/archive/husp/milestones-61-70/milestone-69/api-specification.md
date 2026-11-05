# Module 69: Cross-Profile Matching — API Specification

## 1. Overview & Base Path

All Cross-Profile Skill and Competency Matching endpoints are exposed under `/api/v1/search/cross-profile` on the Search Service.

| Method | Endpoint | Description | Permitted Roles |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/search/cross-profile/compare-profiles` | Compares 2 to 10 candidates to identify shared, unique, and complementary skills. | `RECRUITER`, `HIRING_MANAGER`, `ADMIN` |
| `POST` | `/api/v1/search/cross-profile/compare-against-job` | Compares candidate cohort against a specific job requisition's requirements. | `RECRUITER`, `HIRING_MANAGER`, `ADMIN` |
| `GET` | `/api/v1/search/cross-profile/competency-framework` | Retrieves the server-governed canonical competency framework and mappings. | Authenticated Users |

---

## 2. API Contracts & Payloads

### 2.1 Profile Comparison (`POST /compare-profiles`)

#### Request
```json
{
  "candidateIds": [101, 102, 103],
  "targetJobId": null,
  "targetCompetencyIds": ["COMP_BACKEND_ENG", "COMP_DATA_ARCH", "COMP_FRONTEND_ENG"]
}
```

#### Response (`200 OK`)
```json
{
  "success": true,
  "message": "Cross-profile comparison evaluated successfully",
  "data": {
    "candidateCount": 3,
    "candidates": [
      {
        "candidateId": 101,
        "candidateName": "Alice Johnson",
        "headline": "Lead Java Developer",
        "experienceYears": 6.5,
        "rawSkills": ["Java", "Spring Boot", "PostgreSQL", "Docker"],
        "canonicalSkills": ["Java", "Spring Boot", "PostgreSQL", "Docker"],
        "uniqueSkills": ["Docker"],
        "satisfiedCompetencies": ["Core Software Programming", "Backend System Engineering", "Database & Data Architecture", "Cloud Platforms & DevOps"]
      }
    ],
    "sharedAllSkills": ["Java", "Spring Boot"],
    "sharedSubsetSkills": ["PostgreSQL"],
    "uniqueSkillsByCandidate": {
      "101": ["Docker"],
      "102": ["Redis", "Kubernetes"],
      "103": ["React"]
    },
    "complementarySkills": [
      {
        "canonicalSkillName": "React",
        "category": "Engineering Competency",
        "status": "COMPLEMENTARY",
        "matchType": "EXPLICIT_COMPETENCY_MAPPING",
        "candidatesPossessing": [103],
        "candidatesMissing": [101, 102],
        "mappedCompetencies": ["Frontend & User Interface Development"],
        "explanation": "Charlie provides complementary capability in Frontend & User Interface Development."
      }
    ],
    "competencyCoverage": [
      {
        "competencyId": "COMP_BACKEND_ENG",
        "competencyName": "Backend System Engineering",
        "category": "Engineering Competency",
        "satisfied": true,
        "candidatesCovering": [101, 102, 103],
        "contributingSkills": ["Spring Boot"],
        "missingSkills": ["Node.js", "Django", "FastAPI"]
      }
    ],
    "sharedSkillCoveragePercent": 50.0,
    "competencyCoveragePercent": 85.7,
    "comparisonSummary": "Evaluated 3 candidate profiles. Cohort shares 2 core skill(s) across all profiles (Java, Spring Boot), with 50.0% overall skill commonality. Identified 1 complementary competency capability(ies) across profiles. Cohort achieves 85.7% competency coverage across standard functional domains.",
    "disclaimer": "Cross-profile skill and competency comparison is calculated deterministically from recorded profile data. Similarity or complementary metrics do not constitute an automated hiring recommendation."
  }
}
```

---

### 2.2 Requisition Comparison (`POST /compare-against-job`)

#### Request
```json
{
  "jobId": 401,
  "candidateIds": [101, 102]
}
```

#### Response (`200 OK`)
```json
{
  "success": true,
  "message": "Job requirement comparison evaluated successfully",
  "data": {
    "jobId": 401,
    "jobTitle": "Senior Java Engineer",
    "companyName": "Acme Corp",
    "requiredSkills": ["Java", "Spring Boot", "PostgreSQL", "Kubernetes"],
    "preferredSkills": ["Docker", "AWS"],
    "sharedJobSkills": ["Java", "Spring Boot"],
    "candidateStrengths": {
      "101": ["PostgreSQL"]
    },
    "commonGaps": ["Kubernetes"],
    "comparisonSummary": "Comparison of 2 candidates against Senior Java Engineer (Acme Corp). 2 required skills shared by all candidates: Java, Spring Boot. Critical gaps missing across all profiles: Kubernetes."
  }
}
```

---

### 2.3 Competency Framework Retrieval (`GET /competency-framework`)

#### Response (`200 OK`)
```json
{
  "success": true,
  "message": "Competency framework retrieved successfully",
  "data": [
    {
      "competencyId": "COMP_PROG_LANG",
      "name": "Core Software Programming",
      "category": "Technical Competency",
      "description": "Proficiency in core algorithmic and modern programming languages.",
      "mappedCanonicalSkills": ["Java", "Python", "TypeScript", "JavaScript", "C++", "C#", "Go", "Kotlin"],
      "minimumSkillsRequired": 1
    }
  ]
}
```

