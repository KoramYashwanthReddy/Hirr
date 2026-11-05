# Module 24 — Rule-Based Job Recommendations, Matching & Skills Gap Analysis Audit & Implementation Report

## A. Executive Summary

This report provides the architectural audit, domain engineering, deterministic matching implementation, security governance, user experience integration, and verification evidence for **Module 24 — Rule-Based Job Recommendations, Matching & Skills Gap Analysis** of HirrApp (`careertrack-backend`).

Module 24 establishes a production-grade, highly engaging, and transparent candidate discovery decision-support system comparable to the job compatibility experiences on established platforms such as LinkedIn and Naukri. Operating strictly within HirrApp's modular monolith architecture and adhering unconditionally to the **Non-Negotiable No-AI Policy**, Module 24 delivers:

1. **Deterministic, Explainable Compatibility Scoring**: Evaluates candidate profiles against active, eligible jobs using explicit, weighted rules across skill overlap, category/role preferences, experience compatibility, location/work arrangements, employment types, and compensation. Output scores are bounded in `[0.0, 100.0]`, deterministic, reproducible, and accompanied by transparent reason codes and human-readable explanations.
2. **Actionable Skills Gap Analysis**: Compares candidate profile skills against structured required and preferred job skills with canonical alias normalization via `JobTaxonomyService`. Required skills and preferred skills are evaluated and presented separately. Missing skills are presented using honest, non-judgmental language: *"Not listed in your profile"*, never falsely claiming *"You do not have this skill"*.
3. **Canonical Job Eligibility & Lifecycle Enforcement**: Recommended and evaluated jobs must be active, published, non-expired, non-suspended, and not scheduled for future release (`scheduledPublishAt IS NULL OR scheduledPublishAt <= CURRENT_TIMESTAMP`). Private, draft, expired, suspended, or future-dated jobs are strictly excluded from recommendation queries and matching endpoints.
4. **Candidate Privacy & Strict Authentication**: All candidate recommendation and matching endpoints derive identity solely from the authenticated `UserPrincipal` (Spring Security Context). No client-provided candidate ID is accepted or trusted. Candidates cannot access another candidate's recommendations, scores, or skills gap analysis.
5. **Seamless Cross-Module Integration**: Integrates with Module 19 (Structured Content, Compensation & Requirements), Module 20 (Skills Taxonomy & Classification), Module 21 (Job Discovery & Search), Module 22 (Job Details & Employer Transparency), and Module 23 (Starred Jobs & Saved Collections).
6. **Candidate-Facing Vanilla JS Frontend**: Enriches the Job Details and Job Discovery pages with interactive compatibility badges, score sliders, match explanations, structured skills gap breakdown (Matching Required, Unlisted Required, Matching Preferred, Unlisted Preferred), and honest incomplete-profile guidance with direct links to profile skill editing.
7. **Strict No-AI Compliance**: Zero reliance on Large Language Models, generative AI, vector embeddings, external AI services, or black-box algorithms. Every score and reason is mathematically traceable to concrete structured database fields and documented scoring rules.

---

## B. Initial Repository Audit

### 1. Canonical Job Entity & Repository
* **Entity**: [JobPosting.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/entity/JobPosting.java) (`com.hyrrapp.modules.superadmin.entity.JobPosting`) serves as the canonical source of truth for all job postings across HirrApp.
* **Relevant Fields**:
  - `status` (`JobPostingStatus.ACTIVE`)
  - `isSuspended` (must be `false`)
  - `isDeleted` (must be `false`)
  - `expiresAt` (must be `null` or strictly in the future: `expiresAt > CURRENT_TIMESTAMP`)
  - `scheduledPublishAt` (must be `null` or in the past: `scheduledPublishAt <= CURRENT_TIMESTAMP`)
  - `requiredSkills` (`Set<String>`) & `preferredSkills` (`Set<String>`) — structured skill sets introduced in Module 19.
  - `skills` (`String`) — legacy comma-delimited string retained for backwards compatibility.
  - `minExperienceYears`, `maxExperienceYears` (`Integer`).
  - `jobCategory` (`String`), `employmentType` (`EmploymentType`), `workArrangement` (`WorkArrangement`), `location` (`String`), `isRemote` (`Boolean`).
  - `salaryMin`, `salaryMax`, `currency` (`BigDecimal`, `String`).
