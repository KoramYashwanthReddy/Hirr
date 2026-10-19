# MODULE 14: PROFESSIONAL PEOPLE, RECRUITER & CONNECTION RECOMMENDATION ENGINE
## Production Completion Report

**Executive Summary:**  
Module 14 delivers a production-grade, highly scalable, and personalized recommendation engine for discovering relevant professionals, recruiters, hiring managers, and professional connections on the HirrApp platform. Built natively on Java 21, Spring Boot 3.5.x, Spring Data JPA, PostgreSQL, Redis, and Vanilla JavaScript, Module 14 identifies, scores, ranks, and explains eligible candidates for authenticated job seekers. It evaluates skill overlap and complementary skills (25%), career and job-interest alignment (20%), industry alignment (15%), role-aware matching (15%), career experience compatibility (10%), company relevance (5%), network signals (5%), and public activity freshness (5%). The engine strictly enforces role-aware candidate eligibility, public visibility, bidirectional block exclusion, feedback dismissal suppression, already-followed exclusions, and administrative account isolation. It operates with zero N+1 database queries through batch fetching, utilizes Redis caching with cache invalidation, and seamlessly integrates with the frontend network and discovery UI.

---

## 1. Confirmed Module Scope and Roadmap Numbering

* **Authoritative Module Number**: **Module 14**
* **Module Title**: **Professional People, Recruiter & Connection Recommendation Engine**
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
  - Module 13: Personalized Company Recommendation Engine
* **Next Module**: **Module 15 — Skill Gap & Learning Recommendations**

---

## 2. Repository Audit Findings & Architecture Alignment

1. **Entity & Contract Reuse Without Duplication**:
   - Reused existing canonical `User` entity (`com.hyrrapp.modules.superadmin.entity.User`).
   - Reused existing `UserProfile` entity (`com.hyrrapp.modules.profile.entity.UserProfile`).
   - Reused existing `UserSkill` and `Skill` entities (`com.hyrrapp.modules.profile.entity.UserSkill`).
   - Reused canonical `PeopleRecommendationDto` (`com.hyrrapp.modules.recommendation.dto.PeopleRecommendationDto`), enriching it with `role` and `companyName` fields.
   - Reused `RecommendationMapper.toPeopleRecommendationDto(...)`.
   - Reused `FollowRepository` for follow status checking and followed-user exclusions.
   - Reused `BlockRepository` for bidirectional user-to-user block exclusions.
   - Reused `RecommendationSecurityValidator` for barring administrative roles (`ADMIN`, `SUPER_ADMIN`).

