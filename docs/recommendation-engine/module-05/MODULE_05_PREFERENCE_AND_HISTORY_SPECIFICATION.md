# HIRRAPP — RECOMMENDATION ENGINE
## MODULE 05: PREFERENCE & HISTORY SPECIFICATION

### 1. User Recommendation Preference Domain Contract
The API and internal service layers communicate preference customization via `RecommendationPreferencesDto`:

| Property | Type | Default Value | Validation Rule | Description |
|---|---|---|---|---|
| `discoveryPace` | String | `BALANCED` | `EXPLORATORY \| BALANCED \| STRICT` | Exploration entropy vs strict preference matching |
| `includeRemoteOutsideCountry`| Boolean | `false` | Non-null | Whether to include international remote requisitions |
| `notifyOnHighConfidenceMatch`| Boolean | `true` | Non-null | Whether to push notify candidate when match score exceeds threshold |
| `minMatchScoreThreshold` | Integer | `70` | `@Min(50) @Max(95)` | User-defined quality floor for recommendation feeds |
| `preferredJobTypes` | List\<String\>| Empty list | Valid job types | List of preferred job types (e.g. `FULL_TIME`, `CONTRACT`) |
| `preferredLocations` | List\<String\>| Empty list | Sanitized strings | Geographic preference overrides |
| `excludedCategories` | List\<String\>| Empty list | Valid category names | Explicit categories user wishes to opt-out of |

---

### 2. Recommendation History Domain Contract
Persisted via `RecommendationHistory` and returned through `RecommendationHistoryDto`:

| Property | Type | Nullable | Purpose |
|---|---|---|---|
| `id` | Long | No | Synthetic primary key |
| `userId` | Long | No | Recipient job seeker or recruiter ID |
| `category` | RecommendationCategory | No | Recommended category enum |
| `targetId` | Long | No | ID of job, candidate, company, person, or skill |
| `matchScore` | Double | No | Normalized 0.0 to 100.0 relevance score |
| `algorithmVersion` | String | No | Model/strategy version identifier |
| `trackingId` | String | Yes | Trace UUID matching impression events |
| `companyId` | Long | Yes | Organization context for tenant requisition feeds |
| `createdAt` | LocalDateTime | No | Timestamp of generation |
| `expiresAt` | LocalDateTime | No | Retention expiration date (eligible for auto-purge) |

---

### 3. Automated Lifecycle & Retention Policies
1. **Recommendation History**:
   - Retention Window: 90 days (configurable up to 365 days).
   - Automated Purge: `RecommendationDataRetentionService.purgeExpiredHistory()` issues bulk delete for records where `expires_at < CURRENT_TIMESTAMP`.
2. **Recommendation Impressions**:
   - Retention Window: 180 days.
   - Older impressions are purged while preserving aggregated conversion counters.
3. **Recommendation Feedback**:
   - Retained permanently for active models and personalization, unless explicitly deleted by the user or upon account closure (`CASCADE DELETE` via `users` table).