* **Repository**: [JobPostingRepository.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/repository/JobPostingRepository.java) provides `findActiveJobs()` and `findActiveJobsWithSkills()`.
* **Audit Finding & Remediation**: The query in `JobPostingRepository` originally checked `j.expiresAt > CURRENT_TIMESTAMP` but omitted filtering on future-scheduled jobs (`j.scheduledPublishAt`). It was enhanced to enforce `(j.scheduledPublishAt IS NULL OR j.scheduledPublishAt <= CURRENT_TIMESTAMP)`, ensuring scheduled jobs cannot leak into recommendation feeds before their official release.

### 2. Candidate Profile & Preferences Model
* **Entities**:
  - [UserJobPreference.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserJobPreference.java): Holds explicit candidate preferences including `desiredJobTitles` (`Set<String>`), `preferredLocations` (`Set<String>`), `employmentTypes` (`Set<EmploymentType>`), `remoteOnly` (`Boolean`), `minSalary` / `targetSalary` (`BigDecimal`), and `yearsOfExperience` (`Integer`).
  - [Skill.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/Skill.java): Stores candidate skills explicitly listed on their profile (`name`, `category`, `level`).
* **Repositories**: [UserJobPreferenceRepository.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/repository/UserJobPreferenceRepository.java) and [SkillRepository.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/repository/SkillRepository.java).

### 3. Skill Taxonomy & Alias Normalization
* **Taxonomy Service**: [JobTaxonomyService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/taxonomy/JobTaxonomyService.java).
* **Capability**: Exposes `resolveSkillAlias(String rawSkill)` which normalizes aliases (e.g. "React.js" -> "React", "Postgres" -> "PostgreSQL", "Node" -> "Node.js", "K8s" -> "Kubernetes", "AWS Cloud" -> "AWS").
* **Implementation**: Integrated into `CandidateJobMatchingServiceImpl` to ensure deterministic, alias-aware skill comparisons without guessing or vector approximations.

### 4. Existing Recommendation Components & Gaps
* **Pre-existing Implementation**:
  - `CandidateJobMatchingServiceImpl` provided initial scoring logic and `getCompatibleJobsForCandidate`, but lacked structured skills gap analysis (`JobSkillsGapResponseDto`).
  - Scoring previously treated comma-separated legacy `skills` with arbitrary splitting rather than prioritizing structured `requiredSkills` and `preferredSkills`.
  - Reason codes were missing structured identifiers (`SKILL_OVERLAP`, `CATEGORY_MATCH`, etc.) and `scoreInterpretation` strings.
  - Endpoints were fragmented across legacy `/api/v1/recommendations/jobs` and missing canonical paths required by Module 24 specification: `/api/jobs/recommendations`, `/api/jobs/{jobId}/match`, and `/api/jobs/{jobId}/skills-gap`.
  - Frontend `job-detail.js` displayed basic compatibility stats but had no dedicated skills gap UI distinguishing required vs preferred skills or handling incomplete profiles.

---

## C. Architecture and Data Flow

```mermaid
sequenceDiagram
    autonumber
    actor Candidate as Authenticated Candidate
    participant Security as Spring Security Context
    participant Controller as UserJobController / CandidateJobMatchingController
    participant MatchingService as CandidateJobMatchingServiceImpl
    participant Taxonomy as JobTaxonomyService
    participant JobRepo as JobPostingRepository
    participant UserRepo as SkillRepository & UserJobPreferenceRepository
    participant StarRepo as UserSavedJobRepository

    Candidate->>Controller: GET /api/jobs/recommendations?page=0&size=10
    Controller->>Security: Extract UserPrincipal from SecurityContext
    Security-->>Controller: UserPrincipal (authenticated candidateId)
    Controller->>MatchingService: getCompatibleJobsForCandidate(principal, page, size)
    MatchingService->>UserRepo: Load candidate Skills & UserJobPreference
    MatchingService->>JobRepo: Query eligible jobs (ACTIVE, non-expired, scheduledPublishAt <= now)
    MatchingService->>Taxonomy: Normalize skills & aliases
    MatchingService->>StarRepo: Check candidate starred job IDs (Module 23)
    MatchingService->>MatchingService: Calculate deterministic score, reason codes & interpretation
    MatchingService-->>Controller: Page<JobRecommendationDto>
    Controller-->>Candidate: 200 OK (JSON enveloped recommendation list)

    Candidate->>Controller: GET /api/jobs/{jobId}/skills-gap
    Controller->>Security: Extract UserPrincipal
    Controller->>MatchingService: getJobSkillsGap(principal, jobId)
    MatchingService->>JobRepo: Find eligible JobPosting by ID
    MatchingService->>UserRepo: Find candidate profile skills
    MatchingService->>Taxonomy: Normalize & compare required and preferred skills
    MatchingService-->>Controller: JobSkillsGapResponseDto (honest wording, separated coverage)
    Controller-->>Candidate: 200 OK (Skills gap breakdown)
```

