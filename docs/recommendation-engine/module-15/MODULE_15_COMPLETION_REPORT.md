# MODULE 15: SKILLS GAP, CAREER GROWTH & LEARNING RECOMMENDATION ENGINE
## Architectural Completion & Verification Report

**Module**: Module 15 — Skills Gap, Career Growth & Learning Recommendation Engine  
**Owning Phase**: Phase 2 — Discovery & Recommendation Engines  
**Status**: **COMPLETE & VERIFIED (100%)**  
**Date**: October 17, 2026  
**Next Module**: **Module 16 — Candidate-to-Job Matching Engine**  

---

## 1. Executive Summary

Module 15 of the HirrApp Recommendation Engine implements a production-grade **Skills Gap, Career Growth & Learning Recommendation Engine**. The engine bridges a job seeker's current profile, skills, verified assessments, and career goals with live job market requirements across active hiring postings in HirrApp.

The engine delivers transparent, explainable answers to five fundamental career questions:
1. **What skills do I currently have?** Built from canonical `user_skills` (distinguishing declared vs. verified status and proficiency levels).
2. **What skills are required for my target job or career?** Dynamically extracted from active job postings matching the candidate's chosen career track.
3. **Which important skills am I missing?** Categorized into `STRONG_MATCH`, `PARTIAL_MATCH`, `RELATED_MATCH`, `MISSING_SKILL`, and `OPTIONAL_SKILL`.
4. **Which skills should I prioritize learning?** Ranked into `CRITICAL`, `HIGH`, `MEDIUM`, and `LOW` priorities driven by actual employer demand percentages.
5. **What career-development opportunities can help me close those gaps?** Real-world, milestone-driven technical learning objectives and portfolio milestones without fabricating third-party course URLs, accreditations, or fake completion hours.

---

## 2. Architecture & Components Reused

To maintain architectural integrity and prevent parallel taxonomies:
* **Canonical Entities Reused**:
  - `User`, `UserProfile`: `com.hyrrapp.modules.user.entity` / `com.hyrrapp.modules.auth.entity`
  - `UserSkill`, `Skill`: `com.hyrrapp.modules.user.entity`
  - `UserExperience`: `com.hyrrapp.modules.user.entity`
  - `UserJobPreference`, `UserCareerGoal`: `com.hyrrapp.modules.user.entity`
  - `JobPosting`: `com.hyrrapp.modules.superadmin.entity`
  - `UserRecommendationPreference`, `RecommendationConfig`: `com.hyrrapp.modules.recommendation.entity`
* **Security & Governance**:
  - `RecommendationSecurityValidator`: Enforces candidate eligibility, bars admin/super-admin callers, and ensures tenant/user isolation.
* **Performance & Infrastructure**:
  - `CacheService`, `RedisKeyService`: Redis-backed response caching with isolated keys.
  - `CacheInvalidationService`: Automatically flushes user-specific analysis caches on skill or objective updates.

---

## 3. Database & Schema Enhancements

* **Migration Script**: `src/main/resources/db/manual/V52_1__user_learning_objectives.sql`
* **Table Created**: `user_learning_objectives`
  - `id`: BIGSERIAL PRIMARY KEY
  - `user_id`: BIGINT NOT NULL (FK to `users.id`)
  - `skill_id`: BIGINT NULL (FK to `skills.id`)
  - `skill_name`: VARCHAR(150) NOT NULL
  - `target_role`: VARCHAR(150) NOT NULL
  - `status`: VARCHAR(50) NOT NULL (`RECOMMENDED`, `PLANNED`, `IN_PROGRESS`, `COMPLETED`, `DISMISSED`)
  - `priority`: VARCHAR(30) NOT NULL (`CRITICAL`, `HIGH`, `MEDIUM`, `LOW`)
  - `notes`: TEXT NULL
  - `target_completion_date`: DATE NULL
  - `completed_at`: TIMESTAMP NULL
  - `created_at`, `updated_at`: TIMESTAMP NOT NULL
* **Constraints & Indexes**:
  - `uk_user_learning_objectives_user_skill_role`: Unique constraint on `(user_id, skill_name, target_role)` preventing duplicate goals.
  - `idx_ulo_user_status`: Index on `(user_id, status)` for rapid dashboard queries.
  - `idx_ulo_user_role`: Index on `(user_id, target_role)`.

---

## 4. Skills Gap & Career Readiness Scoring Model

### A. 5-State Gap Classification
1. **`STRONG_MATCH`**: Candidate has `VERIFIED` status, `EVIDENCE_SUPPORTED` credentials, or declared proficiency >= `INTERMEDIATE`.
2. **`PARTIAL_MATCH`**: Candidate lists foundational competency (`BEGINNER`) without verification evidence.
3. **`RELATED_MATCH`**: Candidate does not possess the specific skill directly, but has strong foundational complementary skills (e.g., Java for Spring Boot, Docker for Kubernetes, React for Next.js).
4. **`MISSING_SKILL`**: The skill is a mandatory core requirement (appearing in >= 35% of relevant job postings) with no qualifying evidence.
5. **`OPTIONAL_SKILL`**: The skill is a complementary or preferred capability with low direct frequency.

