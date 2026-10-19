# MODULE 13: PERSONALIZED COMPANY RECOMMENDATION ENGINE
## Production Completion Report

**Executive Summary:**  
Module 13 delivers a production-grade, highly scalable, and personalized company recommendation engine for the HirrApp Career & Recruitment platform. Built natively on Java 21, Spring Boot 3.5.x, PostgreSQL, Redis, and Vanilla JavaScript, Module 13 scores, ranks, and explains relevant employers for authenticated job seekers. It evaluates career-interest and industry alignment (20%), skills and job market alignment (25%), user preference compatibility (15%), location and work arrangement (10%), company profile relevance (10%), behavioral signals (10%), freshness (5%), and exploration diversity (5%). Crucially, it clearly distinguishes employers with matching open positions from reputable organizations worth exploring for future openings, enforces strict company eligibility and access restrictions, incorporates feedback/dismissals, utilizes Redis caching with cache invalidation, and integrates directly with the HirrApp frontend network/company discovery experience.

---

## 1. Confirmed Module Scope and Roadmap Numbering

* **Authoritative Module Number**: **Module 13**
* **Module Title**: **Personalized Company Recommendation Engine**
* **Owning Phase**: Phase 2 — Discovery & Recommendation Engines
* **Preceding Modules Verified**:
  - Module 01: Recommendation Engine Architecture & Codebase Audit
  - Module 02: Recommendation Domain Models, DTOs & Contracts
  - Module 03: Role-Based Access Control & Recommendation Permissions
  - Module 04: Recommendation Configuration & Feature Flags
  - Module 05: Data Persistence, Schema & Lifecycle Management
  - Module 06: User Recommendation Preferences Management
  - Module 07: User Activity, Interaction & Impression Tracking
  - Module 08: User Interest Profiling & Behavioral Intent Modeling
  - Module 09: User Profile, Skills & Career Intelligence
  - Module 10: Recommendation Feedback, Dismissals & Personalization Controls
  - Module 11: Personalized Job Recommendation Engine
  - Module 12: Similar Jobs & Alternative Opportunity Recommendation Engine
* **Next Module**: **Module 14 — People You May Know / Professional Network Recommendations**

---

## 2. Repository Audit Findings & Architecture Alignment

1. **Entity & Contract Reuse Without Duplication**:
   - Reused existing canonical `Company` entity (`com.hyrrapp.modules.superadmin.entity.Company`).
   - Reused existing canonical `CompanyRecommendationDto` (`com.hyrrapp.modules.recommendation.dto.CompanyRecommendationDto`) extending `BaseRecommendationDto`.
   - Reused existing `RecommendationMapper.toCompanyRecommendationDto(...)`.
   - Reused `JobPostingRepository` for active job aggregation and skill match analysis.
   - Reused `FollowRepository` for follow status and follower counts, avoiding redundant social graph models.
   - Reused `BlockRepository` for bidirectional user-company exclusion.
   - Reused `RecommendationSecurityValidator` for barring administrative roles (`ADMIN`, `SUPER_ADMIN`).

2. **Eligible Company Discovery vs. Active Vacancy Distinction**:
   - A company does not need open positions to be recommended for career exploration, provided it is an active, verified, non-deleted organization in the user's preferred sector.
   - When a company has active jobs (`openRolesCount > 0`), the engine evaluates skill overlap against each job, highlights specific matching roles, and provides an actionable hiring explanation.
   - When a company has 0 active jobs (`openRolesCount == 0`), the engine provides a discovery score and explicitly explains: *"Prominent employer in [Industry] to explore for future career opportunities"*, never falsely claiming active vacancies.

3. **Performance & Query Optimization (Zero N+1)**:
   - Implemented `findEligibleRecommendationCompanies()` in `CompanyRepository` to retrieve active, verified employers.
   - Implemented `findActiveJobsByCompanyIds(...)` in `JobPostingRepository` to fetch all active job postings for candidate companies in a single batch query, eliminating N+1 job queries.
   - Follow status and follower counts are fetched efficiently.

---

## 3. Files Created and Modified

### Created Files
| File Path | Description |
|---|---|
| `src/main/java/com/hyrrapp/modules/recommendation/dto/request/CompanyRecommendationRequest.java` | Filter request criteria DTO supporting query, industry, location, workArrangement, hasMatchingJobs, minScore, and exclusion flags. |
| `src/main/java/com/hyrrapp/modules/recommendation/service/CompanyRecommendationService.java` | Core service interface defining paginated company recommendation retrieval. |
| `src/main/java/com/hyrrapp/modules/recommendation/service/impl/CompanyRecommendationServiceImpl.java` | Production-grade 8-dimension personalized company recommendation engine implementation. |
| `src/test/java/com/hyrrapp/modules/recommendation/CompanyRecommendationServiceTest.java` | Comprehensive unit and integration test suite (8 tests) verifying scoring, eligibility, exclusions, and edge cases. |
| `docs/recommendation-engine/module-13/MODULE_13_COMPLETION_REPORT.md` | Authoritative completion report for Module 13. |
| `docs/recommendation-engine/module-13/MODULE_13_EXECUTION_STATUS.md` | Executive sign-off and execution summary. |