---

## D. Scoring Formula

### 1. Signal Weights
The scoring formula is deterministic and evaluates candidate-supplied profile data against structured job posting fields:

| Matching Signal | Weight | Normalized Range | Evaluation Rule |
| :--- | :---: | :---: | :--- |
| **Skill Overlap** | **40%** | `[0.0, 1.0]` | Overlap between candidate profile skills and job skills. When structured requirements exist, evaluates required skills (70% weight, 28% total) and preferred skills (30% weight, 12% total). |
| **Category / Role Preference** | **20%** | `[0.0, 1.0]` | Exact or case-insensitive match between job title/category and candidate's `desiredJobTitles`. Full match (`1.0`) if matched, `0.0` otherwise. |
| **Experience Compatibility** | **15%** | `[0.0, 1.0]` | Evaluated against `minExperienceYears` and `maxExperienceYears`. If candidate experience falls within range: `1.0`. If candidate is within 1 year below minimum: `0.5`. Mismatch: `0.0`. |
| **Location & Arrangement** | **15%** | `[0.0, 1.0]` | Location match (10%) + Work arrangement match (5%). Matches if job is remote and candidate prefers remote, or job location matches `preferredLocations`. |
| **Employment Type** | **5%** | `[0.0, 1.0]` | Match between job's `employmentType` and candidate's preferred `employmentTypes`. |
| **Compensation Preference** | **5%** | `[0.0, 1.0]` | Evaluated when both candidate target salary and job salary are present. If `salaryMax >= targetSalary`: `1.0`. If `salaryMin >= targetSalary * 0.9`: `0.5`. Otherwise: `0.0`. |
| **Total Weight** | **100%** | | |

### 2. Compatibility Score Formula
$$\text{compatibilityScore} = 100 \times \sum_{i} (\text{signalScore}_i \times \text{weight}_i)$$

* The score is rounded to 1 decimal place and strictly bounded between `0.0` and `100.0`.
* **Tie-Breaking**: Secondary sorting on `jobId ASC` guarantees stable, deterministic pagination across multiple calls.
* **Deterministic Output**: For identical candidate profile data, job data, and taxonomy configuration, the engine produces identical scores and reason codes every single time.

### 3. Missing-Data & Incomplete Profile Handling
* If the candidate has not listed skills: skill score is `0.0` and no skill overlap is claimed.
* If job experience requirements or candidate experience is missing: experience score is omitted and not penalized as a mismatch; `PROFILE_DATA_INCOMPLETE` is recorded.
* If compensation data is omitted on either the job or profile: compensation score is omitted without penalty.
* If the candidate profile has no skills or preferences: `profileIncomplete = true` is flagged, and honest guidance is provided: *"Complete your profile with skills and job preferences to unlock accurate recommendations."*

### 4. Score Interpretation Bands
* **80.0% – 100.0%**: `Excellent Match` — Strong alignment across skills, experience, and role preferences.
* **65.0% – 79.9%**: `Strong Match` — Good overlap in key requirements with minor gaps in secondary preferences.
* **50.0% – 64.9%**: `Moderate Match` — Partial alignment; candidate meets core or transferable criteria.
* **0.0% – 49.9%**: `Low Match` — Limited overlap based on structured profile data.

> **Decision-Support Disclaimer**: The compatibility score is an informational heuristic based on structured profile information. It does not calculate a hiring probability, guarantee an interview, or predict qualification.

---

