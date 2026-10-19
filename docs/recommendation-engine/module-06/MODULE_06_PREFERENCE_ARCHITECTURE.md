# HIRRAPP — RECOMMENDATION ENGINE
# MODULE 06: USER RECOMMENDATION PREFERENCES MANAGEMENT ARCHITECTURE

## 1. Overview & Architectural Scope

Module 06 establishes production-grade **User Recommendation Preferences Management** for HirrApp, allowing authenticated users (job seekers, candidates, and company team members acting in personal context) to customize, manage, and inspect their recommendation preferences across the application.

Crucially, preferences in Module 06 are **not passive database records**. Instead, they are deeply integrated into the end-to-end flow:
```
User Interface (Settings / Modal)
          │
          ▼
 Authenticated REST API (/api/v1/recommendations/preferences)
          │
          ▼
 Input Validation & Boundary Enforcement
          │
          ▼
 Authorization & Role Validation (RecommendationSecurityValidator)
          │
          ▼
 RecommendationPreferenceService (Effective defaults / Partial / Full updates)
          │
          ▼
 PostgreSQL Persistence (user_recommendation_preferences, Optimistic Locking)
          │
          ▼
 Redis Cache Eviction (CacheInvalidationService)
          │
          ▼
 Recommendation Engine Consumption (JobRecommendationService & NetworkDiscoveryService)
```

---

## 2. Preference Model & Canonical Groupings

The preference model centers around `RecommendationPreferencesDto` and `UserRecommendationPreference`, avoiding duplicate preference models while integrating with existing `UserJobPreference` and `UserSkill` profiles.

### 2.1 Recommendation Categories
Users can enable or disable supported recommendation categories without altering administrator feature flags or system security policies. Supported categories are strictly derived from the canonical `RecommendationCategory` enum:
* `JOBS`: Job discovery and vacancy recommendations.
* `COMPANIES`: Relevant companies and potential employers to follow.
* `PEOPLE`: Professional peer networking and mutual connection suggestions.
* `SKILLS`: In-demand skills recommended to strengthen career progression.
* `CAREER_GROWTH`: Career advancement pathways and learning benchmarks.
* `SIMILAR_JOBS`: Contextual vacancy alternatives matching current job viewing.

#### Bidirectional Category Synchronization
The system provides bidirectional synchronization:
* If a client supplies `enabledCategories` (e.g., `["JOBS", "SKILLS"]`), the preference service automatically determines the complementary `excludedCategories` (e.g., `["COMPANIES", "PEOPLE", "CAREER_GROWTH", "SIMILAR_JOBS"]`).
* If a client supplies `excludedCategories`, the complement is calculated into `enabledCategories`.
* Both representations are returned consistently in all DTO responses.

### 2.2 Recommendation Thresholds & Personalization Controls
* **Match Score Threshold (`minMatchScoreThreshold`)**:
  - Valid range: `50` to `95` (Server-side constraint).
  - Default: `70` (Balanced threshold).
  - Any job or network discovery candidate scoring below this threshold is excluded from the user's feed.
* **Discovery Pace (`discoveryPace`)**:
  - Options: `EXPLORATORY`, `BALANCED`, `STRICT`.
  - Default: `BALANCED`.
* **Geographical Expansion (`includeRemoteOutsideCountry`)**:
  - Boolean flag indicating whether global/cross-border remote opportunities should be recommended.
  - Default: `false`.
* **Proactive Match Notifications (`notifyOnHighConfidenceMatch`)**:
  - Boolean flag controlling real-time notifications for recommendations with match score ≥ 85%.
  - Default: `true`.

### 2.3 Job Search Preferences
* `preferredJobTypes`: List of desired employment arrangements (`FULL_TIME`, `PART_TIME`, `CONTRACT`, `INTERNSHIP`, `REMOTE`).
* `preferredLocations`: Normalized geographical targets (cities, regions, countries).

---

## 3. Safe Defaults Architecture

When a user has never customized their recommendation preferences, no database row is required. The preference service synthesizes safe enterprise defaults:
```json
{
  "discoveryPace": "BALANCED",
  "minMatchScoreThreshold": 70,
  "includeRemoteOutsideCountry": false,
  "notifyOnHighConfidenceMatch": true,
  "preferredJobTypes": [],
  "preferredLocations": [],
  "enabledCategories": ["JOBS", "COMPANIES", "PEOPLE", "SKILLS", "CAREER_GROWTH", "SIMILAR_JOBS"],
  "excludedCategories": []
}
```
* Non-destructive: Reading default preferences executes a lightweight query and immediately constructs the DTO in memory.
* Fallback resilience: If a database error occurs while resolving preferences during feed generation, the recommendation engine safely falls back to these documented defaults without interrupting feed generation.
