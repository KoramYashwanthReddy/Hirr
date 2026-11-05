# Module 30 — Search Ranking Configuration Inventory

## 1. Overview
This inventory documents all configurable ranking settings, feature flags, parameters, bounds, defaults, and validation rules in the Hirr Unified Search Platform (HUSP).

All properties are rooted under the Spring Boot prefix `hyrrapp.search.ranking`.

## 2. Core Framework Properties

| Property Path | Type | Default Value | Allowed Range | Invariant / Validation Rule |
|---|---|---|---|---|
| `hyrrapp.search.ranking.enabled` | `boolean` | `true` | `true`, `false` | When `false`, candidate items preserve original retrieval order without relevance sorting. |
| `hyrrapp.search.ranking.default-policy-id` | `String` | `"BASELINE_RETRIEVAL_SCORE_V1"` | Non-blank string | Policy ID assigned to baseline sanitized retrieval scores. |
| `hyrrapp.search.ranking.max-bounded-score` | `double` | `10000.0` | `1.0` to `1,000,000.0` | Finite number upper bound applied to raw BM25 scores to prevent extreme floating-point skew. |
| `hyrrapp.search.ranking.preserve-explicit-sort-order` | `boolean` | `true` | `true` only | **MANDATORY INVARIANT**: Cannot be disabled. Explicit user sorts (`date_desc`, `salary_desc`, `title_asc`) always take precedence over relevance. |
| `hyrrapp.search.ranking.fallback-to-retrieval-order-on-strategy-failure` | `boolean` | `true` | `true`, `false` | When `true`, strategy exceptions fall back safely to baseline retrieval scoring without failing user queries. |

## 3. Feature Flags Inventory (`hyrrapp.search.ranking.feature-flags`)

| Flag Key | Type | Default Value | Impact When Disabled (`false`) |
|---|---|---|---|
| `candidate-ranking-enabled` | `boolean` | `true` | Bypasses `CandidateRelevanceRankingStrategy`. Candidate scores remain at sanitized baseline retrieval scores with diagnostic `fallbackReason = "FEATURE_FLAG_DISABLED"`. |
| `job-ranking-enabled` | `boolean` | `true` | Bypasses `JobRelevanceRankingStrategy`. Job scores remain at baseline retrieval scores with diagnostic `fallbackReason = "FEATURE_FLAG_DISABLED"`. |
| `company-ranking-enabled` | `boolean` | `true` | Bypasses `CompanyRelevanceRankingStrategy`. Company scores remain at baseline retrieval scores with diagnostic `fallbackReason = "FEATURE_FLAG_DISABLED"`. |
| `document-ranking-enabled` | `boolean` | `true` | Bypasses `DocumentRelevanceRankingStrategy`. Document scores remain at baseline retrieval scores with diagnostic `fallbackReason = "FEATURE_FLAG_DISABLED"`. |
| `cross-domain-diversification-enabled` | `boolean` | `true` | Bypasses `CrossDomainDiversifier`. Results remain in round-robin rank-priority interleaved order with diagnostic `diversificationSkippedReason = "FEATURE_FLAG_DISABLED"`. |
| `cross-domain-deduplication-enabled` | `boolean` | `true` | Bypasses `CrossDomainDeduplicator`. Canonical duplicate hits are retained in blended results with `duplicatesRemovedCount = 0`. |

## 4. Cross-Domain Parameters Inventory (`hyrrapp.search.ranking.cross-domain`)

| Parameter Path | Type | Default Value | Valid Range | Operational Purpose |
|---|---|---|---|---|
| `max-consecutive-per-domain` | `int` | `2` | `1` to `10` | Maximum consecutive search hits from a single entity domain (e.g. `job`) before interleaving another domain. |
| `max-consecutive-per-organization` | `int` | `1` | `1` to `5` | Maximum consecutive postings from the identical employer/organization within a domain before diversifying. |
| `max-lookahead-window` | `int` | `6` | `2` to `20` | Maximum lookahead buffer size examined by the greedy diversifier when finding the next eligible candidate hit. |

## 5. Domain Strategy Weight Inventories

### 5.1 Candidate Weights (`hyrrapp.search.ranking.candidate`)
- `primary-skill-match-weight`: default `1.50`, range `0.0` to `5.0`
- `synonym-skill-match-weight`: default `0.75`, range `0.0` to `3.0`
- `max-skill-match-boost`: default `4.50`, range `0.0` to `10.0`
- `headline-phrase-match-weight`: default `2.00`, range `0.0` to `5.0`
- `headline-token-match-weight`: default `0.75`, range `0.0` to `3.0`
- `max-headline-match-boost`: default `2.00`, range `0.0` to `5.0`
- `location-alignment-weight`: default `0.50`, range `0.0` to `2.0`

### 5.2 Job Weights (`hyrrapp.search.ranking.job`)
- `title-phrase-match-weight`: default `2.50`, range `0.0` to `5.0`
- `title-token-match-weight`: default `1.00`, range `0.0` to `3.0`
- `title-synonym-match-weight`: default `0.75`, range `0.0` to `3.0`
- `max-title-match-boost`: default `2.50`, range `0.0` to `5.0`
- `primary-skill-match-weight`: default `1.50`, range `0.0` to `5.0`
- `synonym-skill-match-weight`: default `0.75`, range `0.0` to `3.0`
- `max-skill-match-boost`: default `4.50`, range `0.0` to `10.0`
- `department-alignment-weight`: default `0.75`, range `0.0` to `3.0`
- `location-or-mode-alignment-weight`: default `0.50`, range `0.0` to `2.0`
- `max-contextual-alignment-boost`: default `1.25`, range `0.0` to `3.0`

### 5.3 Company Weights (`hyrrapp.search.ranking.company`)
- `name-phrase-match-weight`: default `2.50`, range `0.0` to `5.0`
- `name-token-match-weight`: default `1.00`, range `0.0` to `3.0`
- `name-synonym-match-weight`: default `0.75`, range `0.0` to `3.0`
- `max-name-match-boost`: default `2.50`, range `0.0` to `5.0`
- `primary-industry-match-weight`: default `1.50`, range `0.0` to `5.0`
- `synonym-industry-match-weight`: default `0.75`, range `0.0` to `3.0`
- `max-industry-match-boost`: default `2.25`, range `0.0` to `5.0`
- `location-alignment-weight`: default `0.50`, range `0.0` to `2.0`
- `description-match-weight`: default `0.50`, range `0.0` to `2.0`

### 5.4 Document Weights (`hyrrapp.search.ranking.document`)
- `title-phrase-match-weight`: default `2.50`, range `0.0` to `5.0`
- `title-token-match-weight`: default `1.00`, range `0.0` to `3.0`
- `title-synonym-match-weight`: default `0.75`, range `0.0` to `3.0`
- `max-title-match-boost`: default `2.50`, range `0.0` to `5.0`
- `category-match-weight`: default `1.50`, range `0.0` to `5.0`
- `filename-match-weight`: default `1.00`, range `0.0` to `3.0`

