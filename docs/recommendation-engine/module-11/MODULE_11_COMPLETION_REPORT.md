# HirrApp Recommendation Engine — Module 11 Completion Report

## MODULE 11: PERSONALIZED JOB RECOMMENDATION ENGINE

---

## 1. Executive Summary

Module 11 delivers a production-grade, multi-dimensional, deterministic **Personalized Job Recommendation Engine** for HirrApp.

The engine dynamically evaluates eligible job postings against each authenticated job seeker's explicit preferences, canonical skill inventory, career progression levels, target job titles, location and work arrangements, behavioral interaction vectors, and active feedback/dismissals. Recommendations include evidence-based match reasons, highlight badges, and match scores normalized from 0 to 100.

The implementation strictly excludes administrative accounts (`ADMIN`, `SUPER_ADMIN`), filters out inactive, deadline-passed, dismissed, or already-applied jobs, integrates with Redis caching and invalidation, and connects directly to the live Vanilla JS frontend without mock data or placeholder APIs.

---

## 2. Roadmap Reconciliation & Scope Confirmation

* **Module Number**: Module 11 of 40
* **Module Title**: Personalized Job Recommendation Engine
* **Status**: **COMPLETE & VERIFIED**
* **Verification**: All 15 Module-11 specific tests passed (0 failures, 0 errors). All 213 tests across the entire Recommendation Engine test suite passed cleanly in `26.603 s`.
* **Next Authoritative Module**: Module 12: Similar Job Recommendations & Content Similarity Engine / People & Network Discovery Strategy

### Roadmap Position & Preceding Modules
- **Module 01**: Recommendation Engine Architecture & Codebase Audit (Complete)
- **Module 02**: Recommendation Domain Models, DTOs & Shared Contracts (Complete)
- **Module 03**: Role-Based Access Control & Recommendation Permissions (Complete)
- **Module 04**: Recommendation Configuration & Feature Flags (Complete)
- **Module 05**: Recommendation Data Persistence, Schema & Lifecycle Management (Complete)
- **Module 06**: User Recommendation Preferences Management (Complete)
- **Module 07**: User Activity, Interaction & Impression Tracking (Complete)
- **Module 08**: User Interest Profiling & Behavioral Intent Modeling (Complete)
- **Module 09**: User Profile, Skills & Career Intelligence (Complete)
- **Module 10**: Recommendation Feedback, Dismissals & Personalization Controls (Complete)
- **Module 11**: Personalized Job Recommendation Engine (**Delivered Here**)

---

## 3. Candidate Eligibility & Hard Exclusion Rules

Before ranking or relevance scoring, every candidate job posting undergoes strict eligibility verification:
1. **Lifecycle & Status**: Job posting must have status `ACTIVE` (case-insensitive). Inactive, paused, draft, expired, or closed jobs are strictly excluded.
2. **Application Deadline**: If `applicationDeadline` is present and precedes the current date, the job is excluded.
3. **Dismissal & Feedback Suppression**: Actively dismissed jobs (`is_active = true` and `expires_at > now()`) resolved via `RecommendationFeedbackService.getSuppressedTargetIds` (Module 10) are filtered out.
4. **Already-Applied Jobs**: Authoritative applications in `JobApplicationRepository` (matching company name and job title or job URL) and `ALREADY_APPLIED` feedback records are excluded when `excludeApplied = true`.
5. **Category Exclusions**: If the user has disabled the `JOBS` recommendation category in `RecommendationPreferencesDto`, an empty feed is returned immediately without querying the database.
6. **Administrative Exclusion**: Administrative principals (`ADMIN`, `SUPER_ADMIN`) are strictly rejected via `RecommendationSecurityValidator.assertUserNotAdmin(principal)`.

---

## 4. Multi-Dimensional Personalized Scoring Model

Scoring is deterministic, normalized from 0 to 100, and builds upon established business rules:

