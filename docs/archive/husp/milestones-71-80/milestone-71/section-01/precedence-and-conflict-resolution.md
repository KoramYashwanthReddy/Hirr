# Hirr Unified Search Platform (HUSP) — Module 71
## Precedence Rules and Conflict Resolution

### 1. Hierarchy of Precedence

In recruitment search, user intent expressed directly in the current session must never be overridden by historical background preferences. The HUSP search execution pipeline enforces a deterministic 3-tier hierarchy:

```
+-------------------------------------------------------------------+
| Tier 1 (Highest Precedence): Mandatory Eligibility & Security      |
| - Tenancy isolation boundaries                                    |
| - Authorization & RBAC policies                                   |
| - Hard compliance rules (e.g. visa authorization, blacklists)     |
+-------------------------------------------------------------------+
                                  |
                                  v
+-------------------------------------------------------------------+
| Tier 2: Explicit Query Filters & Operators                        |
| - Active search keywords ("java engineer")                        |
| - Query builder filters (location="Berlin", exp="3-5")            |
| - Facet selections in UI sidebar                                  |
+-------------------------------------------------------------------+
                                  |
                                  v
+-------------------------------------------------------------------+
| Tier 3 (Lowest Precedence): Saved Personalization Preferences     |
| - Saved preferred locations, skills, employment types             |
| - Soft additive score boost (max 20 points)                       |
| - Suppressed when corresponding Tier 2 filter exists              |
+-------------------------------------------------------------------+
```

### 2. Conflict Resolution Matrix

| Active Query Filter | User Preference Set | Evaluation Outcome | Precedence Reason |
|:---|:---|:---|:---|
| `location = "Mumbai"` | `preferredLocations = ["Bengaluru"]` | Location preference is **suppressed**. Mumbai candidates retrieved without penalty; Bengaluru not boosted. | Explicit user query overrides background location preference. |
| `employmentType = "CONTRACT"` | `preferredEmploymentTypes = ["FULL_TIME"]` | Employment preference is **suppressed**. Contract candidates retrieved. | User explicitly requested CONTRACT roles in current search. |
| `skills = ["Go"]` | `preferredSkills = ["Java", "Spring"]` | Skill preference is **suppressed** or scoped to Go. | Explicit skill criteria supersede profile background skills. |
| None (blank query/broad search) | `preferredLocations = ["Bengaluru"]` | Candidates/jobs in Bengaluru receive additive score boost ($+ B_{\text{loc}}$). | No query conflict; soft personalization active. |

### 3. Auditability & Explainability

When preferences are suppressed due to query conflicts, the engine generates transparent diagnostic entries:
- In `PersonalizationBoostResult`:
  - `suppressedCategories`: `["LOCATION"]`
  - `appliedReasons`: `["Location preference suppressed: explicit query filter present (location=Mumbai)"]`
- In `EffectivePreferencesDto`:
  - Each category reports `overriddenByQuery: true` and `effectiveValue`.