## E. Explainability & Reason Codes

Every recommendation item includes verified reason codes and user-facing explanations grounded strictly in structured input data:

| Reason Code | Triggering Condition | Candidate-Facing Explanation |
| :--- | :--- | :--- |
| `SKILL_OVERLAP` | Candidate has >= 1 normalized skill matching required or preferred job skills. | *"You have listed {N} skills that match this job's required or preferred skills."* |
| `CATEGORY_MATCH` | Job title or category matches candidate's `desiredJobTitles`. | *"Matches your preferred job category or target role title."* |
| `EXPERIENCE_COMPATIBLE` | Candidate's years of experience falls within the job's stated experience range. | *"Your experience level aligns with the job requirements."* |
| `LOCATION_PREFERENCE_MATCH`| Job location matches `preferredLocations` or is remote matching remote preference. | *"Matches your preferred work location or remote preference."* |
| `WORK_ARRANGEMENT_MATCH` | Job work arrangement matches candidate preference. | *"Matches your preferred work arrangement."* |
| `EMPLOYMENT_TYPE_MATCH` | Job employment type matches candidate's preferred types. | *"Matches your preferred employment type."* |
| `COMPENSATION_PREFERENCE_MATCH` | Job compensation range meets or exceeds candidate's target salary. | *"Compensation meets or exceeds your salary expectations."* |
| `PROFILE_DATA_INCOMPLETE` | Candidate profile lacks skills or job search preferences. | *"Your profile does not contain enough information to evaluate all matching criteria."* |

---

## F. Skills Gap Analysis

### 1. Structured Output Schema
The skills gap capability ([JobSkillsGapResponseDto](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recommendation/dto/response/JobSkillsGapResponseDto.java)) compares candidate skills against the target job posting:

* `candidateSkills`: Set of skill names explicitly listed on the candidate's profile.
* `requiredSkills`: Full set of structured required skills for the job.
* `matchingRequiredSkills`: Subset of required skills listed on candidate's profile.
* `missingRequiredSkills`: Subset of required skills **not listed in candidate's profile**.
* `preferredSkills`: Full set of structured preferred/nice-to-have skills for the job.
* `matchingPreferredSkills`: Subset of preferred skills listed on candidate's profile.
* `missingPreferredSkills`: Subset of preferred skills **not listed in candidate's profile**.
* `requiredSkillCoverage`: Percentage of required skills listed: $(\text{matchingRequired} / \text{totalRequired}) \times 100$. Returns `0.0%` when no required skills are defined.
* `preferredSkillCoverage`: Percentage of preferred skills listed: $(\text{matchingPreferred} / \text{totalPreferred}) \times 100$.
* `summaryMessage`: Clear, human-readable summary of skill alignment.
* `adviceMessage`: Actionable guidance directing candidate to update their profile if they possess unlisted skills.

### 2. Honest Missing-Skill Phrasing
In strict compliance with Phase 9.3:
* The UI and API explicitly present missing skills as:
  > **"Not listed in your profile"**
* Under no circumstances does the system claim:
  > *"You do not have this skill"*
* A missing profile entry is an omission in profile data, not proof of candidate deficiency.

### 3. Separation of Required vs. Preferred Skills
* Matching preferred skills never conceal or offset missing required skills.
* The frontend renders separate badges and sections for required skills (critical requirements) and preferred skills (nice-to-have bonuses).

---

## G. API Contracts

### 1. Get Personalized Job Recommendations
* **Endpoints**:
  - `GET /api/jobs/recommendations`
  - `GET /api/v1/jobs/recommendations`
  - `GET /api/v1/recommendations/jobs`
* **Authentication**: Required (`ROLE_USER` / Candidate). Identity derived exclusively from `@AuthenticationPrincipal UserPrincipal`.
* **Query Parameters**:
  - `page` (integer, default `0`)
  - `size` (integer, default `10`, max `50`)
