# HUSP Module 67 — REST API Specification

## 1. Base URL & Security Headers

* **Base URL**: `/api/v1/search/eligibility`
* **Protocol**: HTTPS / JSON
* **Authentication**: Bearer JWT / SecurityContextToken
* **Required Headers**:
  - `Authorization`: `Bearer <jwt_token>`
  - `Content-Type`: `application/json`
  - `X-Tenant-Id`: (Optional explicit tenant override; defaults to principal tenant)

---

## 2. Endpoints

### 2.1 Evaluate Single Candidate Eligibility
* **Path**: `POST /api/v1/search/eligibility/evaluate`
* **Description**: Evaluates a single candidate profile against a job requisition. Accepts either candidate/job projection IDs (which load persisted data with tenant isolation) or inline candidate and requirement payloads for what-if scenarios.
* **Roles Allowed**: `RECRUITER`, `TALENT_ACQUISITION`, `HIRING_MANAGER`, `SEARCH_ADMIN`, `SYSTEM_ADMIN`

#### Request Payload (`CandidateEligibilityRequest`):
```json
{
  "jobId": "job-101",
  "candidateId": "cand-202",
  "inlineRequirements": {
    "minExperienceMonths": 36,
    "maxExperienceMonths": 84,
    "minRelevantExperienceMonths": 24,
    "relevantKeywords": ["Java", "Spring Boot", "Microservices"],
    "minimumQualification": "BACHELORS",
    "qualificationRequired": true,
    "requiredDegrees": ["B.Tech", "Bachelor of Engineering", "BS Computer Science"],
    "acceptedFieldsOfStudy": ["Computer Science", "Information Technology", "Software Engineering"],
    "certifications": [
      {
        "certificationName": "AWS Solutions Architect Associate",
        "aliases": ["AWS SAA", "AWS-SAA-C03"],
        "type": "REQUIRED",
        "requiresActive": true
      }
    ],
    "acceptedEmploymentTypes": ["FULL_TIME"],
    "acceptedWorkModes": ["REMOTE", "HYBRID"]
  },
  "inlineEmploymentHistory": [
    {
      "title": "Senior Software Engineer",
      "company": "Acme Corp",
      "startDate": "2021-01-01",
      "endDate": null,
      "current": true,
      "description": "Led backend microservices development using Java, Spring Boot, and Kubernetes.",
      "skillsUsed": ["Java", "Spring Boot", "Docker", "PostgreSQL"]
    },
    {
      "title": "Software Engineer",
      "company": "Startup Hub",
      "startDate": "2019-01-01",
      "endDate": "2020-12-31",
      "current": false,
      "description": "Full-stack development with Java and React.",
      "skillsUsed": ["Java", "React", "MySQL"]
    }
  ],
  "inlineEducationHistory": [
    {
      "institution": "National Institute of Technology",
      "degree": "B.Tech in Computer Science",
      "fieldOfStudy": "Computer Science",
      "startYear": 2014,
      "endYear": 2018,
      "verified": true
    }
  ],
  "inlineCertifications": [
    {
      "name": "AWS Certified Solutions Architect - Associate",
      "issuingOrganization": "Amazon Web Services",
      "issueDate": "2022-03-15",
      "expirationDate": "2027-03-15",
      "credentialId": "AWS-123456",
      "verified": true
    }
  ],
  "employmentType": "FULL_TIME",
  "workMode": "HYBRID",
  "evaluationDate": "2026-11-02"
}
```

