# Module 66: Search API Integration and REST Endpoints

## 1. Controller Mapping

- **Base URI**: `/api/v1/search/skill-matching`
- **Controller Class**: `com.hyrrapp.search.controller.SkillMatchingController`
- **Security**: Requires active authenticated session. Role-based restrictions enforced (`RECRUITER`, `HIRING_MANAGER`, `ADMIN`, `SUPER_ADMIN`).

---

## 2. Endpoint Specifications

### 2.1. Single Candidate Evaluation
- **Method**: `POST`
- **Path**: `/api/v1/search/skill-matching/evaluate`
- **Request Body**:
```json
{
  "candidateId": 101,
  "jobId": 501,
  "targetDomain": "JOB"
}
```
*Alternatively, inline candidate skills and job requirements can be provided directly for on-the-fly evaluation.*

- **Response Status**: `200 OK`
- **Response Structure**:
```json
{
  "success": true,
  "candidateId": 101,
  "jobId": 501,
  "compositeScore": 85.0,
  "coverage": {
    "totalRequiredSkills": 4,
    "matchedRequiredSkills": 4,
    "requiredSkillCoveragePercentage": 100.0,
    "totalPreferredSkills": 2,
    "matchedPreferredSkills": 1,
    "preferredSkillCoveragePercentage": 50.0,
    "proficiencyComparison": "MEETS_REQUIREMENT",
    "experienceComparison": "EXCEEDS_REQUIREMENT"
  },
  "matchedRequiredSkills": ["Java", "Spring Boot", "PostgreSQL", "Docker"],
  "missingRequiredSkills": [],
  "matchedPreferredSkills": ["Kubernetes"],
  "missingPreferredSkills": ["Kafka"],
  "evaluationItems": [
    {
      "jobSkillName": "Java",
      "candidateSkillName": "Java 21",
      "canonicalSkillName": "Java",
      "requirementType": "REQUIRED",
      "matchStatus": "MATCHED",
      "matchingMethod": "CONFIGURED_SYNONYM",
      "confidenceScore": 0.95,
      "explanation": "Matched requirement 'Java' via configured synonym alias 'Java 21' with status MATCHED."
    }
  ]
}
```

---

### 2.2. Batch Candidate Evaluation
- **Method**: `POST`
- **Path**: `/api/v1/search/skill-matching/batch`
- **Request Body**:
```json
{
  "jobId": 501,
  "candidateIds": [101, 102, 103, 104]
}
```
- **Response**: List of candidate evaluations ordered descending by `compositeScore`.

---

### 2.3. Synonym Taxonomy Inspection
- **Method**: `GET`
- **Path**: `/api/v1/search/skill-matching/synonyms`
- **Response**: Array of canonical skill entries with their categories and synonym aliases.
