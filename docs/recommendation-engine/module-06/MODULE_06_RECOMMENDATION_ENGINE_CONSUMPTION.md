# HIRRAPP — RECOMMENDATION ENGINE
# MODULE 06: RECOMMENDATION ENGINE CONSUMPTION SPECIFICATION

## 1. Overview

Preference management is only meaningful when downstream recommendation engines actually consume the configured preferences. Module 06 connects user preferences directly to:
1. `JobRecommendationService` (`com.hyrrapp.modules.recommendation.service.JobRecommendationService`)
2. `NetworkDiscoveryService` (`com.hyrrapp.modules.follow.service.NetworkDiscoveryService`)
3. `RecommendationFeedController` (`/api/v1/recommendations/jobs`, `/api/v1/recommendations/people`, `/api/v1/recommendations/companies`)

---

## 2. Preference Consumption in Job Recommendations

`JobRecommendationServiceImpl` applies the following stages when a user requests recommendations:

```
  ┌────────────────────────────────────────────────────────────────────────┐
  │ 1. Preference Retrieval & Category Check:                               │
  │    If excludedCategories contains "JOBS", return PageResponse.empty()  │
  └────────────────────────────────────────────────────────────────────────┘
                                    │
                                    ▼
  ┌────────────────────────────────────────────────────────────────────────┐
  │ 2. Feedback Suppression:                                               │
  │    Query RecommendationFeedbackRepository for targets with DISMISS,    │
  │    NOT_RELEVANT, or NOT_INTERESTED. Exclude all matching job IDs.       │
  └────────────────────────────────────────────────────────────────────────┘
                                    │
                                    ▼
  ┌────────────────────────────────────────────────────────────────────────┐
  │ 3. Scoring & Matching:                                                 │
  │    - Baseline score: 65%                                               │
  │    - Required skills match: +5% per skill (up to +20%)                  │
  │    - Preferred job type match (FULL_TIME, CONTRACT, etc.): +10%        │
  │    - Preferred location match: +15%                                    │
  │    - Desired job title match (from UserJobPreference): +15%            │
  └────────────────────────────────────────────────────────────────────────┘
                                    │
                                    ▼
  ┌────────────────────────────────────────────────────────────────────────┐
  │ 4. Threshold & Boundary Filtering:                                     │
  │    - Clamp score between 50% and 99%                                   │
  │    - Discard any job with score < user's minMatchScoreThreshold        │
  │    - Sort descending by match score, tie-break by job ID               │
  │    - Bounded pagination (max 50 per page)                              │
  └────────────────────────────────────────────────────────────────────────┘
```

---

## 3. Preference Consumption in Network & Entity Discovery

In `NetworkDiscoveryServiceImpl`, user recommendation preferences and feedback records are integrated cleanly:
* **Category Exclusion**: If `PEOPLE` is excluded in preferences, peer user discovery returns empty. If `COMPANIES` is excluded, company discovery returns empty.
* **Dismissal Filtering**: Feedback records with `DISMISS`, `NOT_RELEVANT`, and `NOT_INTERESTED` for category `PEOPLE` or `COMPANIES` are filtered out from discovery results.
* **Location Boost**: Target users and companies located in the user's `preferredLocations` receive an additional affinity score boost.
* **Threshold Pruning**: Entities scoring below `minMatchScoreThreshold` are excluded before returning the ranked candidates.

---

## 4. Cache Invalidation & Consistency Strategy

Recommendation feeds and user profile dashboards are cached in Redis to maintain high performance under peak loads.

### Invalidation Triggers
Whenever a user:
1. Updates preferences (`PUT /api/v1/recommendations/preferences`)
2. Partially patches preferences (`PATCH /api/v1/recommendations/preferences`)
3. Resets preferences to defaults (`DELETE /api/v1/recommendations/preferences`)

The service invokes `CacheInvalidationService.invalidateUserDashboard(userId)`.

### Guarantees
* **Cache-PostgreSQL Isolation**: Redis eviction runs inside a `try-catch` wrapper via `ObjectProvider<CacheInvalidationService>`. A temporary Redis failure does not roll back or corrupt the PostgreSQL transaction.
* **Staleness Prevention**: Eviction happens synchronously after transaction commit, ensuring subsequent feed requests immediately reflect updated threshold and category exclusions.