| Dimension | Maximum Points | Evidence & Matching Logic |
| :--- | :---: | :--- |
| **Baseline Compatibility** | 65 | Starting score ensuring valid jobs with neutral attributes remain discoverable above minimum baseline. |
| **Skills Relevance** | +20 | Normalized token comparison between candidate's `UserSkill` inventory (Module 09) and job's required skills. `+5` points per matching skill (capped at `+20`). |
| **Preferred Employment Types** | +10 | Exact/contains match against candidate's preferred employment types in `RecommendationPreferencesDto` or `UserJobPreference.getEmploymentTypes()`. |
| **Preferred Locations** | +15 | Matches candidate's preferred locations in `UserJobPreference` and `RecommendationPreferencesDto`. |
| **Desired Title & Headline** | +15 | Matches candidate's desired job titles in `UserJobPreference.getDesiredJobTitles()` or `CareerIntelligenceSummaryDto.getDesiredJobTitles()`. |
| **Experience Level Alignment** | +8 | Matches job's `experienceLevel` against candidate's computed `CareerLevel` (e.g. `SENIOR`, `LEAD_PRINCIPAL`, `MID_LEVEL`). |
| **Work Mode Preference** | +5 | Matches remote / hybrid / on-site preferences against job location or posting specifications. |
| **Saved Job / Behavioral Intent** | +5 | Bonus `+5` points if candidate bookmarked/saved the job; `+2` points for `ACTIVELY_JOB_SEEKING` behavioral intent. |
| **Job Freshness** | +3 | `+3` points if posted within last 3 days; `+2` points if posted within last 7 days. |

### Score Normalization & Threshold Filtering
- Total score is clamped: `finalScore = Math.min(99, Math.max(50, score))`.
- If `finalScore < minMatchScoreThreshold` (configured in user preferences or overridden in request criteria), the job is filtered out.
- Tie-breaking: Sorted by `matchScore` descending, then by `job.id` descending.

---

## 5. Recommendation Reasons & Explainability

Every recommended job includes evidence-based match reasons and structured highlights:
* Examples:
  - `"3 matching skills (Java, Spring Boot, PostgreSQL)"`
  - `"Matches target title: Senior Software Engineer"`
  - `"Preferred Location: Bangalore"`
  - `"Matches FULL_TIME"`
  - `"Matches Remote preference"`
  - `"Aligned with your Senior level"`
  - `"Recently posted"`
  - `"Saved by you"`
* Summary explanation: `"Recommended based on " + String.join(", ", matchHighlights)`.

---

## 6. Architecture & Service Layer Implementation

### 6.1 Core Service Components
* [JobRecommendationService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recommendation/service/JobRecommendationService.java): Extended contract declaring overloaded `getRecommendedJobs(UserPrincipal, JobRecommendationRequest, Pageable)`.
* [JobRecommendationServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recommendation/service/impl/JobRecommendationServiceImpl.java): Complete Module 11 engine implementation incorporating:
  - Multi-dimensional scoring and evidence generation.
  - Integration with `CareerIntelligenceService` (Module 09), `RecommendationInterestSignalProvider` (Module 08), `RecommendationFeedbackService` (Module 10), `JobApplicationRepository`, and `JobPostingRepository`.
  - Redis cache integration with database fallback.
  - Backward-compatible constructors for older test suites.

### 6.2 REST API Controller
* [RecommendationFeedController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedController.java):
  - `GET /api/v1/recommendations/jobs`: Supports query parameters:
    - `query` (text search query)
    - `location` (location filter)
    - `employmentType` (employment type filter)
    - `workArrangement` (work mode filter)
    - `minimumSalary` & `maximumSalary` (salary bounds)
    - `minScore` (minimum match score threshold)
    - `excludeApplied` (default true)
    - `excludeDismissed` (default true)
    - `page` & `size` (paginated results via `PageResponse<JobRecommendationDto>`)

### 6.3 Redis Caching & Invalidation
* [RedisKeyService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/redis/RedisKeyService.java):
  - `getJobRecommendationFeedKey(userId, page, size, filterHash)` -> `hirr:rec:jobs:{userId}:p{page}:s{size}:{hash}`
