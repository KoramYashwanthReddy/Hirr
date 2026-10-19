# HIRRAPP — RECOMMENDATION ENGINE
## MODULE 03: RECOMMENDATION DATA PERSISTENCE, SCHEMA & REPOSITORIES
### DOCUMENT 03: FEEDBACK & IMPRESSION LIFECYCLE SPECIFICATION

---

## 1. Overview

Recommendation systems require distinct persistence strategies for:
1. **Impressions:** High-frequency, append-only logs recording the exposure of items to users.
2. **Feedback:** Low-to-moderate frequency state signals recording explicit user decisions (e.g. Save, Relevant, Dismiss, Not Interested).
3. **Bookmarks (Saved Jobs):** Long-lived personal portfolio items.

---

## 2. Recommendation Impression Lifecycle

```mermaid
sequenceDiagram
    participant UI as Frontend Workspace
    participant RecApi as Recommendation Endpoint
    participant Persist as RecommendationPersistenceService
    participant Repo as RecommendationImpressionRepository
    participant DB as PostgreSQL

    UI->>RecApi: Request recommendation feed
    RecApi->>Persist: recordBulkImpressions(userId, category, targetIds, trackingPrefix, placement)
    Persist->>Repo: saveAll(impressions)
    Repo->>DB: INSERT INTO recommendation_impressions (...)
    RecApi-->>UI: Return PageResponse<JobRecommendationDto>
```

### A. Definition of an Impression
An impression is recorded when the recommendation engine serves a page of recommendations to an authenticated user.
- **Bulk Efficiency:** Recorded via `recordBulkImpressions()` using a single `saveAll()` batch rather than individual round-trips.
- **Tracking ID:** Each impression payload carries a tracking identifier (UUID or prefix-indexed string) passed to the frontend for click correlation.
- **Deduplication / Idempotency:** The table permits multiple impressions per item across sessions, but duplicate submissions within the same batch or network retry are de-duplicated via client-provided tracking IDs.

---

## 3. Recommendation Feedback Lifecycle

```mermaid
stateDiagram-v2
    [*] --> Recommended: Served in Feed
    Recommended --> Relevant: Click 'Like' / Mark Relevant
    Recommended --> Dismissed: Click 'Dismiss'
    Recommended --> NotInterested: Click 'Not Interested'
    Recommended --> Saved: Click 'Save'
    Recommended --> Applied: Submit Application

    Dismissed --> Relevant: Undo / Change Mind (Upsert)
    NotInterested --> Relevant: Explicit Preference Shift
    Saved --> [*]: Unsaved / Removed
```

### A. Feedback Upsert Semantics
- **Unique Constraint:** `(user_id, category, target_id)` in `recommendation_feedback`.
- **Behavior on Duplicate:** When a user submits feedback on an already-evaluated target:
  - Updates `feedback_type` to the new value.
  - Updates `reason` and `tracking_id`.
  - Sets `updated_at = LocalDateTime.now()`.
  - Avoids throwing SQL unique violation errors or creating fragmented duplicate rows.

### B. Special Feedback Actions
- **`SAVE` on `JOBS` Category:**
  - In addition to persisting `feedback_type = SAVE`, atomically creates an entry in `user_saved_jobs`.
  - Increments `job_postings.saved_count`.
  - Invalidates user dashboard cache via `CacheInvalidationService`.
- **`DISMISS` & `NOT_INTERESTED`:**
  - Persisted in `recommendation_feedback`.
  - Future recommendation ranking queries (Phase 5) use `findTargetIdsByUserIdAndCategoryAndFeedbackType()` to filter out dismissed targets.

---

## 4. Retention & Cleanup Strategy

1. **`recommendation_feedback`:** Retained indefinitely as user profile preferences and long-term ML training signals.
2. **`user_saved_jobs`:** Retained until explicitly unsaved by the user or when the underlying job is archived/deleted.
3. **`recommendation_impressions`:**
   - Operational query window: active scoring requires only the last 30–90 days of impression data to detect repeated suggestions.
   - Future background retention job (Phase 8) will partition or purge impressions older than 180 days.