### Modified Files
| File Path | Changes |
|---|---|
| `src/main/java/com/hyrrapp/modules/superadmin/repository/CompanyRepository.java` | Added `findEligibleRecommendationCompanies()` query for verified, active, non-deleted companies. |
| `src/main/java/com/hyrrapp/modules/superadmin/repository/JobPostingRepository.java` | Added `findActiveJobsByCompanyIds(...)` batch query to eliminate N+1 job fetching. |
| `src/main/java/com/hyrrapp/config/redis/RedisKeyService.java` | Added `getCompanyRecommendationFeedKey(userId, page, size, filterHash)`. |
| `src/main/java/com/hyrrapp/config/redis/CacheInvalidationService.java` | Added `invalidateCompanyRecommendations(userId)`, triggered by company updates, verification changes, and user feedback dismissals. |
| `src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedController.java` | Injected `CompanyRecommendationService` and wired `GET /api/v1/recommendations/companies` returning `ApiResponse<PageResponse<CompanyRecommendationDto>>`. |
| `src/test/java/com/hyrrapp/modules/recommendation/RecommendationFeedControllerTest.java` | Added MockMvc integration test asserting company recommendation feed response structure and query parameter propagation. |
| `src/main/resources/static/app/user/network/network.api.js` | Added `getPersonalizedCompanies(...)` client integration method. |
| `src/main/resources/static/app/user/network/network.js` | Updated company discovery to render personalized recommendations with matchScore, open roles count, and evidence highlights. |

---

## 4. Company Eligibility & Visibility Rules

Before scoring any company, the engine enforces strict eligibility:
1. **Record Existence & Lifecycle**: Company must exist, `deleted != true` (or null), `status == "ACTIVE"` (or null), and `verification == "VERIFIED"` (or null). Suspended, deleted, or unverified draft companies are strictly excluded.
2. **Access Control**: Administrative users (`ADMIN`, `SUPER_ADMIN`) are forbidden from accessing candidate recommendation feeds via `RecommendationSecurityValidator.assertUserNotAdmin(principal)`.
3. **Module 10 Feedback & Suppression**: Companies dismissed or marked as irrelevant/hide by the user (`RecommendationCategory.COMPANIES`) are retrieved from `RecommendationFeedbackService` / `RecommendationFeedbackRepository` and filtered out.
4. **Bidirectional Block Enforcement**: Any company blocked by the user or that has blocked the user (`BlockRepository.findBlockedTargetIds` / `findBlockerActorIds`) is excluded.
5. **Relationship Filtering**: If `excludeFollowed == true`, companies already followed by the candidate are removed.

---

## 5. Scoring Dimensions & Personalization Formula

The engine applies a deterministic, 8-dimension scoring model (0–100 total score):

| Dimension | Weight | Signals & Evaluation Logic |
|---|:---:|---|
| **1. Career-interest & industry alignment** | **20%** | Compares `company.industry` against candidate profile industry, preferred job category, and behavioral category affinities. Exact match awards 20 pts; partial/affinity match awards 14-18 pts; general discovery baseline awards 6-8 pts. |
| **2. Skills & relevant job alignment** | **25%** | Evaluates active jobs under the employer (`JobPostingRepository.findActiveJobsByCompanyIds`). Measures skill intersection between candidate skills (`UserSkillRepository`, `CareerIntelligenceSummaryDto`) and job requirements. Multiple matching roles award up to 25 pts. Companies with 0 jobs receive 5-10 pts baseline if company description aligns with skills. |
| **3. User preference compatibility** | **15%** | Evaluates whether company has open roles or description keywords matching candidate's `desiredJobTitles` (`UserJobPreference`). Matches award 12-15 pts; partial awards 7-10 pts. |
| **4. Location & work-arrangement** | **10%** | Compares company headquarters (`city`, `state`, `country`) and job locations with candidate's `preferredLocations` and `workModes` (Remote/Hybrid). Exact city/remote match awards 10 pts; country match awards 7 pts. |
| **5. Company-profile relevance** | **10%** | Assesses verified status (+4), comprehensive description (+3), logo branding (+2), and website presence (+1). |
| **6. Behavioral interest signals** | **10%** | Evaluates candidate's behavioral intent vector and engagement signals from `RecommendationInterestSignalProvider`. |
| **7. Freshness & activity** | **5%** | Awards +5 pts for jobs posted within 14 days, +3 pts within 30 days, or recently registered/verified organizations. |
| **8. Discovery diversity & exploration** | **5%** | Baseline diversity boost ensuring non-monopolistic, varied discovery across different employers and sectors. |
| **Total** | **100%** | Normalized and clamped between 0 and 100. |

---

## 6. Explanations & Match Highlights

The engine generates truthful, evidence-grounded explanations:
- **Companies with matching active jobs**:
  `"Actively hiring for 3 open roles including Senior Backend Engineer, Java Developer aligned with your skillset."`