#### Response (`CandidateEligibilityResponseDto`):
```json
{
  "candidateId": "cand-202",
  "jobId": "job-101",
  "status": "ELIGIBLE",
  "evaluationDate": "2026-11-02",
  "experience": {
    "totalMonths": 94,
    "totalYears": 7.8,
    "relevantMonths": 94,
    "relevantYears": 7.8,
    "requiredMinMonths": 36,
    "requiredMaxMonths": 84,
    "requiredRelevantMonths": 24,
    "status": "MET",
    "relevantStatus": "MET",
    "hasOverlappingPeriods": false,
    "hasGapsExceedingThreshold": false,
    "gapMonths": 0,
    "experienceSufficient": true,
    "explanation": "Total experience: 94 months (7.8 yrs). Relevant experience: 94 months (7.8 yrs) meets required 24 months."
  },
  "education": {
    "candidateHighestLevel": "BACHELORS",
    "requiredLevel": "BACHELORS",
    "levelMet": true,
    "levelExceeds": false,
    "degreeFieldMatch": true,
    "isEquivalencyApplied": false,
    "status": "QUALIFICATION_MET",
    "degreeName": "B.Tech in Computer Science",
    "fieldOfStudy": "Computer Science",
    "institutionName": "National Institute of Technology",
    "verified": true,
    "explanation": "Highest education BACHELORS meets requirement BACHELORS. Field Computer Science matches accepted fields."
  },
  "certification": {
    "totalRequired": 1,
    "totalPreferred": 0,
    "requiredMet": 1,
    "preferredMet": 0,
    "expiredCount": 0,
    "allRequiredSatisfied": true,
    "evidence": [
      {
        "certificationName": "AWS Solutions Architect Associate",
        "type": "REQUIRED",
        "status": "VERIFIED_MATCH",
        "matchedCandidateCertName": "AWS Certified Solutions Architect - Associate",
        "expirationDate": "2027-03-15",
        "verified": true,
        "explanation": "Active verified certification matches required AWS Solutions Architect Associate."
      }
    ],
    "explanation": "1 of 1 required certifications satisfied. 0 preferred certifications matched."
  },
  "employmentTypeMatch": true,
  "workModeLocationMatch": true,
  "summaryExplanation": "Candidate meets all mandatory eligibility requirements (Experience: MET, Education: QUALIFICATION_MET, Certifications: 1/1).",
  "unmetMandatoryCriteria": [],
  "unmetPreferredCriteria": [],
  "missingInformationReasons": [],
  "evidenceTrail": [
    {
      "dimension": "TOTAL_EXPERIENCE",
      "criterion": "Minimum Experience: 36 months",
      "satisfied": true,
      "mandatory": true,
      "candidateValue": "94 months",
      "requiredValue": ">= 36 months",
      "message": "Candidate has 94 months of validated non-overlapping experience."
    },
    {
      "dimension": "RELEVANT_EXPERIENCE",
      "criterion": "Minimum Relevant Experience: 24 months",
      "satisfied": true,
      "mandatory": true,
      "candidateValue": "94 months",
      "requiredValue": ">= 24 months",
      "message": "Candidate has 94 months of relevant experience matching domain keywords: Java, Spring Boot, Microservices."
    },
    {
      "dimension": "EDUCATION",
      "criterion": "Minimum Qualification: BACHELORS",
      "satisfied": true,
      "mandatory": true,
      "candidateValue": "BACHELORS (B.Tech in Computer Science)",
      "requiredValue": "BACHELORS",
      "message": "Academic level BACHELORS satisfies requirement. Field of study Computer Science is directly accepted."
    },
    {
      "dimension": "CERTIFICATION",
      "criterion": "Active AWS Solutions Architect Associate",
      "satisfied": true,
      "mandatory": true,
      "candidateValue": "AWS Certified Solutions Architect - Associate (Expires 2027-03-15)",
      "requiredValue": "AWS Solutions Architect Associate",
      "message": "Active verified certification held by candidate."
    }
  ]
}
```

---

### 2.2 Batch Evaluate Candidates
* **Path**: `POST /api/v1/search/eligibility/batch`
* **Description**: Evaluates up to 100 candidates against a single job requisition and returns sorted results with summary statistics.
* **Request Payload (`BatchCandidateEligibilityRequest`)**:
```json
{
  "jobId": "job-101",
  "candidateIds": ["cand-201", "cand-202", "cand-203"],
  "evaluationDate": "2026-11-02",
  "excludeIneligible": false
}
```

* **Response Payload (`BatchCandidateEligibilityResponseDto`)**:
```json
{
  "jobId": "job-101",
  "totalEvaluated": 3,
  "eligibleCount": 2,
  "potentiallyEligibleCount": 0,
  "ineligibleCount": 1,
  "insufficientInformationCount": 0,
  "evaluations": [
    {
      "candidateId": "cand-202",
      "status": "ELIGIBLE",
      "..."
    },
    {
      "candidateId": "cand-201",
      "status": "ELIGIBLE",
      "..."
    },
    {
      "candidateId": "cand-203",
      "status": "INELIGIBLE",
      "..."
    }
  ]
}
```

---

### 2.3 Combined Evaluation (Skill + Eligibility)
* **Path**: `POST /api/v1/search/eligibility/combined`
* **Description**: Evaluates both Module 66 Recruitment Skill Match and Module 67 Eligibility in a single call.
* **Request Payload (`CandidateEligibilityRequest`)**: Same as `/evaluate`.
* **Response Payload (`CombinedCandidateEvaluationResponseDto`)**:
```json
{
  "jobId": "job-101",
  "candidateId": "cand-202",
  "skillScore": 92.5,
  "skillMatchLevel": "STRONG_MATCH",
  "eligibilityStatus": "ELIGIBLE",
  "isEligible": true,
  "skillMatchDetails": { ... },
  "eligibilityDetails": { ... },
  "combinedSummary": "Skill score 92.5 (STRONG_MATCH). Candidate is ELIGIBLE based on 4 verified criteria."
}
```

---

### 2.4 Get Qualification Levels
* **Path**: `GET /api/v1/search/eligibility/levels`
* **Description**: Returns all recognized standard academic qualification tiers.
* **Response**:
```json
[
  "DOCTORATE",
  "MASTERS",
  "BACHELORS",
  "ASSOCIATES",
  "DIPLOMA",
  "HIGH_SCHOOL",
  "NONE",
  "OTHER"
]
```