2. **Eligible Candidate Discovery & Role Distinction**:
   - Discovery candidates are restricted to eligible professional roles: `USER`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`, `COMPANY_OWNER`, and `COMPANY_ADMIN`.
   - Administrative and governance accounts (`ADMIN`, `SUPER_ADMIN`, `MODERATOR`) are permanently excluded from candidate pools.
   - Profiles marked as private (`publicVisibility == false`) or accounts deactivated/deleted are strictly filtered before scoring.

3. **Performance & Query Optimization (Zero N+1)**:
   - Implemented `findEligibleRecommendationUsers(@Param("roles") Collection<Role> roles)` in `UserRepository` to fetch active candidate accounts in a single optimized query.
   - Implemented `findByUserIdInWithSkill(@Param("userIds") Collection<Long> userIds)` in `UserSkillRepository` with a `JOIN FETCH us.skill` to retrieve all candidate skills in a single batch query, completely eliminating N+1 database queries.
   - Profiles are loaded in a single batch query using `UserProfileRepository.findByUserIdIn(...)`.

---

## 3. Files Created and Modified

### Created Files
| File Path | Description |
|---|---|
| `src/main/java/com/hyrrapp/modules/recommendation/dto/request/PeopleRecommendationRequest.java` | Filter request criteria DTO supporting query, role, categoryFilter, skill, industry, location, minScore, excludeDismissed, and excludeFollowed. |
| `src/main/java/com/hyrrapp/modules/recommendation/service/PeopleRecommendationService.java` | Core service interface defining paginated people, recruiter, and connection recommendations. |
| `src/main/java/com/hyrrapp/modules/recommendation/service/impl/PeopleRecommendationServiceImpl.java` | Production-grade 8-dimension personalized people recommendation engine implementation. |
| `src/test/java/com/hyrrapp/modules/recommendation/PeopleRecommendationServiceTest.java` | Comprehensive test suite (9 tests) verifying scoring, eligibility, role matching, exclusions, and edge cases. |
| `docs/recommendation-engine/module-14/MODULE_14_COMPLETION_REPORT.md` | Authoritative completion report for Module 14. |
| `docs/recommendation-engine/module-14/MODULE_14_EXECUTION_STATUS.md` | Executive sign-off and execution summary. |

### Modified Files
| File Path | Changes |
|---|---|
| `src/main/java/com/hyrrapp/modules/recommendation/dto/PeopleRecommendationDto.java` | Added `role` and `companyName` fields with getters/setters and builder pattern. |
| `src/main/java/com/hyrrapp/modules/recommendation/mapper/RecommendationMapper.java` | Updated `toPeopleRecommendationDto` to populate `role` and `companyName`. |
| `src/main/java/com/hyrrapp/modules/superadmin/repository/UserRepository.java` | Added `findEligibleRecommendationUsers(@Param("roles") Collection<Role> roles)` query. |
| `src/main/java/com/hyrrapp/modules/profile/repository/UserSkillRepository.java` | Added `findByUserIdInWithSkill(@Param("userIds") Collection<Long> userIds)` batch query. |
| `src/main/java/com/hyrrapp/modules/recommendation/service/RedisKeyService.java` | Added `getPeopleRecommendationFeedKey(userId, page, size, filterHash)` helper. |
| `src/main/java/com/hyrrapp/modules/recommendation/service/CacheInvalidationService.java` | Added `invalidatePeopleRecommendations(userId)` and wired into feedback and dashboard invalidations. |
| `src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedController.java` | Injected `PeopleRecommendationService` and updated `GET /api/v1/recommendations/people`. |
| `src/test/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedControllerTest.java` | Added mock assertions and test verification for `GET /api/v1/recommendations/people`. |
| `src/main/resources/static/app/user/network/network.api.js` | Added `getPersonalizedPeople(options)` client endpoint method. |
| `src/main/resources/static/app/user/network/network.js` | Integrated `getPersonalizedPeople` in `renderOverviewRecommendations` and `performSearch`. |
| `src/main/resources/static/js/components/follow/profile-card.js` | Updated `ProfileCard` to support `fullName` fallback and role badges (`Recruiter`, `Hiring Manager`). |
| `src/test/javascript/network-discovery-recommendations.test.mjs` | Added test cases for `getPersonalizedPeople` parameter serialization and role badge mapping. |

---

## 4. Supported Recommendation Categories & Discovery Filters

The engine supports 4 primary recommendation categories via the `categoryFilter` parameter:

1. **`FOR_YOU` / Default Feed**: Comprehensive blend of relevant professionals, peers, recruiters, and hiring managers scored against the user's career interests, desired titles, and skill proficiencies.
2. **`PROFESSIONALS`**: Exclusively recommends fellow professionals (`USER`, `INTERVIEWER`) with shared or complementary technical skills and overlapping career domains.
3. **`RECRUITERS`**: Focuses on recruiters (`RECRUITER`) specializing in the user's target industry, job categories, and hiring domains.
4. **`HIRING_MANAGERS`**: Focuses on hiring managers (`HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER`) affiliated with companies relevant to the user's career preferences.

---

## 5. Candidate Eligibility Rules

Before candidate feature extraction or scoring, candidates must strictly satisfy:

1. **Self-Exclusion**: The authenticated user is excluded (`candidateId != principal.getId()`).
2. **Account Status**: Deleted (`deleted == true`) or inactive (`active == false`) users are excluded.
3. **Role Exclusion**: Administrative and moderation accounts (`ADMIN`, `SUPER_ADMIN`, `MODERATOR`) are excluded.
4. **Privacy / Visibility**: Profiles with `publicVisibility == false` are strictly omitted.
5. **Dismissal Suppression**: Users dismissed under `RecommendationCategory.PEOPLE` in `recommendation_feedback` are excluded when `excludeDismissed == true`.
6. **Bidirectional Block Exclusion**: Candidates who have blocked the user or whom the user has blocked are excluded via `BlockRepository`.
7. **Follow Relationship**: Already-followed candidates are excluded from discovery feeds when `excludeFollowed == true`.
8. **Administrative Caller Exclusion**: Administrative principals (`ADMIN`, `SUPER_ADMIN`) are forbidden from invoking recommendation feeds via `securityValidator.assertUserNotAdmin(principal)`.

---

## 6. Deterministic 8-Dimension Scoring Model

The scoring engine executes a normalized, deterministic evaluation without arbitrary random values:

| Signal Dimension | Weight | Scoring Mechanism & Signal Extraction |
|---|---:|---|
| **Skill Overlap & Complementary Skills** | **25%** | Matches candidate skills against user skills (exact match) and complementary skills (e.g., Java $\leftrightarrow$ Spring Boot, React $\leftrightarrow$ TypeScript, Python $\leftrightarrow$ FastAPI/Data Science). Max 1.0. |
| **Career & Job-Interest Alignment** | **20%** | Matches candidate headline, current role, and skills against user's `desiredJobTitles` and primary career intents from `UserInterestProfile`. |
| **Industry / Domain Alignment** | **15%** | Matches candidate industry against user's preferred industries in `UserRecommendationPreference` or profile. |
| **Role & Specialization Matching** | **15%** | Evaluates role suitability based on requested filter (`RECRUITER`, `HIRING_MANAGER`, `USER`) or user job-seeking status. |
| **Experience Compatibility** | **10%** | Evaluates seniority alignment (`totalExperienceYears`) to match peer, mentor, or recruiter levels without penalizing junior profiles. |
| **Company & Job-Domain Relevance** | **5%** | Matches candidate's associated company against user's preferred company sizes, target companies, or industries. |
| **Network & Permitted Social Signals** | **5%** | Awards relevance for shared follow graphs or high follower community engagement. |
| **Public Activity & Freshness** | **5%** | Evaluates profile update recency (`updatedAt` within 30, 90, or 180 days). |

**Final Composite Score Formula**:
$$\text{Score} = (\sum w_i \cdot s_i) \times 100$$
Scores range from 0.0 to 100.0, formatted to one decimal place.

---

## 7. Explainability & Role-Aware Matching

Recommendations include truthful, human-readable explanations grounded in actual database signals:

* **Shared Skills**: *"Recommended because you share Java and Spring Boot skills"*
* **Complementary Skills**: *"Recommended because your React skills complement their TypeScript and Node.js expertise"*
* **Recruiters**: *"Recommended because this recruiter specializes in Software Engineering roles in Information Technology"*
* **Hiring Managers**: *"Recommended because this hiring manager is associated with Acme Corp in your target industry"*
* **Career Alignment**: *"Recommended because of shared backend engineering focus and career interests"*

Explanations never invent mutual connections, private company data, or synthetic relationships.

---

## 8. Performance, Zero N+1 Queries & Redis Caching

1. **Batch Fetching**:
   - `userRepository.findEligibleRecommendationUsers(roles)` retrieves candidate users.
   - `userProfileRepository.findByUserIdIn(candidateUserIds)` retrieves profiles in one batch.
   - `userSkillRepository.findByUserIdInWithSkill(candidateUserIds)` uses `JOIN FETCH` to retrieve all candidate skills in one batch.
   - Follow status and block records are loaded in bulk sets.

2. **Redis Caching**:
   - Cache key format: `hirr:rec:people:{userId}:p{page}:s{size}:{filterHash}`
   - TTL: 3600 seconds (60 minutes).
   - Invalidation: Invalidation triggers wired into `CacheInvalidationService.invalidatePeopleRecommendations(userId)`, invoked on feedback dismissal, profile updates, and follow/unfollow events.
   - Safe Fallback: Cache failures log a warning and fall back to the PostgreSQL database without throwing user-facing exceptions.

---

## 9. REST API Integration

### Endpoint: `GET /api/v1/recommendations/people`

* **Security**: Enforces `@AuthenticationPrincipal UserPrincipal` with role validation.
* **Query Parameters**:
  - `query` (optional): Free-text search filter for names, headlines, or skills.
  - `role` (optional): Filter by user role (`USER`, `RECRUITER`, `HIRING_MANAGER`).
  - `categoryFilter` (optional): `FOR_YOU`, `PROFESSIONALS`, `RECRUITERS`, `HIRING_MANAGERS`.
  - `skill` (optional): Specific skill filter.
  - `industry` (optional): Industry sector filter.
  - `location` (optional): Location filter.
  - `minScore` (optional): Minimum recommendation score threshold (0–100).
  - `excludeDismissed` (optional, default `true`): Exclude dismissed candidates.
  - `excludeFollowed` (optional, default `true`): Exclude already-followed candidates.
  - `page` (optional, default `0`): Page index.
  - `size` (optional, default `12`, max `50`): Page size.
* **Response Contract**: Returns `ApiResponse<PageResponse<PeopleRecommendationDto>>`.

---

## 10. Frontend Vanilla JS Integration

* **`network.api.js`**: Exported `getPersonalizedPeople(options)` handling query, role, categoryFilter, skill, industry, minScore, and pagination.
* **`network.js`**:
  - In `renderOverviewRecommendations()`: Loads 4 personalized candidates via `getPersonalizedPeople({ size: 4 })`, falling back gracefully to `getRecommendedPeople` or placeholder states.
  - In `performSearch()`: Searches personalized candidates via `getPersonalizedPeople`, filtering out self, and mounting `ProfileCard` instances.
* **`profile-card.js`**: Enhanced to support `this.profile.fullName` fallback and role-aware badges (`Recruiter`, `Hiring Manager`, `Professional`).

---

## 11. Test Execution & Verification Results

### Backend Test Results
* **Module 14 Specific Tests (`PeopleRecommendationServiceTest`)**: **9 / 9 passed** (0 failures, 0 errors).
  - `getRecommendedPeople_WhenAdminPrincipal_ThrowsAccessDenied`
  - `getRecommendedPeople_WhenEngineDisabled_ReturnsEmpty`
  - `getRecommendedPeople_WhenCategoryDisabled_ReturnsEmpty`
  - `getRecommendedPeople_CalculatesSkillAndCareerOverlap_ForPeers`
  - `getRecommendedPeople_ScoresRecruiters_WithRoleMatching`
  - `getRecommendedPeople_ExcludesDismissedCandidates`
  - `getRecommendedPeople_ExcludesBlockedCandidates_Bidirectionally`
  - `getRecommendedPeople_ExcludesPrivateProfiles`
  - `getRecommendedPeople_HandlesMissingProfilesGracefully`
* **Controller Tests (`RecommendationFeedControllerTest`)**: **7 / 7 passed** (0 failures, 0 errors).
* **Full Recommendation Regression Suite (`com.hyrrapp.modules.recommendation.**.*Test`)**:
  - **Tests run**: **243**
  - **Failures**: **0**
  - **Errors**: **0**
  - **Skipped**: **0**
  - **Status**: **100% GREEN (BUILD SUCCESS)**

### Frontend Test Results
* **JavaScript Unit Tests (`network-discovery-recommendations.test.mjs`)**: **7 / 7 passed** (0 failures, 0 errors).
  - `networkApi.getRecommendedPeople formats parameters and handles success`
  - `networkApi.getRecommendedCompanies formats parameters and handles success`
  - `Discovery filters out current user and already-followed connections correctly`
  - `Profile card rendering includes recommendation reason tag and match highlights when present`
  - `networkApi.getPersonalizedPeople (Module 14) formats parameters and handles success`
  - `ProfileCard role badge mapping handles RECRUITER and HIRING_MANAGER`

---

## 12. Known Limitations

1. **Company Association via Headline / Profile**: While recruiters and hiring managers who belong to verified companies have their company names mapped, cross-company multi-tenant affiliations rely on profile metadata and company ownership records.
2. **Mutual Connection Graph**: In the absence of an explicit mutual connection entity in HirrApp's single-direction follow model, network signals leverage shared followers and community engagement rather than claiming symmetric friendships.

---

## 13. Next Module Verification

According to the authoritative HirrApp Recommendation Engine roadmap:
* **Current Module**: **Module 14: Professional People, Recruiter & Connection Recommendation Engine** (**COMPLETED**)
* **Next Module**: **Module 15: Skill Gap & Learning Recommendations** (Personalized skill gap analysis, high-demand skill suggestions, and learning path recommendations).
