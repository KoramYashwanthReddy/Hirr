# HUSP Module 27 — Gaps and Limitations

**Module:** 27 of 60  
**Phase:** 5 — Enterprise Relevance and Ranking  

---

## 1. Verified Schema & Architectural Limitations

1. **No Separate `responsibilities` or `educationRequirements` Fields**:
   - The canonical job projection (`JobSearchProjection`), OpenSearch mapping (`jobs-index-v1.json`), and DTO (`JobSearchResultDto`) do not define standalone `responsibilities` or `educationRequirements` fields. Responsibilities are included inside `description` (`content`).
2. **OpenSearch `_source` Projection of `content` (`description`)**:
   - In OpenSearch mode (`SearchableFieldCatalog.getSourceIncludes(JOB)`), `content` is searched in the multi-field BM25 query (`content^1.0`, contributing to `hit.score()`), while `description` is omitted from `_source` projection to minimize network payload size. In Local Projection mode, `description` is populated on `JobSearchResultDto` and evaluated directly.
3. **Bounded Candidate Window in OpenSearch Mode**:
   - In OpenSearch mode, `JobRelevanceRankingStrategy` re-ranks the bounded candidate page returned by OpenSearch rather than re-scoring all documents across all shards in JVM memory.

---

## 2. Deferred Scope (Modules 28–31)

- **Module 28**: Company and Recruitment Content Ranking (`COMPANY`, `DOCUMENT`)
- **Module 29**: Cross-Domain Relevance, Diversification, and Deduplication
- **Module 30**: Search Ranking Configuration and Feature Management
- **Module 31**: Search Relevance Benchmarking and Ranking Regression Testing

