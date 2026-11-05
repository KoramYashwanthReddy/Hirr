# HUSP Module 29 — Deduplication Policy Report

## 1. Identity-Based Deduplication Model

HUSP implements strict **identity-based deduplication**. Deduplication decisions are based entirely on verified canonical identity rather than heuristic textual similarity.

* **Identity Key**: `canonicalId = entityType + ":" + entityId` (e.g. `job:501`, `company:10`, `candidate:77`, `document:42`).
* **Cross-Domain Safety**: A job with ID 10 (`job:10`) and a company with ID 10 (`company:10`) have distinct canonical keys and **never collide**.
* **False-Positive Prevention**:
  - Distinct entities sharing identical titles (e.g. two jobs titled "Software Engineer" or two candidates named "John Doe") are strictly preserved.
  - No fuzzy matching, embedding similarity, or heuristic title clustering is permitted.

---

## 2. Multi-Tenant Boundary Guard

For tenant-scoped entities (such as `SearchEntityType.DOCUMENT`):
* Documents carry their owning tenant identifier (`companyId`) in metadata.
* `CrossDomainDeduplicator` validates that all tenant-scoped items match the authorized `effectiveTenantId`.
* Hits from foreign tenants are filtered and can never be merged or conflated across tenant boundaries.

---

## 3. Duplicate Selection Policy

When duplicate instances sharing the identical `canonicalId` are encountered (e.g. from partition merges or fallback queries):

1. **Intra-Domain Rank Comparison**:
   The hit with the lower (better) `domainRank` is retained.
2. **Raw Score Tie-Breaker**:
   If `domainRank` values are identical, the instance with the higher valid non-negative finite `rawScore` is retained.
3. **Deterministic Retention**:
   If scores are identical, the first encountered representation is preserved.

