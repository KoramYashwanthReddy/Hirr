# MODULE 38 — CAREER INTELLIGENCE & RECOMMENDATION ANALYTICS API SPECIFICATION

**Service:** `services/hyrrapp-recommendation-service` (Port 8087)  
**Gateway Base URL:** `http://localhost:8080`  
**Authentication:** Bearer JWT / Forwarded Gateway Identity Headers  

---

## 1. Candidate Skill Inventory Endpoints

### 1.1 List Candidate Skills
* **Endpoint:** `GET /api/v1/career-intelligence/skills` (or `/api/v1/recommendations/career-intelligence/skills`)
* **Headers:** `Authorization: Bearer <jwt>`
* **Response (200 OK):**
```json
{
  "success": true,
  "message": "Candidate skill inventory retrieved successfully",
  "data": [
    {
      "id": 1,
      "candidateId": 1001,
      "skillName": "Kubernetes",
      "normalizedName": "kubernetes",
      "category": "CLOUD_DEVOPS",
      "proficiencyLevel": "ADVANCED",
      "yearsOfExperience": 3.5,
      "primary": true,
      "verificationStatus": "EVIDENCE_SUPPORTED",
      "evidenceSource": "Senior SRE at FinCorp",
      "lastUsedYear": 2026,
      "createdAt": "2026-10-25T04:00:00",
      "updatedAt": "2026-10-25T04:00:00"
    }
  ]
}
```

### 1.2 Add Skill to Inventory
* **Endpoint:** `POST /api/v1/career-intelligence/skills`
* **Request Body:**
```json
{
  "skillName": "Apache Kafka",
  "category": "ARCHITECTURE",
  "proficiencyLevel": "INTERMEDIATE",
  "yearsOfExperience": 2.0,
  "primary": false,
  "evidenceSource": "Event-driven microservice project"
}
```
* **Response (201 Created):** Created `CandidateSkillDto`.

### 1.3 Update Skill
* **Endpoint:** `PUT /api/v1/career-intelligence/skills/{id}`
* **Request Body:**
```json
{
  "proficiencyLevel": "EXPERT",
  "yearsOfExperience": 4.0,
  "primary": true
}
```
* **Response (200 OK):** Updated `CandidateSkillDto`.

### 1.4 Delete Skill
* **Endpoint:** `DELETE /api/v1/career-intelligence/skills/{id}`
* **Response (200 OK):** `{ "success": true, "message": "Skill removed successfully" }`.

---

## 2. Job-Specific Skill-Gap Analysis

### 2.1 Analyze Skill-Gap for Job Posting
* **Endpoint:** `GET /api/v1/career-intelligence/jobs/{jobId}/skill-gap` (or `/jobs/{jobId}/match`)
* **Headers:** `Authorization: Bearer <jwt>`
* **Response (200 OK):**
```json
{
  "success": true,
  "message": "Job-specific skill-gap analysis calculated successfully",
  "data": {
    "jobId": 501,
    "jobTitle": "Principal Cloud Architect",
    "companyName": "Acme Enterprise Systems",
    "candidateId": 1001,
    "readinessScore": 82.5,
    "readinessLevel": "STRONG",
    "requiredSkillsCoverage": 50.0,
    "preferredSkillsCoverage": 0.0,
    "matchedRequiredSkills": [
      { "id": 1, "skillName": "Kubernetes", "proficiencyLevel": "ADVANCED" }
    ],
    "matchedPreferredSkills": [],
    "missingRequiredSkills": ["Apache Kafka"],
    "missingPreferredSkills": ["AWS", "Terraform"],
    "partiallySupportedSkills": [],
    "additionalCandidateSkills": ["PostgreSQL"],
    "experienceAlignment": "Candidate experience matches role requirements for Principal Cloud Architect",
    "explanation": "Candidate matches 1 of 2 required skills (50.0%) and 0 of 2 preferred skills (0.0%).",
    "algorithmVersion": "v2.1-deterministic",
    "analyzedAt": "2026-10-25T04:08:00"
  }
}
```

---

## 3. Career Readiness Indicators

### 3.1 Get Career Readiness Breakdown
* **Endpoint:** `GET /api/v1/career-intelligence/readiness?jobId=501`
* **Response (200 OK):**
```json
{
  "success": true,
  "message": "Career readiness evaluation computed successfully",
  "data": {
    "candidateId": 1001,
    "jobId": 501,
    "targetRole": "Principal Cloud Architect",
    "overallReadinessScore": 82.5,
    "readinessLevel": "STRONG",
    "requiredSkillCoverage": 50.0,
    "preferredSkillCoverage": 0.0,
    "proficiencyAlignment": 75.0,
    "experienceAlignment": 80.0,
    "totalSkillsEvaluated": 4,
    "matchedSkillsCount": 1,
    "missingSkillsCount": 3,
    "topStrengths": ["Kubernetes"],
    "highPriorityGaps": ["Apache Kafka"],
    "transparentFormula": "Readiness = (RequiredSkills * 0.45) + (PreferredSkills * 0.20) + (ProficiencyAlignment * 0.20) + (ExperienceAlignment * 0.15)",
    "actionableAdvice": "Prioritize acquiring Apache Kafka to boost readiness.",
    "algorithmVersion": "v2.1-deterministic",
    "evaluatedAt": "2026-10-25T04:08:00"
  }
}
```

