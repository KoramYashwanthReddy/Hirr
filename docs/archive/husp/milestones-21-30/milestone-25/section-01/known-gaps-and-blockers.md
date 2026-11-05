# HUSP Module 25 — Known Gaps and Blockers

**Module:** 25 of 60  
**Phase:** 4 — Query Processing and Search Experience  

---

## 1. Resolved Gaps in Module 25

1. **Missing/Null and Non-Finite Score Handling (Resolved)**:
   - Previously, `DefaultUnifiedSearchExecutionAdapter` used `Comparator.comparingDouble(j -> j.getScore()).reversed()` as its default relevance comparator, which was vulnerable to `NullPointerException` on null scores and broken ordering on `NaN`/`Infinity` scores.
   - Resolved by introducing `ValidatedRelevanceScore` and `SearchRelevanceRankingEngine`, plus `safeScoreForSort` in `DefaultUnifiedSearchExecutionAdapter` and `isValidNonNegativeFinite` in `UniversalResultBlender`.
2. **Reusable Domain Strategy Extension Architecture (Resolved)**:
   - Introduced `DomainRankingStrategy` and automatic registration/fallback inside `SearchRelevanceRankingEngine`.

---

## 2. Intentionally Deferred Future-Module Scope (Non-Blocking)

Per the canonical 60-module HUSP roadmap:
- **Module 26 (People and Candidate Relevance Ranking)**: Candidate-specific multi-signal boosts (skills match ratio, experience alignment, profile completeness) will plug into `DomainRankingStrategy` for `SearchEntityType.CANDIDATE`.
- **Module 27 (Job and Recruitment Relevance Ranking)**: Job-specific multi-signal boosts (freshness decay, skill overlap, easy-apply/compensation signals) will plug into `DomainRankingStrategy` for `SearchEntityType.JOB`.
- **Module 28 (Company and Recruitment Content Ranking)**: Company and document domain ranking strategies will plug into `DomainRankingStrategy` for `COMPANY` and `DOCUMENT`.
- **Module 29 (Cross-Domain Relevance, Diversification, and Deduplication)**: Advanced cross-domain calibration and diversity quotas.
- **Modules 30–31**: Ranking governance, A/B policy management, and offline relevance benchmarking.

