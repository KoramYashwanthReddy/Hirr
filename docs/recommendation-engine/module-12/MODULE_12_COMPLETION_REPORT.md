# MODULE 12: SIMILAR JOBS & ALTERNATIVE OPPORTUNITY RECOMMENDATION ENGINE
## Production Completion Report

**Executive Summary:**  
Module 12 delivers an enterprise-grade, dual-mode similarity and alternative opportunity recommendation engine for HirrApp. Built natively on Spring Boot 3.5.x, Java 21, PostgreSQL, Redis, and Vanilla JavaScript, Module 12 introduces **Mode A (Similar Jobs)** for job-to-job item similarity and **Mode B (Alternative Opportunities)** for candidate-personalized intent recovery when a job posting is closed, mismatched, or already applied to.

---

## 1. Confirmed Module Scope and Roadmap Numbering

* **Authoritative Module Number**: **Module 12**
* **Module Title**: **Similar Jobs & Alternative Opportunity Recommendation Engine**
* **Owning Phase**: Phase 2 — Job Discovery & Career Matching Engine
* **Preceding Modules Verified**:
  - Module 01: Recommendation Architecture & Codebase Audit
  - Module 02: Recommendation Domain Models, DTOs & Contracts
  - Module 03: Role-Based Access Control & Permissions
  - Module 04: Configuration Properties & Feature Switches
  - Module 05: Data Persistence & Lifecycle Management
  - Module 06: User Recommendation Preferences
  - Module 07: Activity & Impression Tracking
  - Module 08: User Interest Profiling & Behavioral Intent
  - Module 09: Profile Intelligence & Career Intelligence
  - Module 10: Recommendation Feedback & Dismissal Suppression
  - Module 11: Personalized Job Recommendation Engine
* **Next Module**: **Module 13 — Company Discovery & Recommendation Engine**

---

## 2. Repository Audit Findings & Architecture Alignment

1. **No Duplicate Engines**: Module 12 reuses existing `JobPostingRepository`, `JobRecommendationDto`, `SimilarJobDto`, `UserSkillRepository`, `UserJobPreferenceRepository`, and `RecommendationSecurityValidator`.
2. **Clear Separation of Modes**:
   - **Mode A (Similar Jobs)**: Pure content-based item-to-item similarity measuring feature distance between two job postings. The reference job is strictly excluded from results (`!job.getId().equals(refId)`). Public viewing is supported; when authenticated, active user dismissals are filtered out.
   - **Mode B (Alternative Opportunities)**: Context-aware candidate suitability engine. Preserves opportunity intent while personalizing to the authenticated candidate's verified skills, career tier (`CareerLevel`), and explicit job preferences (`UserJobPreference`). Admin accounts (`ADMIN`, `SUPER_ADMIN`) are strictly barred via `RecommendationSecurityValidator`.
3. **Cache Resiliency**: Dual-tier Redis key convention with TTL and graceful database fallback. Cache invalidation is wired directly into job lifecycle updates, feedback dismissals, and application status changes.

---

## 3. Files Created and Modified

### Created Files
| File Path | Description |
|---|---|
| `com/hyrrapp/modules/recommendation/service/SimilarJobRecommendationService.java` | Core service interface defining `getSimilarJobs` and `getAlternativeOpportunities`. |
| `com/hyrrapp/modules/recommendation/service/impl/SimilarJobRecommendationServiceImpl.java` | Enterprise dual-mode implementation with deterministic 8-dimension similarity and 5-dimension intent recovery. |
| `src/test/java/com/hyrrapp/modules/recommendation/SimilarJobRecommendationServiceTest.java` | Unit and integration test suite covering scoring, tie-breaking, exclusions, and security. |
| `docs/recommendation-engine/module-12/MODULE_12_COMPLETION_REPORT.md` | Authoritative completion report. |
| `docs/recommendation-engine/module-12/MODULE_12_EXECUTION_STATUS.md` | Verification status summary. |

