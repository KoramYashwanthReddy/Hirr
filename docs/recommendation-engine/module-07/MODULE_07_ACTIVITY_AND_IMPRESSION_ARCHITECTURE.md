# HIRRAPP — RECOMMENDATION ENGINE
# MODULE 07: USER ACTIVITY, INTERACTION & IMPRESSION TRACKING ARCHITECTURE

## 1. Executive Summary & Architectural Distinction

Module 07 establishes the behavioral signal foundation for the HirrApp Recommendation Engine.
A critical architectural principle of Module 07 is that recommendation events **must never be treated as interchangeable**:

```
┌───────────────────────────────┐
│ 1. RECOMMENDATION GENERATED   │  Server algorithmic pipeline scores candidates
│    (recommendation_history)   │  and persists historical snapshots with tracking tokens.
└──────────────┬────────────────┘
               │
               ▼
┌───────────────────────────────┐
│ 2. RECOMMENDATION RETURNED    │  Item is serialized into an API response payload
│    (Feed API Response)        │  (e.g., /api/v1/recommendations/jobs).
└──────────────┬────────────────┘
               │
               ▼
┌───────────────────────────────┐
│ 3. RECOMMENDATION IMPRESSION  │  Client renders card and IntersectionObserver confirms
│    (recommendation_impressions│  true viewport visibility (≥50% visible, debounced).
└──────────────┬────────────────┘
               │
               ▼
┌───────────────────────────────┐
│ 4. USER INTERACTION           │  User engages with card (click, modal view,
│    (recommendation_activities)│  dwell time, exploratory inspection).
└──────────────┬────────────────┘
               │
               ▼
┌───────────────────────────────┐
│ 5. BUSINESS CONVERSION        │  Downstream domain action (saving job, applying,
│    (Domain Entities & Events) │  following company, submitting feedback).
└───────────────────────────────┘
```

Treating an API delivery as an impression inflates impression metrics and distorts Click-Through-Rate (CTR) models. Similarly, confusing a click with a business conversion pollutes recommendation ranking. Module 07 enforces strict boundaries between these stages.

---

## 2. Accurate Impression Tracking Specification

### 2.1 Viewport Visibility Definition
An impression is recorded **only** when:
1. The recommendation component is rendered in the DOM.
2. The browser's native `IntersectionObserver` detects that at least **50% of the card area** (`threshold: 0.5`) has entered the user's active viewport.
3. The element has remained in the viewport for the stabilization interval ($1500\text{ms}$).

### 2.2 Deduplication & Idempotency
* **Client-Side Deduplication**: `RecommendationTracker` maintains an in-memory `Set` of observed tracking keys (`category:targetId:trackingId`). Once an item has triggered an impression during a session, its DOM node is unobserved, preventing duplicate writes during component rerenders.
* **Server-Side Idempotency**: `RecommendationImpressionRepository` checks `existsByUserIdAndIdempotencyKey(userId, idempotencyKey)`. Retried or duplicate network calls are safely ignored without generating database rows.
* **Batch Dispatch**: Visible impressions are buffered and dispatched in batches every $1.5\text{s}$ (up to $100$ items) via `POST /api/v1/recommendations/tracking/impressions/batch` to minimize network overhead.

---

## 3. Interaction & Activity Persistence Architecture

Instead of fragmenting activities across disparate tables, Module 07 introduces a unified, append-only persistence entity:
* **Table**: `recommendation_activities`
* **Indexed Fields**: `(user_id, created_at DESC)`, `(user_id, category, activity_type)`, `(user_id, category, target_id)`, `(tracking_id)`, `(user_id, idempotency_key)`.
* **Payload Fields**:
  - `user_id`: Authenticated user primary key.
  - `activity_type`: Canonical [RecommendationActivityType](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recommendation/enums/RecommendationActivityType.java).
  - `category`: [RecommendationCategory](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recommendation/enums/RecommendationCategory.java) (`JOBS`, `COMPANIES`, `PEOPLE`, `SKILLS`, `CAREER_GROWTH`).
  - `target_id`: Identifier of the referenced entity.
  - `tracking_id`: Traceability token linking back to the recommendation batch.
  - `position`: Feed ranking position (0-indexed).
  - `dwell_time_ms`: Engagement duration in milliseconds.
  - `source_placement`: Context identifier (e.g. `HERO_FEED`, `SPLIT_STREAM`, `SEARCH_FEED`).
  - `metadata`: Bounded JSON or key-value metadata.
  - `idempotency_key`: Deduplication token.