### 3.2 Get Latest Profile Readiness Summary
* **Endpoint:** `GET /api/v1/career-intelligence/me`
* **Response (200 OK):** Latest readiness snapshot or default role baseline.

---

## 4. Personalized Career Development Recommendations

### 4.1 Get Prioritized Learning Recommendations
* **Endpoint:** `GET /api/v1/career-intelligence/recommendations/learning?targetRole=Senior+Platform+Engineer&limit=5`
* **Response (200 OK):**
```json
{
  "success": true,
  "message": "Personalized learning recommendations retrieved successfully",
  "data": [
    {
      "skillName": "Apache Kafka",
      "category": "ARCHITECTURE",
      "priority": "HIGH",
      "marketDemandScore": 91,
      "relevanceRank": 2,
      "rationale": "Critical event backbone for distributed real-time data streaming architectures.",
      "prerequisites": ["Java", "Distributed Systems Concepts"],
      "practicalProjectIdeas": ["Implement transactional outbox/inbox messaging with idempotent consumers."]
    }
  ]
}
```

### 4.2 Learning Objectives Progress Summary (Frontend Contract)
* **Endpoint:** `GET /api/v1/recommendations/skills/progress`
* **Response (200 OK):**
```json
{
  "success": true,
  "message": "Learning progress summary retrieved successfully",
  "data": {
    "totalObjectives": 4,
    "plannedCount": 2,
    "inProgressCount": 1,
    "completedCount": 1,
    "dismissedCount": 0,
    "completionRate": 25.0
  }
}
```

---

## 5. Market Skill Demand & Trend Analytics

### 5.1 Public Market Skill Demand Trends
* **Endpoint:** `GET /api/v1/career-intelligence/trends/skills?limit=15`
* **Security:** Public (`permitAll`)
* **Response (200 OK):**
```json
{
  "success": true,
  "message": "Market skill demand trends retrieved successfully",
  "data": [
    {
      "skillName": "Java",
      "normalizedName": "java",
      "category": "TECHNICAL",
      "demandScore": 96,
      "jobPostingsCount": 450,
      "growthRatePercentage": 12.5,
      "demandLevel": "HIGH",
      "coOccurringSkills": ["Spring Boot", "SQL", "Docker"]
    }
  ]
}
```

### 5.2 Emerging Skill Trends
* **Endpoint:** `GET /api/v1/career-intelligence/trends/skills/emerging?limit=10`
* **Security:** Public (`permitAll`)
* **Response (200 OK):** List of high-growth skills (`growthRatePercentage > 25.0%`).

---

## 6. Recommendation Effectiveness & Analytics

### 6.1 Recommendation Funnel & Conversion Metrics
* **Endpoint:** `GET /api/v1/career-intelligence/analytics/recommendations/performance`
* **Headers:** `Authorization: Bearer <jwt>`
* **Response (200 OK):**
```json
{
  "success": true,
  "message": "Recommendation effectiveness analytics computed successfully",
  "data": {
    "primaryAlgorithmVersion": "v2.0-engine-7dim",
    "generatedAt": "2026-10-25T04:09:00",
    "last7Days": {
      "reportingWindow": "7d",
      "totalGenerated": 1200,
      "totalDelivered": 1150,
      "uniqueViewed": 890,
      "savedCount": 140,
      "applyStarts": 95,
      "applicationsSubmitted": 52,
      "deliveryRate": 95.8,
      "viewRate": 77.4,
      "saveRate": 15.7,
      "applicationConversionRate": 5.8
    },
    "last30Days": {
      "reportingWindow": "30d",
      "deliveryRate": 95.8,
      "viewRate": 76.1,
      "saveRate": 16.0,
      "applicationConversionRate": 6.0
    },
    "conversionByAlgorithmVersion": {
      "v1.0-baseline": 3.2,
      "v2.0-engine-7dim": 6.17
    },
    "operationalInsights": [
      "7-Dimension matching algorithm (v2.0) demonstrates a +92.8% increase in application conversion rate over v1.0 baseline.",
      "Impression-to-view rate holds steady at ~75.4%, indicating high feed relevance."
    ]
  }
}
```

---

## 7. Recruiter & Company Analytics

### 7.1 Company-Scoped Skill Demand & Applicant Gaps
* **Endpoint:** `GET /api/v1/career-intelligence/company/{companyId}/analytics`
* **Security:** `ROLE_RECRUITER`, `ROLE_COMPANY_OWNER`, `ROLE_ADMIN` matching target `companyId`.
* **Access Control:** Returns `403 Forbidden` if caller attempts cross-company inspection.
* **Response (200 OK):**
```json
{
  "success": true,
  "message": "Company skill demand analytics retrieved successfully",
  "data": {
    "companyId": 99,
    "activeJobCount": 6,
    "topCompanyRequiredSkills": ["Kubernetes", "Apache Kafka", "Java"],
    "topCompanyPreferredSkills": ["AWS", "Terraform"],
    "commonApplicantSkillGaps": {
      "Kubernetes": 14,
      "Apache Kafka": 11,
      "Docker": 8
    },
    "averageCandidateMatchScore": 76.4,
    "companyRecommendationConversionRate": 18.2,
    "generatedAt": "2026-10-25T04:09:00"
  }
}
```