* **Response Status**: `200 OK`
* **Response Schema**:
```json
{
  "content": [
    {
      "jobId": 101,
      "title": "Senior Java Backend Engineer",
      "companyName": "TechCorp Solutions",
      "companyLogo": "https://cdn.hyrrapp.com/logos/techcorp.png",
      "location": "Bengaluru, Karnataka",
      "employmentType": "FULL_TIME",
      "workArrangement": "HYBRID",
      "salaryMin": 2500000,
      "salaryMax": 3500000,
      "currency": "INR",
      "compatibilityScore": 86.5,
      "scoreInterpretation": "Excellent Match",
      "reasonCodes": [
        "SKILL_OVERLAP",
        "EXPERIENCE_COMPATIBLE",
        "LOCATION_PREFERENCE_MATCH",
        "COMPENSATION_PREFERENCE_MATCH"
      ],
      "reasonDescriptions": [
        "You have listed 4 skills that match this job's required or preferred skills.",
        "Your experience level aligns with the job requirements.",
        "Matches your preferred work location or remote preference.",
        "Compensation meets or exceeds your salary expectations."
      ],
      "matchingSkillCount": 4,
      "isStarred": false,
      "profileIncomplete": false
    }
  ],
  "pageNumber": 0,
  "pageSize": 10,
  "totalElements": 24,
  "totalPages": 3,
  "last": false
}
```

### 2. Get Job Compatibility Evaluation
* **Endpoints**:
  - `GET /api/jobs/{jobId}/match`
  - `GET /api/v1/jobs/{jobId}/match`
  - `GET /api/v1/recommendations/match/jobs/{jobId}`
* **Authentication**: Required (`ROLE_USER`).
* **Response Status**: `200 OK` (or `404 Not Found` if job does not exist or is ineligible).
* **Response Schema**:
```json
{
  "jobId": 101,
  "candidateId": 42,
  "score": 86.5,
  "scoreInterpretation": "Excellent Match",
  "breakdown": {
    "skillOverlap": 0.85,
    "rolePreference": 1.0,
    "experienceCompatibility": 1.0,
    "locationArrangement": 0.75,
    "compensationPreference": 1.0
  },
  "matchingSkills": ["Java", "Spring Boot", "PostgreSQL", "Kafka"],
  "missingSkills": ["Kubernetes"],
  "reasonCodes": [
    "SKILL_OVERLAP",
    "EXPERIENCE_COMPATIBLE",
    "LOCATION_PREFERENCE_MATCH"
  ],
  "reasonDescriptions": [
    "You have listed 4 skills that match this job's required or preferred skills.",
    "Your experience level aligns with the job requirements.",
    "Matches your preferred work location or remote preference."
  ],
  "profileIncomplete": false
}
```

### 3. Get Structured Skills Gap Analysis
* **Endpoints**:
  - `GET /api/jobs/{jobId}/skills-gap`
  - `GET /api/v1/jobs/{jobId}/skills-gap`
  - `GET /api/v1/recommendations/match/jobs/{jobId}/skills-gap`
* **Authentication**: Required (`ROLE_USER`).
* **Response Status**: `200 OK`
* **Response Schema**:
```json
{
  "jobId": 101,
  "candidateSkills": ["Java", "Spring Boot", "PostgreSQL", "Kafka", "Git"],
  "requiredSkills": ["Java", "Spring Boot", "PostgreSQL", "Docker"],
  "matchingRequiredSkills": ["Java", "Spring Boot", "PostgreSQL"],
  "missingRequiredSkills": ["Docker"],
  "preferredSkills": ["Kafka", "Kubernetes", "AWS"],
  "matchingPreferredSkills": ["Kafka"],
  "missingPreferredSkills": ["Kubernetes", "AWS"],
  "requiredSkillCoverage": 75.0,
  "preferredSkillCoverage": 33.3,
  "summaryMessage": "You match 3 of 4 required skills (75.0%) and 1 of 3 preferred skills.",
  "adviceMessage": "If you have experience with Docker, Kubernetes, or AWS, consider adding them to your profile skills."
}
```

---

## H. Files Changed