* [CacheInvalidationService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/redis/CacheInvalidationService.java):
  - `invalidateJobRecommendations(Long userId)` -> evicts `"hirr:rec:jobs:" + userId + ":*"` and Spring cache `"hirr_recommendations"`. Automatically triggered on feedback submissions, dismissals, restores, or preference updates.

---

## 7. Frontend Integration

### 7.1 Files Modified
* [jobs.api.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/jobs/jobs.api.js):
  - Upgraded `getRecommendedJobs(params, legacySize)` to accept comprehensive filter objects and build dynamic query strings for `/api/v1/recommendations/jobs`.
* [jobs.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/jobs/jobs.js):
  - Updated `loadJobs()` to prioritize `/api/v1/recommendations/jobs` when candidate is viewing default feeds.
  - Enhanced `normalizeDbJob(j)` to retain `matchScore`, `explanation`, `matchHighlights`, `matchedSkills`, `hasApplied`, and `isSaved`.
  - Updated `renderJobCard(job)` to render a match score chip (`★ 92% Match`) and match explanation checkmark row.

---

## 8. Test Execution & Verification

### 8.1 Module 11 Dedicated Tests
* `PersonalizedJobRecommendationEngineTest`: **8 passed**
  - `shouldFilterIneligibleJobs`: Inactive, expired, and dismissed jobs excluded.
  - `shouldExcludeAlreadyAppliedJobs`: Authoritative applications excluded when `excludeApplied = true`.
  - `shouldIncludeAppliedJobsWhenRequested`: Applied jobs included with `hasApplied = true` when `excludeApplied = false`.
  - `shouldBoostScoreForMatchedSkills`: Skill matching boost and `matchedSkills` tracking verified.
  - `shouldScoreCareerIntelligenceAndPreferences`: CareerLevel, desired title, work mode, and saved job scoring verified.
  - `shouldApplyDetailedFilterCriteria`: Filter criteria by query, location, employment type, and salary verified.
  - `shouldReturnCachedFeedWhenAvailable`: Redis cache hit returns feed without querying database.
  - `shouldForbidAdminAccounts`: Access denied for `ADMIN` role.
* `RecommendationFeedControllerTest`: **2 passed**
  - `shouldReturnJobRecommendations`: Endpoint serialization and `PageResponse` contract verified.
  - `shouldPassFiltersToService`: Filter parameters correctly mapped to `JobRecommendationRequest`.
* `JobRecommendationServiceTest`: **5 passed** (pre-existing regression tests).
* **Module 11 Total: 15 passed, 0 failures, 0 errors**.

### 8.2 Full Recommendation Suite Regression Test
* **Command**: `.\mvnw.cmd test -Dtest="com.hyrrapp.modules.recommendation.**.*Test"`
* **Total Tests Run**: **213**
* **Failures**: **0**
* **Errors**: **0**
* **Skipped**: **0**
* **Build Status**: **BUILD SUCCESS**
* **Execution Time**: **26.603 s**

---

## 9. Acceptance Criteria Verification

- [x] Authoritative roadmap and preceding modules inspected.
- [x] Real jobs from `JobPostingRepository` and real user data drive recommendations.
- [x] Inactive, expired deadline, and closed jobs excluded.
- [x] Scoring combines skills, title, experience level, preferences, location, behavioral intent, and freshness.
- [x] Missing data handled gracefully without NullPointerExceptions or zero-scoring valid jobs.
- [x] User preferences and career intelligence affect ranking.
- [x] Feedback and dismissals (Module 10) suppress jobs in real time.
- [x] Already-applied jobs are excluded or flagged with `hasApplied = true`.
- [x] Explanations and match highlights are evidence-based.
- [x] REST endpoints enforce authentication and `assertUserNotAdmin`.
- [x] Redis caching with safe database fallback and automatic invalidation.
- [x] Frontend `jobs.js` and `jobs.api.js` updated to display match scores and explanations.
- [x] All 213 tests pass with 0 failures and 0 errors.
