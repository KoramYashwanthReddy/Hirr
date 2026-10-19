# HIRRAPP — RECOMMENDATION ENGINE
## MODULE 04: FEATURE FLAG SPECIFICATION & RUNTIME EVALUATION

### 1. Integration Strategy
HirrApp possesses an enterprise feature-flagging infrastructure centered on:
- `com.hyrrapp.modules.featureflag.service.FeatureEvaluationEngine`
- `com.hyrrapp.modules.featureflag.service.CompanyOverrideService`
- Database table `feature_flags` and `company_feature_overrides`

Rather than introducing an isolated secondary framework, Module 04 binds Recommendation Engine flags directly to the existing platform pipeline via typed keys defined in `RecommendationFeatureFlagKeys`.

---

### 2. Standardized Feature Flag Keys

| Feature Flag Key | Category Enum | Default Status | Scope Target |
|---|---|---|---|
| `recommendation.engine.enabled` | `null` (Master) | `true` | Platform Global & Tenant Override |
| `recommendation.jobs.enabled` | `JOBS` | `true` | Platform Global & Tenant Override |
| `recommendation.similar_jobs.enabled` | `SIMILAR_JOBS` | `true` | Platform Global & Tenant Override |
| `recommendation.companies.enabled` | `COMPANIES` | `true` | Platform Global & Tenant Override |
| `recommendation.people.enabled` | `PEOPLE` | `true` | Platform Global & Tenant Override |
| `recommendation.candidates.enabled` | `CANDIDATES` | `true` | Platform Global & Tenant Override |
| `recommendation.skills.enabled` | `SKILLS` | `true` | Platform Global & Tenant Override |
| `recommendation.career_growth.enabled` | `CAREER_GROWTH` | `true` | Platform Global & Tenant Override |
| `recommendation.hiring_actions.enabled` | `HIRING_ACTIONS` | `true` | Platform Global & Tenant Override |
| `recommendation.interview_prep.enabled` | `INTERVIEW_PREPARATION` | `true` | Platform Global & Tenant Override |

---

### 3. Runtime Resolution Mechanics

The method `RecommendationConfigService.isCategoryEnabled(RecommendationCategory category, Long companyId)` applies the following decision flow:

```mermaid
flowchart TD
    Start([Evaluate isCategoryEnabled]) --> ChkEngine{Is Master Engine Enabled?}
    ChkEngine -- No --> RetFalse[Return FALSE]
    ChkEngine -- Yes --> ChkFlagEngine{FeatureEvaluationEngine Bean Available?}
    ChkFlagEngine -- Yes --> EvalFlag[Evaluate Category Flag via Engine]
    ChkFlagEngine -- No --> FallbackDB[Fallback to Effective DB/Property Config]
    EvalFlag --> RetFlag[Return Flag Boolean]
    FallbackDB --> RetDB[Return Category Config Boolean]
```

1. **Master Engine Check**: If `isEngineEnabled(companyId)` is false, all categories immediately short-circuit to `false`.
2. **Feature Engine Delegation**: When `FeatureEvaluationEngine` is active in the Spring ApplicationContext, the category flag is evaluated with runtime tenant context.
3. **Graceful Fallback**: If `FeatureEvaluationEngine` is unavailable (e.g. during minimal test slice or bootstrapping), configuration safely falls back to database entities or static properties.
4. **Introspection API**: `/api/v1/recommendations/config/flags` surfaces all registered flags, current active status, evaluation source (`APPLICATION_PROPERTIES`, `DATABASE_GLOBAL`, `DATABASE_TENANT_OVERRIDE`, `FEATURE_ENGINE`), and override state for the operator console.
