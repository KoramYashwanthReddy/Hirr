# HUSP Module 25 — Deterministic Ordering and Tie-Breaking

**Module:** 25 of 60  
**Phase:** 4 — Query Processing and Search Experience  

---

## 1. Canonical Deterministic Relevance Comparator

`SearchRelevanceRankingEngine.buildDeterministicRelevanceComparator()` enforces a total, transitive, deterministic ordering over all `RankingCandidate<T>` instances:

1. **Score Validity Partitioning**:
   - Candidates with `hasValidRankScore() == true` (finite score `>= 0.0`) always precede candidates with missing or invalid scores (`sanitizedScore == null`).
2. **Primary Relevance Order (When Both Candidates Have Valid Scores)**:
   - Ordered by `Double.compare(b.getEffectiveRankScore(), a.getEffectiveRankScore())` (`effectiveRankScore DESC`).
3. **Equal-Score Tie-Breaking (When Valid Scores Are Equal)**:
   - First tie-breaker: `Long.compare(a.getEntityId(), b.getEntityId())` (`entityId ASC`).
   - Second tie-breaker: `a.getCanonicalId().compareTo(b.getCanonicalId())` (`canonicalId ASC`, e.g., `job:1001` before `job:1002`).
4. **Missing/Invalid Score Fallback Order (When Both Candidates Lack Valid Scores)**:
   - First key: `Integer.compare(a.getRetrievalOrderIndex(), b.getRetrievalOrderIndex())` (`retrievalOrderIndex ASC`, preserving verified retrieval order).
   - Second key: `entityId ASC`.
   - Third key: `canonicalId ASC`.