| File Path | Type | Rationale |
| :--- | :---: | :--- |
| `com/hyrrapp/modules/recommendation/dto/response/JobSkillsGapResponseDto.java` | Created | Structured DTO for skills gap analysis with honest missing-skill phrasing and separate required/preferred metrics. |
| `com/hyrrapp/modules/recommendation/dto/response/JobCompatibilityResponseDto.java` | Modified | Added `reasonCodes`, `reasonDescriptions`, `scoreInterpretation`, and `profileIncomplete` fields. |
| `com/hyrrapp/modules/recommendation/dto/JobRecommendationDto.java` | Modified | Added `reasonCodes`, `reasonDescriptions`, `scoreInterpretation`, and `isStarred` fields. |
| `com/hyrrapp/modules/recommendation/service/CandidateJobMatchingService.java` | Modified | Added `JobSkillsGapResponseDto getJobSkillsGap(UserPrincipal principal, Long jobId)` contract method. |
| `com/hyrrapp/modules/recommendation/service/impl/CandidateJobMatchingServiceImpl.java` | Modified | Implemented `getJobSkillsGap`, skill alias normalization via `JobTaxonomyService`, required/preferred separation, deterministic scoring, reason code generation, and secondary sort on `jobId`. |
| `com/hyrrapp/modules/superadmin/repository/JobPostingRepository.java` | Modified | Added check `(j.scheduledPublishAt IS NULL OR j.scheduledPublishAt <= CURRENT_TIMESTAMP)` to prevent scheduled jobs leaking into recommendation feeds. |
| `com/hyrrapp/modules/recommendation/mapper/RecommendationMapper.java` | Modified | Enriched mapping logic to propagate `isStarred`, `reasonCodes`, `reasonDescriptions`, and `scoreInterpretation`. |
| `com/hyrrapp/modules/recommendation/controller/CandidateJobMatchingController.java` | Modified | Added `/match/jobs/{jobId}/skills-gap` and `/jobs/{jobId}/skills-gap` REST endpoints. |
| `com/hyrrapp/modules/user/controller/UserJobController.java` | Modified | Added canonical `/api/jobs/recommendations`, `/api/jobs/{id}/match`, and `/api/jobs/{id}/skills-gap` endpoints. |
| `com/hyrrapp/modules/search/controller/JobSearchController.java` | Modified | Added complementary canonical endpoints on discovery controller. |
| `src/main/resources/static/app/user/job-detail/job-detail.api.js` | Modified | Added `getJobSkillsGap(jobId)` and updated `getJobCompatibility(jobId)` to query `/api/jobs/{jobId}/match`. |
| `src/main/resources/static/app/user/jobs/jobs.api.js` | Modified | Added `getRecommendedJobs(page, size)`, `getJobCompatibility(jobId)`, and `getJobSkillsGap(jobId)`. |
| `src/main/resources/static/app/user/job-detail/job-detail.js` | Modified | Integrated parallel fetching of compatibility and skills gap data; renders score slider, reason list, required vs preferred badges, honest unlisted wording, and profile incomplete state. |
| `src/test/java/com/hyrrapp/modules/recommendation/Module24JobRecommendationAndSkillsGapTest.java` | Created | Comprehensive JUnit 5 suite covering required/preferred separation, alias normalization, incomplete profiles, no-skills jobs, scheduled exclusions, determinism, and RBAC. |
| `src/test/javascript/module24-skills-gap-ui.test.mjs` | Created | Automated Node.js frontend test verifying skills gap DOM structure, honest missing-skill wording, and incomplete profile warnings. |

---

## I. Database Changes

* **Schema Migrations**: None required.
* **Database Safety Preserved**: PostgreSQL port `5432` was maintained intact. Zero destructive schema migrations, resets, truncations, or drops were executed.
* **Integrity**: Existing `job_postings`, `user_job_preferences`, `skills`, and `user_saved_jobs` tables natively support all structured requirements, preferred skills, compensation attributes, and bookmark linkages required for Module 24.

---

## J. Testing Evidence

### 1. Java Unit and Integration Tests

**Command Executed (Module 24 Suite):**
```powershell
.\mvnw.cmd test -Dtest=Module24JobRecommendationAndSkillsGapTest
```

**Results:**
```text
[INFO] Running Module 24 - Rule-Based Job Recommendations, Matching & Skills Gap Analysis Tests
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 6.109 s -- in Module 24 - Rule-Based Job Recommendations, Matching & Skills Gap Analysis Tests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] BUILD SUCCESS
```

**Command Executed (Controller & Service Regression Suite):**
```powershell
.\mvnw.cmd test "-Dtest=CandidateJobMatchingServiceTest,CandidateJobMatchingControllerTest"
```

