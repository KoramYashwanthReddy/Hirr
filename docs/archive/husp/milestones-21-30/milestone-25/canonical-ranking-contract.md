# HUSP Module 25 — Canonical Ranking Contract

**Module:** 25 of 60  
**Phase:** 4 — Query Processing and Search Experience  

---

## 1. Input Contract (`SearchRelevanceRankingEngine.rankDomainItems`)

- **`entityType`** (`SearchEntityType`, required): Target search domain (`JOB`, `COMPANY`, `CANDIDATE`, or `DOCUMENT`).
- **`rawItems`** (`List<T>`): Candidate DTOs returned by the authorized retrieval pipeline.
- **`criteria`** (`ValidatedSearchCriteria`): Normalized, interpreted, and planned search request context including `sortOption`, `filters`, `principal`, and `correlationId`.

### Candidate Identity Validation
- Null list references or empty candidate lists return an empty `RankedDomainResult<T>` with zeroed `RankingExecutionDiagnosticsDto`.
- Any candidate item that is `null` or has `entityId == null` or `entityId <= 0` is skipped safely and counted in `skippedMalformedCandidateCount`.
- Every valid candidate is assigned its canonical HUSP document identifier (`SearchDocumentId.of(entityType, entityId).getValue()`, e.g., `job:1001`) and its zero-based `retrievalOrderIndex`.

---

## 2. Output Contract (`RankedDomainResult<T>`)

- **`entityType`**: The ranked `SearchEntityType`.
- **`policyId`**: Active ranking policy identifier (`BASELINE_RETRIEVAL_SCORE_V1`, `EXPLICIT_SORT_PRESERVED`, or a registered `DomainRankingStrategy.getPolicyId()`).
- **`rankedItems`**: Deterministically ordered list of domain DTOs with sanitized scores (`Double` finite `>= 0.0` or `null`).
- **`rankedCandidates`**: Immutable list of `RankingCandidate<T>` instances preserving full score validation state and ranking metadata.
- **`diagnostics`**: Structured `RankingExecutionDiagnosticsDto` recording counts, fallback status, and execution latency.