### Modified Files
| File Path | Changes |
|---|---|
| `com/hyrrapp/modules/recommendation/mapper/RecommendationMapper.java` | Added `toSimilarJobDto` and `toAlternativeJobRecommendationDto` mapping methods. |
| `com/hyrrapp/config/redis/RedisKeyService.java` | Added `getSimilarJobsKey` and `getAlternativeOpportunitiesKey`. |
| `com/hyrrapp/config/redis/CacheInvalidationService.java` | Added `invalidateSimilarJobs` and `invalidateAlternativeOpportunities`, invoked on job updates and feedback changes. |
| `com/hyrrapp/modules/recommendation/controller/RecommendationFeedController.java` | Exposed `GET /api/v1/recommendations/jobs/{jobId}/similar`, `GET /api/v1/recommendations/jobs/{jobId}/alternatives`, and `GET /api/v1/recommendations/jobs/alternatives`. |
| `src/test/java/com/hyrrapp/modules/recommendation/RecommendationFeedControllerTest.java` | Updated controller tests with MockMvc assertions for similar and alternative opportunity endpoints. |
| `src/main/resources/static/app/user/jobs/jobs.api.js` | Added `getSimilarJobs` and `getAlternativeOpportunities` client methods. |
| `src/main/resources/static/app/user/jobs/job-detail/job-detail.render.js` | Added mount containers for similar and alternative opportunities in split view. |
| `src/main/resources/static/app/user/jobs/job-detail/job-detail.js` | Implemented `loadSimilarJobs` and `loadAlternativeOpportunities` with real cards and evidence explanations. |
| `src/main/resources/static/app/user/jobs/job-detail/job-detail.css` | Added styling for similar and alternative recommendation cards, score badges, and banners. |
| `src/main/resources/static/app/user/jobs/jobs.js` | Wired `loadSplitViewSimilarAndAlternativeJobs` to render similar and alternative feeds when browsing jobs. |

---

## 4. Scoring Model and Configured Dimensions

### 4.1 Mode A: Similar Jobs (Job-to-Job Similarity)

| Dimension | Weight | Calculation Method |
|---|---|---|
| **Skills Overlap** | **30%** | Normalized intersection of canonical skills: `(2.0 * \|A ∩ B\|) / (\|A\| + \|B\|) * 100`. |
| **Job Title & Role** | **20%** | Tokenized Jaccard similarity with synonym canonicalization (e.g., Engineer ↔ Developer, Backend ↔ Server). |
| **Experience & Seniority** | **15%** | Tier distance matrix: exact tier = 100%, 1 level = 75%, 2 levels = 45%, distant = 20%. |
| **Department & Responsibilities** | **10%** | Department equality (80%) + keyword overlap of core responsibilities text (20%). |
| **Work Arrangement & Location** | **10%** | Dual-Remote = 100%, same city/region = 100%, Remote/Hybrid cross = 70%, same mode = 60%. |
| **Employment Type** | **5%** | Exact match = 100%, Full-time vs Contract = 40%, unspecified = 60%. |
| **Salary Range Compatibility** | **5%** | Numeric regex extraction; overlapping or within 25% range = 100%, unspecified = 70%. |
| **Company & Domain Context** | **5%** | Same company domain = 100%, same hiring company = 85%, general = 60%. |
| **Total** | **100%** | Clamped deterministic score (0 - 100). |

* **Tie-Breaking Order**:
  1. `similarityScore DESC`
  2. `applicationsCount ASC` (prioritizes opportunities where applicant has higher hiring probability)
  3. `createdAt DESC` (posting freshness)
  4. `jobId DESC` (stable identity order)

### 4.2 Mode B: Alternative Opportunities (Candidate-Personalized Intent Recovery)

| Dimension | Weight | Evaluation Method |
|---|---|---|
| **Candidate Skills Match** | **35%** | Matches candidate's verified skills against candidate job required skills. |
| **Experience & Career Level** | **20%** | Aligns candidate's `CareerLevel` with job requirements. Boosted when reason is `EXPERIENCE_MISMATCH`. |
| **User Job Preferences** | **20%** | Matches candidate's explicit work modes, locations, and employment types. Boosted on `LOCATION_MISMATCH`. |
| **Reference Job Intent Continuity** | **15%** | Preserves original technical domain and category. Boosted when original job is `CLOSED`. |
| **Opportunity Freshness** | **10%** | Active openings count and recency bonus for newly posted jobs. |
| **Total** | **100%** | Clamped candidate relevance score (0 - 100). |

---

## 5. Eligibility, Exclusions, and Security Rules

1. **Reference Job Exclusion**: The reference job itself is strictly excluded (`!candidate.getId().equals(refJob.getId())`).
2. **Lifecycle Exclusions**: Closed (`status != 'ACTIVE'`), deleted, or expired jobs (`applicationDeadline < today`) are never recommended.
3. **Active Dismissals (Module 10)**: Authenticated users never receive jobs actively dismissed or hidden (`feedbackService.getSuppressedTargetIds(userId, JOBS)`).
4. **Already Applied Exclusion**: Alternative opportunities exclude jobs the candidate has already applied to (`appliedJobIds`).
5. **Administrative Feed Bar**: `securityValidator.assertUserNotAdmin(principal)` ensures `ADMIN` and `SUPER_ADMIN` accounts cannot access recommendation feeds.
6. **Graceful Public Access**: Anonymous users can browse similar jobs for public job postings without personalization leaks.

---

## 6. REST API Endpoints and Contracts