- **Companies with active jobs in sector**:
  `"Actively hiring with 2 published openings in Technology."`
- **Companies without current active jobs (Discovery mode)**:
  `"Prominent employer in Technology to explore for future career opportunities."`

Match highlights dynamically include:
- `"Operates in your core industry (Technology)"`
- `"Actively hiring matching roles: Senior Backend Engineer"`
- `"Openings require your skills: Java, Spring Boot"`
- `"Located in your target region (Hyderabad, India)"`
- `"Offers remote work arrangements"`

---

## 7. REST API Contract

### Endpoint: `GET /api/v1/recommendations/companies`
* **Authorization**: Authenticated job seeker (`ROLE_USER`).
* **Request Query Parameters**:
  - `query` / `q`: String (optional search keyword).
  - `industry`: String (optional industry filter).
  - `location`: String (optional location filter).
  - `workArrangement`: String (optional, e.g., `REMOTE`, `HYBRID`).
  - `hasMatchingJobs`: Boolean (if `true`, filters to companies with `openRolesCount > 0`).
  - `minScore`: Integer (0–100 minimum match score).
  - `excludeDismissed`: Boolean (default `true`).
  - `excludeFollowed`: Boolean (default `false`).
  - `page`: Integer (default `0`).
  - `size`: Integer (default `20`, max `50`).
* **Response Contract**:
```json
{
  "success": true,
  "message": "Recommended companies retrieved successfully",
  "data": {
    "content": [
      {
        "id": "e6a25b30-9b6d-4d7a-8b89-b132ef10ad91",
        "category": "COMPANIES",
        "targetId": 10,
        "companyId": 10,
        "name": "TechCorp Solutions",
        "logoUrl": "https://assets.example.com/logos/techcorp.png",
        "industry": "Technology",
        "location": "Hyderabad, Telangana, India",
        "description": "Leading enterprise platform builder",
        "openRolesCount": 2,
        "matchScore": 88,
        "explanation": "Actively hiring for 2 open roles including Senior Backend Engineer, Java Developer aligned with your skillset.",
        "matchHighlights": [
          "Operates in your core industry (Technology)",
          "Actively hiring matching roles: Senior Backend Engineer",
          "Openings require your skills: Java, Spring Boot",
          "Located in your target region (Hyderabad, Telangana, India)"
        ],
        "isFollowing": false,
        "followerCount": 150,
        "recommendedAt": "2026-10-17T04:29:41.000",
        "trackingId": "2bf5109b-63a9-467a-bb44-8d9600a96ec5"
      }
    ],
    "page": 0,
    "size": 20,
    "totalElements": 1,
    "totalPages": 1,
    "first": true,
    "last": true
  }
}
```

---

## 8. Redis Caching & Invalidation Architecture

* **Key Format**: `hirr:rec:companies:{userId}:p{page}:s{size}:{sha256(filterHash)}`
* **TTL**: 60 minutes (`hyrrapp.recommendation.cache-ttl-minutes`).
* **Resiliency**: If Redis is unreachable, queries seamlessly fall back to deterministic database computation without throwing exceptions to the user.
* **Invalidation Triggers**:
  - `CacheInvalidationService.invalidateCompanyRecommendations(userId)`: Clears user's company recommendation cache on feedback dismissal or preference update.
  - `CacheInvalidationService.invalidateCompanyDashboard(companyId)` & `invalidateCompanyVerification(companyId)`: Clears company recommendation cache across users when company metadata or verification changes.

---

## 9. Verification & Test Execution Results

All test suites were executed directly against the workspace:

1. **Module 13 Company Recommendation Tests**:
   - `CompanyRecommendationServiceTest`: **8 passed, 0 failed, 0 skipped**.
   - Tests verified: Admin restriction, global feature flags, user category exclusions, 8-dimension scoring, 0-job discovery handling, dismissal suppression, block exclusions, and graceful handling of missing metadata.

2. **Controller Tests**:
   - `RecommendationFeedControllerTest`: **6 passed, 0 failed, 0 skipped**.
   - Verified endpoint integration, query parameter binding, and response envelope.

3. **Frontend JavaScript Tests**:
   - `network-discovery-recommendations.test.mjs`: **5 passed, 0 failed, 0 skipped**.
   - Verified client parameter serialization, candidate filtering, and ProfileCard badge/highlight rendering.

4. **Full Recommendation Engine Regression Suite**:
   - Command: `.\mvnw.cmd test -Dtest="com.hyrrapp.modules.recommendation.**.*Test"`
   - Result: **Tests run: 233, Failures: 0, Errors: 0, Skipped: 0. BUILD SUCCESS.**

---

## 10. Deployment & Migration Requirements

* **Database Migrations**: No schema modifications required. Leverages existing PostgreSQL tables (`companies`, `job_postings`, `user_job_preferences`, `user_profiles`, `user_skills`, `recommendation_feedbacks`, `blocks`, `follows`).
* **Redis Deployment**: Uses standard Redis key patterns with TTL; no special Redis modules required.
* **Backward Compatibility**: Fully preserves all previous Module 01–12 API contracts.
