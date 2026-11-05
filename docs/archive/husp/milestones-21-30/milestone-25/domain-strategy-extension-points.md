# HUSP Module 25 — Domain Strategy Extension Points

**Module:** 25 of 60  
**Phase:** 4 — Query Processing and Search Experience  

---

## 1. `DomainRankingStrategy` Contract

```java
public interface DomainRankingStrategy {
    SearchEntityType getSupportedEntityType();
    String getPolicyId();
    <T> List<RankingCandidate<T>> scoreCandidates(
            List<RankingCandidate<T>> candidates,
            ValidatedSearchCriteria criteria
    );
}
```

### How Later Modules (Modules 26–28) Plug In
- **Module 26 (People & Candidate Relevance Ranking)** will implement a `@Component` `DomainRankingStrategy` for `SearchEntityType.CANDIDATE`.
- **Module 27 (Job & Recruitment Relevance Ranking)** will implement a `@Component` `DomainRankingStrategy` for `SearchEntityType.JOB`.
- **Module 28 (Company & Recruitment Content Ranking)** will implement `@Component` `DomainRankingStrategy` beans for `SearchEntityType.COMPANY` and `SearchEntityType.DOCUMENT`.

---

## 2. Governed Execution and Automatic Fallback

When `SearchRelevanceRankingEngine` executes a registered `DomainRankingStrategy`:
1. Every output `RankingCandidate<T>`'s `effectiveRankScore` is re-validated via `ValidatedRelevanceScore.evaluate(score, maxBoundedScore)` so a custom strategy can never inject `NaN`, `Infinity`, negative scores, or unbounded scores.
2. If the strategy returns `null` or a candidate list whose size does not match the input candidate list, `SearchRelevanceRankingEngine` logs a structured warning, sets `fallbackApplied = true` (`fallbackReason = "STRATEGY_RETURNED_MISMATCHED_CANDIDATE_COUNT"`), and falls back to `BASELINE_RETRIEVAL_SCORE_V1`.
3. If the strategy throws any runtime exception and `fallbackToRetrievalOrderOnStrategyFailure` is `true`, `SearchRelevanceRankingEngine` catches the exception, logs a structured warning, sets `fallbackApplied = true` (`fallbackReason = "STRATEGY_EXECUTION_EXCEPTION"`), and falls back safely to `BASELINE_RETRIEVAL_SCORE_V1`.