### 6.1 `GET /api/v1/recommendations/jobs/{jobId}/similar`
* **Access**: Public / Authenticated non-admin
* **Query Parameters**: `page` (default 0), `size` (default 10, max 50)
* **Response**: `ApiResponse<PageResponse<SimilarJobDto>>`
```json
{
  "success": true,
  "message": "Similar job opportunities retrieved successfully",
  "data": {
    "content": [
      {
        "jobId": 2,
        "title": "Spring Boot Engineer",
        "companyId": 10,
        "companyName": "GlobalTech",
        "location": "Hyderabad, India (Hybrid)",
        "workMode": "HYBRID",
        "employmentType": "FULL_TIME",
        "salaryRange": "$110,000 - $140,000",
        "similarityScore": 84,
        "commonSkills": ["Java", "Spring Boot", "PostgreSQL"],
        "similarityReason": "Shares required skills (Java, Spring Boot, PostgreSQL) with matching MID seniority",
        "recommendedAt": "2026-10-17T04:15:23"
      }
    ],
    "page": 0,
    "size": 10,
    "totalElements": 1,
    "totalPages": 1,
    "last": true
  }
}
```

### 6.2 `GET /api/v1/recommendations/jobs/{jobId}/alternatives`
* **Access**: `@PreAuthorize("isAuthenticated()")`
* **Query Parameters**: `reason` (e.g., `CLOSED`, `EXPERIENCE_MISMATCH`, `LOCATION_MISMATCH`, `ALREADY_APPLIED`), `page`, `size`
* **Response**: `ApiResponse<PageResponse<JobRecommendationDto>>`

### 6.3 `GET /api/v1/recommendations/jobs/alternatives`
* **Access**: `@PreAuthorize("isAuthenticated()")`
* **Query Parameters**: `jobId` (optional), `reason` (optional), `page`, `size`
* **Response**: `ApiResponse<PageResponse<JobRecommendationDto>>`

---

## 7. Redis Caching & Invalidation Architecture

* **Similar Jobs Cache Key**: `hirr:rec:similar:job:{jobId}:p{page}:s{size}` (TTL: 60 minutes)
* **Alternative Opportunities Cache Key**: `hirr:rec:alt:j:{jobId}:u:{userId}:r:{reason}:p{page}:s{size}` (TTL: 30 minutes)
* **Invalidation Triggers**:
  - `invalidateJobCache(companyId, jobId)` -> purges `hirr:rec:similar:job:{jobId}:*` and `hirr:rec:alt:j:{jobId}:*`.
  - `invalidateRecommendationFeedback(userId, category)` -> purges user's alternative opportunity caches.
  - `invalidateJobRecommendations(userId)` -> purges alternative opportunity caches.

---

## 8. Verification Results

### 8.1 Module 12 Automated Tests
* **Command**: `.\mvnw.cmd test -Dtest="SimilarJobRecommendationServiceTest,RecommendationFeedControllerTest"`
* **Tests Executed**: **13**
* **Failures**: **0**
* **Errors**: **0**
* **Status**: **BUILD SUCCESS**

#### Tests Summary:
- `SimilarJobRecommendationServiceTest`:
  - `getSimilarJobs_ShouldReturnSimilarOpportunities`: PASSED
  - `getSimilarJobs_ShouldExcludeUserDismissals`: PASSED
  - `getSimilarJobs_NotFound_ShouldThrowException`: PASSED
  - `getSimilarJobs_DisabledSwitch_ShouldReturnEmpty`: PASSED
  - `getAlternativeOpportunities_ClosedJob_ShouldRecommendAlignedAlternatives`: PASSED
  - `getAlternativeOpportunities_ExperienceMismatch_ShouldTailorMatch`: PASSED
  - `getAlternativeOpportunities_ShouldExcludeAppliedJobs`: PASSED
  - `getAlternativeOpportunities_SecurityEnforcement`: PASSED
- `RecommendationFeedControllerTest`:
  - `shouldReturnJobRecommendations`: PASSED
  - `shouldPassFiltersToService`: PASSED
  - `shouldReturnSimilarJobs`: PASSED
  - `shouldReturnAlternativeOpportunitiesForJob`: PASSED
  - `shouldReturnGeneralAlternativeOpportunities`: PASSED

### 8.2 Full Recommendation Engine Suite Regression
* **Command**: `.\mvnw.cmd test -Dtest="com.hyrrapp.modules.recommendation.**.*Test"`
* **Total Tests Executed**: **224**
* **Failures**: **0**
* **Errors**: **0**
* **Skipped**: **0**
* **Total Time**: **27.391 s**
* **Status**: **BUILD SUCCESS**

---

## 9. Next Module

* **Next Roadmap Module**: **Module 13 — Company Discovery & Recommendation Engine**
* **Primary Scope**: Personalized employer matching, hiring velocity analysis, and company follow suggestions.
