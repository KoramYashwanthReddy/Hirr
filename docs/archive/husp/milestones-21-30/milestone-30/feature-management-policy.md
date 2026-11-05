# Module 30 — Feature Management and Degraded-Mode Policy

## 1. Executive Summary
This document specifies the operational policies, toggle behaviors, fallback mechanisms, and diagnostic contracts for HUSP ranking feature flags.

## 2. Core Operational Principles
1. **Zero Downtime**: Feature flags can be toggled in real time without restarting search instances or interrupting active client queries.
2. **Safe Fallback**: Disabling any domain ranking strategy or cross-domain capability must never result in an HTTP 500 error, search failure, or empty result set. The engine immediately falls back to verified baseline behavior.
3. **Transparent Diagnostics**: Whenever a strategy is bypassed or modified by a feature flag, search execution diagnostics explicitly log the reason (`fallbackApplied=true`, `fallbackReason="FEATURE_FLAG_DISABLED"`).
4. **Mandatory Invariants Unaffected**: Feature flags can never disable security boundary checks, tenant isolation, or explicit sort order preservation.

## 3. Detailed Flag Specifications and Degraded Modes

### 3.1 Candidate Relevance Ranking (`candidate-ranking-enabled`)
- **Default**: `true`
- **When Disabled**:
  - The `CandidateRelevanceRankingStrategy` scoring pipeline is completely bypassed.
  - Candidate candidates retain their sanitized retrieval scores (BM25 or term match) bounded by `maxBoundedScore`.
  - Diagnostics return:
    - `policyId = "BASELINE_RETRIEVAL_SCORE_V1"`
    - `fallbackApplied = true`
    - `fallbackReason = "FEATURE_FLAG_DISABLED"`
  - Candidates are ordered deterministically by baseline retrieval score and tie-breakers.

### 3.2 Job Relevance Ranking (`job-ranking-enabled`)
- **Default**: `true`
- **When Disabled**:
  - The `JobRelevanceRankingStrategy` scoring pipeline is bypassed.
  - Jobs retain baseline retrieval scores with `fallbackReason = "FEATURE_FLAG_DISABLED"`.
  - Non-active lifecycle eligibility filters still apply.

### 3.3 Company Relevance Ranking (`company-ranking-enabled`)
- **Default**: `true`
- **When Disabled**:
  - The `CompanyRelevanceRankingStrategy` scoring pipeline is bypassed.
  - Companies retain baseline retrieval scores with `fallbackReason = "FEATURE_FLAG_DISABLED"`.
  - Commercial neutrality remains intact (no paid boosts ever exist regardless of flag).

### 3.4 Recruitment Document Ranking (`document-ranking-enabled`)
- **Default**: `true`
- **When Disabled**:
  - The `DocumentRelevanceRankingStrategy` scoring pipeline is bypassed.
  - Documents retain baseline retrieval scores with `fallbackReason = "FEATURE_FLAG_DISABLED"`.
  - Strict tenant boundary isolation remains fully active and non-negotiable.

### 3.5 Cross-Domain Diversification (`cross-domain-diversification-enabled`)
- **Default**: `true`
- **When Disabled**:
  - The greedy lookahead burst dampener in `CrossDomainDiversifier` is bypassed.
  - Search hits remain in strict round-robin rank-priority interleaved order.
  - Diagnostics return:
    - `diversificationApplied = false`
    - `diversificationSkippedReason = "FEATURE_FLAG_DISABLED"`

### 3.6 Cross-Domain Deduplication (`cross-domain-deduplication-enabled`)
- **Default**: `true`
- **When Disabled**:
  - `CrossDomainDeduplicator` does not filter out canonical ID collisions across domains.
  - Diagnostics return:
    - `duplicatesRemovedCount = 0`
    - `deduplicatedHitCount = initialHitCount`

### 3.7 Master Ranking Framework Flag (`hyrrapp.search.ranking.enabled`)
- **Default**: `true`
- **When Disabled**:
  - All domain ranking strategies and relevance sorting comparators are deactivated.
  - Search results are returned in their original raw retrieval order from OpenSearch / projection store.
  - Diagnostics return `fallbackApplied = true` and `fallbackReason = "RANKING_DISABLED"`.

