# HIRRAPP — RECOMMENDATION ENGINE
## MODULE 05: ADVANCED PERSISTENCE ARCHITECTURE SPECIFICATION

### 1. Architectural Scope & Roadmap Reconciliation
* **Module Identifier**: `REC-MOD-05`
* **Module Title**: Recommendation Preferences, History Persistence & Data Lifecycle Management
* **Roadmap Alignment & Discrepancy Resolution**:
  - The repository's initial 40-module architecture dependency map scheduled basic persistence foundations under Module 03 and core orchestration under Module 05.
  - User prompt requirements explicitly designated Module 05 as the complete persistent data layer across recommendation feedback, impressions, user preferences, and recommendation history.
  - **Resolution**: Module 05 formalizes the full persistent data tier for user-level recommendation preferences (`UserRecommendationPreference`), audit/reproducibility recommendation history (`RecommendationHistory`), retention cleanup (`RecommendationDataRetentionService`), and dedicated REST endpoints, providing the rock-solid persistent foundation needed for the downstream orchestration strategies.

---

### 2. Multi-Store Recommendation Persistence Architecture

```mermaid
graph TD
    subgraph "Client Layer"
        User[Job Seeker / Candidate]
        Recruiter[Recruiter / Hiring Manager]
        Admin[Super Admin / Operator]
    end

    subgraph "REST Controller Layer"
        PrefCtrl[RecommendationPreferenceController<br/>/api/v1/recommendations/preferences]
        HistCtrl[RecommendationHistoryController<br/>/api/v1/recommendations/history]
        FeedCtrl[RecommendationFeedbackController<br/>/api/v1/recommendations/feedback]
    end

    subgraph "Service & Security Layer"
        SecVal[RecommendationSecurityValidator<br/>Admin Exclusion & Role Isolation]
        PrefSvc[RecommendationPreferenceService]
        HistSvc[RecommendationHistoryService]
        RetSvc[RecommendationDataRetentionService]
        CacheSvc[CacheInvalidationService<br/>Redis Cache Eviction]
    end

    subgraph "Durable PostgreSQL Persistence"
        PrefRepo[(user_recommendation_preferences)]
        HistRepo[(recommendation_history)]
        FeedRepo[(recommendation_feedback)]
        ImprRepo[(recommendation_impressions)]
        SaveRepo[(user_saved_jobs)]
    end

    User --> PrefCtrl
    User --> HistCtrl
    User --> FeedCtrl
    Recruiter --> FeedCtrl
    Admin --> HistCtrl

    PrefCtrl --> SecVal
    PrefCtrl --> PrefSvc
    HistCtrl --> SecVal
    HistCtrl --> HistSvc
    HistCtrl --> RetSvc
    FeedCtrl --> SecVal

    PrefSvc --> CacheSvc
    PrefSvc --> PrefRepo
    HistSvc --> HistRepo
    RetSvc --> HistRepo
    RetSvc --> ImprRepo
```

---

### 3. Key Entities & Persistence Guarantees
1. **User Recommendation Preferences** (`UserRecommendationPreference`):
   - One-to-one user mapping (`user_id` unique constraint and index).
   - Manages exploration pace (`EXPLORATORY`, `BALANCED`, `STRICT`).
   - Remote geographic scope (`includeRemoteOutsideCountry`).
   - High confidence notification trigger (`notifyOnHighConfidenceMatch`).
   - Normalized match threshold (`minMatchScoreThreshold` bounded between 50 and 95).
   - Comma-delimited list serialization for preferred job types, locations, and excluded categories.
   - Optimistic concurrency control via `@Version private Long version;`.

2. **Recommendation History** (`RecommendationHistory`):
   - Append-only audit trail recording every delivery of generated recommendations.
   - Stores target entity, category, normalized match score, algorithm version (e.g. `v1.0-hybrid`), tracking request ID, and tenant context.
   - Includes automatic expiration timestamp (`expiresAt`, default 90 days) for non-blocking retention purges.

3. **Data Integrity & Concurrency**:
   - `UserRecommendationPreference` uses database unique constraints on `user_id` to eliminate race conditions during concurrent user profile setup.
   - Optimistic locking prevents stale overwrites from multi-tab browser sessions.
