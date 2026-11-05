# Module 30 — Configuration Precedence and Loading Hierarchy

## 1. Overview
HUSP enforces a deterministic, multi-tiered configuration precedence hierarchy. This guarantees predictable startup behavior, operational agility, safe profile overrides, and dynamic runtime control without service restarts.

## 2. Precedence Hierarchy

The configuration precedence order (from lowest to highest priority) is:

```
[Level 1: Hardcoded Defaults] (SearchRankingProperties Java source code)
           ↓
[Level 2: Base Application YAML] (application.yaml under hyrrapp.search.ranking)
           ↓
[Level 3: Profile-Specific YAML] (application-{profile}.yaml, e.g. application-prod.yaml)
           ↓
[Level 4: Environment Variables & System Properties] (e.g. HUSP_SEARCH_RANKING_MAX_BOUNDED_SCORE)
           ↓
[Level 5: Authenticated Administrative Runtime Overrides] (SearchRankingConfigurationService AtomicReference)
```

### Level 1: Hardcoded Compiled Defaults
Defined directly within `SearchRankingProperties.java`. Ensures that if no configuration file or environment variable is present, the search service still boots with verified, secure, and production-tested defaults.

### Level 2: Base Application YAML
Defined in `services/hyrrapp-search-service/src/main/resources/application.yaml`. Binds default properties to Spring environment property placeholders with fallback values:
```yaml
hyrrapp:
  search:
    ranking:
      enabled: ${HUSP_SEARCH_RANKING_ENABLED:true}
      default-policy-id: ${HUSP_SEARCH_RANKING_DEFAULT_POLICY_ID:BASELINE_RETRIEVAL_SCORE_V1}
      max-bounded-score: ${HUSP_SEARCH_RANKING_MAX_BOUNDED_SCORE:10000.0}
      preserve-explicit-sort-order: true
      fallback-to-retrieval-order-on-strategy-failure: ${HUSP_SEARCH_RANKING_FALLBACK_ON_FAILURE:true}
      feature-flags:
        candidate-ranking-enabled: ${HUSP_SEARCH_RANKING_FLAG_CANDIDATE:true}
        job-ranking-enabled: ${HUSP_SEARCH_RANKING_FLAG_JOB:true}
        company-ranking-enabled: ${HUSP_SEARCH_RANKING_FLAG_COMPANY:true}
        document-ranking-enabled: ${HUSP_SEARCH_RANKING_FLAG_DOCUMENT:true}
        cross-domain-diversification-enabled: ${HUSP_SEARCH_RANKING_FLAG_DIVERSIFICATION:true}
        cross-domain-deduplication-enabled: ${HUSP_SEARCH_RANKING_FLAG_DEDUPLICATION:true}
      cross-domain:
        max-consecutive-per-domain: ${HUSP_SEARCH_RANKING_MAX_CONSECUTIVE_PER_DOMAIN:2}
        max-consecutive-per-organization: ${HUSP_SEARCH_RANKING_MAX_CONSECUTIVE_PER_ORG:1}
        max-lookahead-window: ${HUSP_SEARCH_RANKING_MAX_LOOKAHEAD_WINDOW:6}
```

### Level 3: Profile-Specific YAML
Allows specialized configuration for `dev`, `test`, `staging`, and `production`. For example, `application-test.yaml` configures isolated in-memory defaults.

### Level 4: Environment Variables & System Properties
Standard container / Kubernetes environment variables (`HUSP_SEARCH_RANKING_*`) take precedence over YAML files on container startup.

### Level 5: Authenticated Administrative Runtime Overrides
Managed in-memory by `SearchRankingConfigurationService`. Privileged administrators can update parameters or toggle feature flags via REST endpoints. Runtime overrides take precedence over startup properties until service restart or an explicit administrative reset (`POST /api/v1/search/admin/ranking/reset`).

## 3. Fail-Fast Startup Behavior
During Spring application context initialization (`@PostConstruct validateConfiguration()`), all bound properties from Levels 1–4 are validated against business invariants:
- If `preserveExplicitSortOrder` is set to `false`, startup fails immediately.
- If `maxBoundedScore` is `< 1.0`, `> 1,000,000.0`, `NaN`, or `Infinity`, startup fails immediately.
- If `crossDomain` limits or strategy weights exceed allowable ranges, startup fails immediately.

This fail-fast mechanism guarantees that misconfigured deployments cannot enter production service.