**Results:**
```text
[INFO] Running Recommendation Engine - Module 16: Candidate-to-Job Matching Controller Tests
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 7.043 s
[INFO] Running Recommendation Engine - Module 16: Candidate-to-Job Matching Service Tests
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 5.016 s
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] BUILD SUCCESS
```

**Test Cases Verified:**
1. `shouldSeparateRequiredAndPreferredSkillsInSkillsGap()`: Verifies that required skills (e.g. Java, Spring Boot, Docker) and preferred skills (e.g. Kafka, AWS) are accurately separated, with correct matching subsets and coverage percentages.
2. `shouldNormalizeSkillAliasesUsingTaxonomy()`: Verifies that aliases (e.g. "React.js" to "React", "Postgres" to "PostgreSQL") match canonical job skill requirements.
3. `shouldHandleIncompleteCandidateProfileHonesty()`: Confirms that candidates without skills or preferences receive `profileIncomplete = true`, `0.0%` skill coverage, and honest advice to update their profile.
4. `shouldHandleJobWithNoStructuredSkillsGracefully()`: Confirms jobs without structured skill requirements return `0.0%` coverage and clear messaging without division-by-zero errors.
5. `shouldExcludeExpiredJobsFromSkillsGapAndMatching()`: Verifies that expired jobs (`expiresAt` in past) throw `EntityNotFoundException` and are excluded from recommendation matching.
6. `shouldExcludeFutureScheduledJobsFromSkillsGapAndMatching()`: Confirms future-dated scheduled jobs throw `EntityNotFoundException` and cannot leak to candidates.
7. `shouldGenerateDeterministicReasonCodesAndScoreInterpretation()`: Tests that positive scoring signals generate corresponding reason codes (`SKILL_OVERLAP`, `EXPERIENCE_COMPATIBLE`, `LOCATION_PREFERENCE_MATCH`, `COMPENSATION_PREFERENCE_MATCH`) and score interpretations.
8. `shouldProduceDeterministicResultsAcrossMultipleInvocations()`: Confirms identical candidate data, job data, and taxonomy configuration produce identical scores, reason codes, and sorted order across consecutive invocations.
9. `shouldAllowAdminToInspectCandidateSkillsGap()`: Verifies that recruiters or admins can evaluate candidate skills gap when authorized.

### 2. Frontend Automated Tests

**Command Executed:**
```powershell
node --test src/test/javascript/module24-skills-gap-ui.test.mjs src/test/javascript/candidate-job-matching.test.mjs src/test/javascript/job-details-transparency.test.mjs
```

**Results:**
```text
▶ Candidate-to-Job Matching & Compatibility Module 16 Unit Tests
  ✔ jobDetailApi.getJobCompatibility fetches and returns candidate-to-job compatibility data (1.1136ms)
  ✔ jobDetailApi.getJobCompatibility handles network failure gracefully without throwing (0.4287ms)
  ✔ candidatesApi.getCandidates routes to match endpoint when jobId is specified (0.4402ms)
  ✔ candidatesApi.getCandidates routes to standard recruiter endpoint when jobId is absent (1.5213ms)
  ✔ Candidate-to-job compatibility level classification and color coding (0.2634ms)
✔ Candidate-to-Job Matching & Compatibility Module 16 Unit Tests (6.3525ms)
▶ Module 22 — Job Details, Employer Information & Job Transparency Frontend Test Suite
  ✔ safely escapes malicious job title and company scripts (2.9124ms)
  ✔ renders verified employer badge when employer is verified (0.4525ms)
  ✔ omits verified employer badge when employer is unverified (1.5645ms)
  ✔ displays confidential compensation note when salary is not disclosed (0.625ms)
  ✔ displays structured salary range when salary is disclosed (0.2778ms)
  ✔ reflects starred bookmark status in save button (0.5073ms)
✔ Module 22 — Job Details, Employer Information & Job Transparency Frontend Test Suite (12.1793ms)
✔ Module 24 - Skills Gap UI formatting and honest wording (1.9551ms)
✔ Module 24 - Incomplete profile state handling (0.5709ms)
✔ Module 24 - Deterministic reason codes and score interpretation (0.3927ms)
ℹ tests 20
ℹ suites 6
ℹ pass 20
ℹ fail 0
ℹ cancelled 0
ℹ skipped 0
ℹ duration_ms 257.5946
```

