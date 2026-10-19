# HIRRAPP — RECOMMENDATION ENGINE
## MODULE 03: RECOMMENDATION DATA PERSISTENCE, SCHEMA & REPOSITORIES
### DOCUMENT 01: PERSISTENCE ARCHITECTURE SPECIFICATION

---

## 1. Executive Summary

Module 03 establishes the production-grade persistence foundation for the HirrApp Recommendation Engine. Building upon the domain contracts formalized in Module 02, this module implements persistent models, Spring Data JPA repositories, atomic service operations, user ownership constraints, cache invalidation coordination, and PostgreSQL schema definitions for recommendation feedback, impressions, and saved jobs.

The persistence infrastructure is housed under:
```
com.hyrrapp.modules.recommendation
├── entity
│   ├── RecommendationFeedback.java
│   ├── RecommendationImpression.java
│   └── UserSavedJob.java
├── repository
│   ├── RecommendationFeedbackRepository.java
│   ├── RecommendationImpressionRepository.java
│   └── UserSavedJobRepository.java
└── service
    ├── RecommendationPersistenceService.java
    └── impl
        └── RecommendationPersistenceServiceImpl.java
```

---

## 2. Architectural Boundaries & Component Separation

```mermaid
graph TD
    Client["Client / API Layer"] --> Service["RecommendationPersistenceService"]
    Service --> Security["Security Context Validation<br/>(Excludes ADMIN / SUPER_ADMIN)"]
    Service --> RecFB["RecommendationFeedbackRepository"]
    Service --> RecImp["RecommendationImpressionRepository"]
    Service --> SavedJob["UserSavedJobRepository"]
    Service --> JobRepo["JobPostingRepository"]
    Service --> CacheInv["CacheInvalidationService (Redis)"]

    RecFB --> PG_FB[("recommendation_feedback")]
    RecImp --> PG_IMP[("recommendation_impressions")]
    SavedJob --> PG_SJ[("user_saved_jobs")]
    JobRepo --> PG_JP[("job_postings")]
```

1. **Entity Encapsulation:** Entities (`RecommendationFeedback`, `RecommendationImpression`, `UserSavedJob`) are never returned directly to external HTTP controllers. The contract layer (Module 02 DTOs) remains the only boundary exposed externally.
2. **Current State vs. Interaction Log:**
   - `recommendation_feedback` maintains the user's active, current state per recommendation target with upsert semantics.
   - `recommendation_impressions` maintains an append-only timeline of recommendation delivery and render events.
   - `user_saved_jobs` provides dedicated bookmark relationship management between users and job postings.
3. **Database Integration Source of Truth:** Aligned with `spring.jpa.hibernate.ddl-auto: validate` and `spring.sql.init.schema-locations: classpath:schema.sql` (using separator `^^^`), alongside the versioned migration `V45_1__recommendation_persistence_and_feedback.sql`.

---

## 3. Entity Specifications

### A. `RecommendationFeedback`
- **Table:** `recommendation_feedback`
- **Key Invariant:** A user can have exactly one active feedback state per recommendation category and target:
  `UNIQUE (user_id, category, target_id)`
- **Key Columns:**
  - `id`: `BIGSERIAL PRIMARY KEY`
  - `user_id`: `BIGINT NOT NULL`
  - `category`: `VARCHAR(50) NOT NULL` (`RecommendationCategory`)
  - `target_id`: `BIGINT NOT NULL`
  - `feedback_type`: `VARCHAR(50) NOT NULL` (`FeedbackType`)
  - `reason`: `VARCHAR(500)`
  - `tracking_id`: `VARCHAR(100)`
  - `company_id`: `BIGINT` (optional tenant context)
  - `created_at`: `TIMESTAMP NOT NULL`
  - `updated_at`: `TIMESTAMP NOT NULL`

### B. `RecommendationImpression`
- **Table:** `recommendation_impressions`
- **Key Invariant:** Append-only timeline of impressions; multiple impressions per target are valid as users paginate or revisit surfaces.
- **Key Columns:**
  - `id`: `BIGSERIAL PRIMARY KEY`
  - `user_id`: `BIGINT NOT NULL`
  - `category`: `VARCHAR(50) NOT NULL`
  - `target_id`: `BIGINT NOT NULL`
  - `tracking_id`: `VARCHAR(100)`
  - `source_placement`: `VARCHAR(100)`
  - `created_at`: `TIMESTAMP NOT NULL`

### C. `UserSavedJob`
- **Table:** `user_saved_jobs`
- **Key Invariant:** Idempotent bookmarking relationship:
  `UNIQUE (user_id, job_id)`
- **Key Columns:**
  - `id`: `BIGSERIAL PRIMARY KEY`
  - `user_id`: `BIGINT NOT NULL`
  - `job_id`: `BIGINT NOT NULL`
  - `created_at`: `TIMESTAMP NOT NULL`

---

## 4. Repository Responsibilities & Index Strategy

All repositories extend Spring Data `JpaRepository<T, Long>` and enforce bounded pagination via `Pageable`:
1. **`RecommendationFeedbackRepository`**:
   - Fast state lookup: `findByUserIdAndCategoryAndTargetId(userId, category, targetId)` (backed by unique index `uk_rec_feedback_user_cat_target`).
   - Paginated user history: `findByUserIdAndCategory(userId, category, pageable)` (backed by `idx_rec_feedback_user_created`).
   - Target metrics: `countByTargetIdAndCategoryAndFeedbackType(...)` (backed by composite index `idx_rec_feedback_target_cat`).
2. **`RecommendationImpressionRepository`**:
   - Recent impression analysis: `findRecentTargetIds(userId, category, since)` to suppress repeatedly rendered recommendations.
   - User timeline pagination: `findByUserId(userId, pageable)` (backed by `idx_rec_impressions_user_created`).
3. **`UserSavedJobRepository`**:
   - Bookmark verification: `existsByUserIdAndJobId(userId, jobId)` (backed by unique index `uk_user_saved_jobs`).
   - Saved job ID retrieval: `findJobIdsByUserId(userId)` for feed annotation.

---

## 5. Service Transaction Boundaries & Invalidation Coordination

`RecommendationPersistenceServiceImpl` orchestrates state mutations inside focused `@Transactional` blocks:
- **Feedback & Save Synchronization:** When feedback is recorded with `feedbackType == SAVE` for category `JOBS`, `saveJobInternal` is atomically executed within the same transaction.
- **Counter Maintenance:** Saving a job increments `job_postings.saved_count`; unsaving decrements it safely.
- **Cache Invalidation:** Calls `cacheInvalidationService.invalidateUserDashboard(userId)` upon bookmark creation or deletion, ensuring job seeker dashboards reflect real-time counts.
- **Strict Role Boundaries:** Checks that `principal.getRole()` is neither `ADMIN` nor `SUPER_ADMIN`.
