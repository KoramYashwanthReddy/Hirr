# HIRRAPP — RECOMMENDATION ENGINE
## MODULE 02: RECOMMENDATION DOMAIN MODELS, DTOs & SHARED CONTRACTS
### DOCUMENT 01: DOMAIN CONTRACTS SPECIFICATION

---

## 1. Executive Summary

Module 02 establishes the strongly typed contract layer for the HirrApp Recommendation Engine, supporting the entire 40-module recommendation lifecycle across 8 roadmap phases. It decouples the recommendation domain from direct database access and JPA entity exposure, preventing lazy-initialization exceptions and sensitive credential leakage while ensuring strict architectural alignment with the modular monolith design.

All contracts are housed under package:
```
com.hyrrapp.modules.recommendation
├── enums
├── model
├── dto
│   └── request
├── criteria
└── mapper
```

---

## 2. Architecture & Design Principles

1. **JPA Entity Decoupling:** API contracts never directly serialize or expose JPA entities (`JobPosting`, `User`, `UserProfile`, `Company`). Mapping is strictly delegated to the isolated stateless component `RecommendationMapper`.
2. **Score Normalization & Clamping:** All match and relevance scores are normalized and guaranteed bounded between `0` and `100`.
3. **No Redundant Global Envelopes:** HirrApp's existing `ApiResponse<T>` envelope and `PageResponse<T>` pagination conventions are preserved and reused rather than introducing duplicate wrappers.
4. **Administrative Exclusion Principle:** Administrative roles (`ADMIN`, `SUPER_ADMIN`) are strictly prohibited from recommendation feeds and personalization contracts.
5. **Privacy by Design:** Candidate and user recommendation contracts exclude passwords, auth tokens, internal flags, email addresses, and unverified private contact details unless explicitly authorized within recruiter workflows.

---

## 3. Core Contract Inventory

### A. Base Recommendation Contract: `BaseRecommendationDto`

All recommendation entities extend this shared polymorphic base:

```java
public abstract class BaseRecommendationDto {
    private String id;                           // Stable UUID tracking instance
    private RecommendationCategory category;     // Categorical enum (JOBS, PEOPLE, etc.)
    private Long targetId;                       // Target entity primary key
    private Integer matchScore;                  // Normalized match score (0-100)
    private String explanation;                  // Primary natural-language rationale
    private List<String> matchHighlights;        // Key highlights backing recommendation
    private LocalDateTime recommendedAt;         // Generation timestamp (UTC)
    private String trackingId;                   // Telemetry correlation identifier
}
```

### B. Specialized Recommendation DTOs

| DTO Name | Category | Primary Target | Key Payload Fields |
| :--- | :--- | :--- | :--- |
| `JobRecommendationDto` | `JOBS` | `JobPosting` (`id`) | `jobId`, `title`, `companyId`, `companyName`, `location`, `workMode`, `employmentType`, `department`, `experienceLevel`, `salaryRange`, `requiredSkills`, `matchedSkills`, `isSaved`, `hasApplied`, `openingsCount`, `applicationDeadline` |
| `SimilarJobDto` | `SIMILAR_JOBS` | `JobPosting` (`id`) | `jobId`, `title`, `companyName`, `location`, `employmentType`, `matchScore`, `similarityReason` |
| `CandidateRecommendationDto` | `CANDIDATES` | `User` / `UserProfile` | `candidateId`, `fullName`, `headline`, `location`, `avatarUrl`, `yearsOfExperience`, `experienceSummary`, `verifiedSkills`, `matchedSkills`, `skillMatchScore`, `availabilityStatus`, `targetRequisitionId`, `targetRequisitionTitle` |
| `CompanyRecommendationDto` | `COMPANIES` | `Company` (`id`) | `companyId`, `name`, `logoUrl`, `industry`, `location`, `description`, `openRolesCount`, `isFollowing`, `followerCount` |
| `PeopleRecommendationDto` | `PEOPLE` | `User` / `UserProfile` | `userId`, `name`, `headline`, `avatarUrl`, `location`, `industry`, `sharedSkills`, `isFollowing`, `followerCount` |
| `SkillGapRecommendationDto` | `SKILLS` | `Skill` | `skillId`, `skillName`, `skillCategory`, `marketDemandScore`, `targetJobCount`, `recommendedAction`, `learningResourceUrl` |
| `CareerGrowthRecommendationDto` | `CAREER_GROWTH` | Career Pathway | `targetRoleTitle`, `readinessScore`, `estimatedTimeToReadiness`, `missingCriticalSkills`, `recommendedMilestones` |
| `HiringActionRecommendationDto` | `HIRING_ACTIONS` | Hiring Workflow | `actionType`, `targetEntityId`, `urgencyLevel`, `suggestedAction` |
| `InterviewPrepRecommendationDto` | `INTERVIEW_PREPARATION` | Interview / Application | `interviewId`, `jobTitle`, `companyName`, `focusTopic`, `preparationTips`, `suggestedQuestions` |

---

## 4. Query Criteria & Request Contracts

### A. Universal Criteria: `RecommendationQueryCriteria`

Encapsulates pagination bounds, score filtering, and whitelisted sorting:
- **`page`**: 0-indexed page number (`@Min(0)`).
- **`size`**: Page size (`@Min(1)`, `@Max(50)`). Default: `20`.
- **`minMatchScore`**: Clamped threshold (`@Min(0)`, `@Max(100)`).
- **`sortField`**: Whitelisted sort strategy (`RELEVANCE`, `MATCH_SCORE`, `RECENT`). Default: `RELEVANCE`.
- **`sortDirection`**: `ASC` or `DESC`. Default: `DESC`.
- **`toPageable()`**: Safely translates criteria into Spring Data `Pageable` without exposing arbitrary SQL column injections.

### B. Category-Specific Requests
- **`JobRecommendationRequest`**: Adds `location`, `workMode`, `employmentType`, `skills`, `excludeSaved`, `excludeApplied`.
- **`CandidateRecommendationRequest`**: Adds `requisitionId`, `requiredSkills`, `minExperienceYears`, `location`, `availabilityOnly`.
- **`RecommendationPreferencesDto`**: Captures user career interests, targeted industries, locations, preferred work modes, and minimum compensation targets.

---

## 5. DTO Mapping Strategy (`RecommendationMapper`)

The `RecommendationMapper` is a Spring-managed, pure stateless service (`@Component`):
1. **Entity Encapsulation:** Maps entity fields into clean DTO structures without triggering lazy queries or exposing internal columns.
2. **Boundary Safeguards:** Clamps any incoming algorithm match score into `[0, 100]`.
3. **Null-Safety:** Returns `null` if the root entity is absent; handles missing strings, sub-lists, and nested entities gracefully.
4. **Location Synthesis:** Assembles localized strings (`City, State, Country`) for profiles and companies reliably.
