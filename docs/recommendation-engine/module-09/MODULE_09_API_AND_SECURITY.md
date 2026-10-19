# Module 09: Career Intelligence REST APIs & Security Architecture

## 1. API Endpoints Specification

Base Path: `/api/v1/recommendations/career-intelligence`

| Method | Endpoint | Description | Auth / Security | Request Body | Response Body |
|---|---|---|---|---|---|
| `GET` | `/me` | Fetch authenticated user's structured career intelligence summary | `isAuthenticated()`, Non-Admin | None | `ApiResponse<CareerIntelligenceSummaryDto>` |
| `GET` | `/skills` | Fetch authenticated user's skills with proficiency & verification | `isAuthenticated()`, Non-Admin | None | `ApiResponse<List<UserSkillDto>>` |
| `POST` | `/skills` | Associate canonical skill with profile | `isAuthenticated()`, Non-Admin | `UserSkillCreateRequest` | `ApiResponse<UserSkillDto>` (201 Created) |
| `PUT` | `/skills/{id}` | Update skill proficiency or experience | `isAuthenticated()`, Non-Admin | `UserSkillUpdateRequest` | `ApiResponse<UserSkillDto>` |
| `DELETE` | `/skills/{id}` | Remove skill from profile | `isAuthenticated()`, Non-Admin | None | `ApiResponse<Void>` |
| `GET` | `/jobs/{jobId}/match` | Deterministic skill-to-job match analysis | `isAuthenticated()`, Non-Admin | None | `ApiResponse<SkillMatchResultDto>` |

---

## 2. Request / Response Contracts

### 2.1 `UserSkillCreateRequest`
```json
{
  "skillName": "PostgreSQL",
  "proficiencyLevel": "ADVANCED",
  "yearsOfExperience": 4.0,
  "isPrimary": true
}
```

### 2.2 `CareerIntelligenceSummaryDto`
```json
{
  "userId": 100,
  "headline": "Lead Backend Architect",
  "currentPosition": "Staff Engineer",
  "industry": "Information Technology",
  "totalExperienceYears": 8.5,
  "careerLevel": "SENIOR",
  "skillsCount": 12,
  "primarySkills": [ ... ],
  "allSkills": [ ... ],
  "highestEducation": "Master of Science in Computer Science",
  "certificationsCount": 3,
  "activeGoals": [ "Engineering Leadership" ],
  "preferredLocations": [ "San Francisco, CA", "Remote" ],
  "preferredWorkModes": [ "REMOTE", "HYBRID" ],
  "desiredJobTitles": [ "Principal Architect", "Staff Engineer" ],
  "primaryBehavioralIntent": "ACTIVELY_JOB_SEEKING",
  "calculatedAt": "2026-10-17T03:00:00"
}
```

### 2.3 `SkillMatchResultDto`
```json
{
  "jobId": 42,
  "jobTitle": "Principal Backend Architect",
  "companyName": "Tech Enterprise",
  "totalJobSkills": 5,
  "matchedSkillsCount": 4,
  "missingSkillsCount": 1,
  "skillCoveragePercentage": 80.0,
  "matchStatus": "HIGH_MATCH",
  "matchedSkills": [ ... ],
  "missingSkills": [ "Kafka" ],
  "additionalUserSkills": [ "Redis", "Docker" ],
  "experienceAlignment": "Candidate has 8.5 years of experience (SENIOR), evaluated against job level: Lead / Principal",
  "explanation": "Matched 4 of 5 required skills (80.0% coverage). Missing: Kafka. 2 additional skills possessed."
}
```

---

## 3. Security, Privacy & Boundary Protection

1. **Administrative Feed Exclusion**:
   - `RecommendationSecurityValidator.assertUserNotAdmin(principal)` strictly rejects `Role.ADMIN` and `Role.SUPER_ADMIN` with `AccessDeniedException` (HTTP 403 Forbidden).
   - Prevents platform administrators from polluting candidate matching indices.
2. **User Isolation & Ownership**:
   - Every skill query, update, and removal is scoped strictly to `principal.getId()` via `findByIdAndUserId(userSkillId, userId)` to prevent cross-user profile tampering.
3. **Sensitive Attribute Protection**:
   - Hidden profile fields, private contact info, demographic information, and encrypted tokens are never serialized into recommendation DTOs.
4. **Non-Discriminatory Design**:
   - Matching calculations are strictly based on validated skills and professional experience years; protected attributes are never utilized for filtering or scoring.