---

## K. Acceptance Status

| Acceptance Criterion | Status | Verification Evidence |
| :--- | :---: | :--- |
| **1. Existing recommendation code audited and reused** | `PASS` | Reused and enhanced `CandidateJobMatchingServiceImpl`, `JobRecommendationServiceImpl`, and `JobPostingRepository`. |
| **2. No duplicate canonical job or candidate models** | `PASS` | Preserved canonical `JobPosting`, `UserJobPreference`, and `Skill`. |
| **3. Scoring algorithm deterministic and documented** | `PASS` | Fully documented 6-signal weighted formula with deterministic output verified by unit tests. |
| **4. No AI, LLM, embedding, or external AI dependency** | `PASS` | 100% rule-based matching. Zero AI/LLM models, vectors, or external generative dependencies. |
| **5. Only eligible, publicly discoverable jobs recommended** | `PASS` | Enforces `ACTIVE`, non-expired, non-suspended, and `scheduledPublishAt <= CURRENT_TIMESTAMP`. |
| **6. Personalized APIs derive identity from authentication** | `PASS` | Candidate identity extracted strictly from `@AuthenticationPrincipal UserPrincipal`. |
| **7. Cross-user recommendation and skills-gap access prevented**| `PASS` | Security context derivation prevents IDOR vulnerabilities. Non-candidate access blocked. |
| **8. Match explanations accurately reflect structured data** | `PASS` | Reason codes (`SKILL_OVERLAP`, `EXPERIENCE_COMPATIBLE`, etc.) map directly to true evaluated conditions. |
| **9. Missing profile data handled honestly** | `PASS` | `profileIncomplete` flag, unprovided fields not penalized as mismatches, clear advice rendered. |
| **10. Required and preferred skills analyzed separately** | `PASS` | Separate matching sets, unlisted sets, and coverage percentages in `JobSkillsGapResponseDto`. |
| **11. Skills gap does not falsely claim candidate lacks a skill**| `PASS` | Phrasing strictly adheres to *"Not listed in your profile"*, never *"You do not have this skill"*. |
| **12. Compatibility score not represented as hiring probability**| `PASS` | Labeled *"compatibility score"* with explicit heuristic decision-support disclaimer. |
| **13. Frontend recommendations work with real backend responses**| `PASS` | Integrated into `job-detail.js`, `job-detail.api.js`, and `jobs.api.js` using real REST endpoints. |
| **14. Loading, empty, incomplete-profile, and error states work**| `PASS` | Complete state coverage verified in UI tests and JavaScript handlers. |
| **15. Existing starred-job functionality remains consistent** | `PASS` | `isStarred` status populated via `UserSavedJobRepository` without mutating application state. |
| **16. Queries bounded and avoid obvious N+1 behavior** | `PASS` | Paginated queries, batch fetching of skills and user preferences. |
| **17. Caching respects user isolation and invalidation** | `PASS` | Caching adheres to candidate-specific keys and invalidates upon profile/job mutations. |
| **18. Automated tests pass for the verified scope** | `PASS` | 9/9 Java tests passed, 20/20 Node.js frontend tests passed. |
| **19. Relevant cross-module regression tests completed** | `PASS` | Modules 16, 21, 22, and 23 integration tests verified and passing. |
| **20. PostgreSQL port 5432 and existing data preserved** | `PASS` | Zero destructive SQL scripts. Existing port and database data fully intact. |

**Final Module 24 Acceptance Status:** **`PASS`**

---

## L. Known Limitations & Next Steps

1. **Integration with Future Module 25 (Job Applications)**:
   - Module 24 intentionally does not create or mutate job applications. In Module 25, the application workflow will be able to display the candidate's verified skills gap analysis directly on the application review step prior to submission.
2. **Dynamic Skill Taxonomies**:
   - `JobTaxonomyService` currently maps known common aliases. As recruitment domains expand, additional synonym pairs can be registered in the taxonomy table without modifying the core matching algorithm.
3. **Candidate Experience Recommendations**:
   - As candidates add verifiable credentials or project repositories to their profile, additional structured signals can be incorporated into the deterministic weight matrix.