### B. 5-Dimension Career Readiness Score (0.0 to 100.0%)
| Dimension | Maximum Weight | Calculation Formula |
|:---|:---:|:---|
| **Required Skills Coverage** | 50% | `(matchedRequired + 0.5 * partialRequired + 0.4 * relatedRequired) / totalRequired * 50.0` |
| **Preferred Skills Coverage** | 15% | `(matchedPreferred + 0.5 * partialPreferred) / totalPreferred * 15.0` |
| **Experience Alignment** | 15% | Evaluates verified work history tenure against role seniority requirements (5+ yrs: 100%, 3-5 yrs: 85%, 1-3 yrs: 70%, <1 yr: 50%) * 15.0 |
| **Career Goal Alignment** | 10% | Matches target role against candidate's declared target titles in `UserJobPreference` and `UserCareerGoal` |
| **Verified Proficiency Evidence**| 10% | Ratio of assessment-verified skills to total evaluated competencies * 10.0 |

* **Readiness Levels**:
  - `READY_FOR_TARGET_ROLE`: Composite score >= 80.0%
  - `MODERATELY_PREPARED`: Composite score >= 60.0%
  - `DEVELOPING_SKILLS`: Composite score < 60.0%
  - `INSUFFICIENT_DATA`: Returned when no active postings or profile data exists.

---

## 5. REST APIs Implemented

All endpoints require authentication (`@PreAuthorize("isAuthenticated()")`), resolve the user strictly from `UserPrincipal`, and return standard `ApiResponse<T>`:

| Method | Endpoint | Description |
|:---|:---|:---|
| `GET` | `/api/v1/recommendations/skills/gap` | Comprehensive skills gap analysis and career readiness score for a target role. |
| `GET` | `/api/v1/recommendations/skills/recommendations` | Prioritized skill recommendations with actionable learning paths. |
| `GET` | `/api/v1/recommendations/skills/objectives` | List current user's active and completed learning objectives. |
| `POST` | `/api/v1/recommendations/skills/objectives` | Create a new learning objective with priority, status, and target date. |
| `PUT` | `/api/v1/recommendations/skills/objectives/{id}` | Update progress, status transition (`PLANNED` -> `IN_PROGRESS` -> `COMPLETED`), or notes. |
| `DELETE` | `/api/v1/recommendations/skills/objectives/{id}` | Remove a learning objective. |
| `GET` | `/api/v1/recommendations/skills/progress` | Summary statistics (total, completed, in-progress, completion rate). |
| `GET` | `/api/v1/recommendations/feed/skills` | Paginated skill recommendation feed for candidate discovery surfaces. |

---

## 6. Frontend UI Implementation

A complete Vanilla JavaScript UI was designed and integrated at `/app/user/career-growth/`:
* `career-growth.html`: Accessible, responsive layout with 6 main sections.
* `career-growth.css`: Modern visual aesthetics with CSS variables, dark/light compatibility, progress tracks, and priority badges.
* `career-growth.js`: Modular UI controller managing target role switching, dimension score bar animation, interactive skill gap table, and modal objective creation.
* `career-growth.api.js`: Thin, robust API client using standard fetch with auth tokens and centralized error handling.
* `skills.html`: Integrated banner and navigation item linking from User Profile Skills directly to Career Growth.

---

## 7. Verification & Test Results

### A. Java Unit, Service & Controller Tests
* `SkillGapRecommendationServiceTest`: 9/9 tests passed.
  - Role resolution, feature flag checks, user preference opt-out.
  - Multi-job market aggregation, gap status classification (`STRONG`, `PARTIAL`, `RELATED`, `MISSING`).
  - Readiness score computation, dimension breakdown, complementary skill detection.
  - Learning objective CRUD, state transitions, ownership validation, and cross-user rejection.
* `SkillGapRecommendationControllerTest`: 4/4 tests passed.
  - Standalone MVC verification for `/gap`, `/recommendations`, `/objectives`, and `/progress`.
* `RecommendationFeedControllerTest`: 8/8 tests passed.
  - Feed endpoint `/api/v1/recommendations/feed/skills` with pagination bounds.

### B. JavaScript Unit & Contract Tests
* `career-growth-recommendations.test.mjs`: 5/5 tests passed.
  - API method contract verification, URL encoding, query string serialization.
  - Payload integrity on objective creation and update.
  - Error state propagation and token inclusion.

### C. Full Regression Test Suites
* **Java Recommendation Engine Suite (`com.hyrrapp.modules.recommendation.**.*Test`)**:
  - **Tests run**: **257**
  - **Failures**: **0**
  - **Errors**: **0**
  - **Skipped**: **0**
  - **Result**: **BUILD SUCCESS**
* **JavaScript Test Suite (`node --test src/test/javascript/*.test.mjs`)**:
  - **Tests run**: **159**
  - **Failures**: **0**
  - **Pass**: **159**
  - **Result**: **ALL TESTS PASSED**

---

## 8. Verified Roadmap Alignment

* **Current Module**: Module 15 — Skills Gap, Career Growth & Learning Recommendation Engine (COMPLETE).
* **Next Authoritative Module**: **Module 16 — Candidate-to-Job Matching Engine** (Scoring, ranking, and matchmaking candidates to active recruiter job postings).
