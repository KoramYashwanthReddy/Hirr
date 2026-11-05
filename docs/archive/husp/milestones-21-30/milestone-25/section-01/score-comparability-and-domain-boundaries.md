# HUSP Module 25 — Score Comparability and Domain Boundaries

**Module:** 25 of 60  
**Phase:** 4 — Query Processing and Search Experience  

---

## 1. Why Raw Retrieval Scores Are Not Directly Comparable Across Domains

HUSP indexes each entity family in a separate physical OpenSearch index with domain-specific field structures and analyzer chains:
- `hirrapp_jobs_v1` (8 weighted fields across title, skills, companyName, designation, department, location, experienceLevel, description)
- `hirrapp_companies_v1` (4 weighted fields across name, industry, location, description)
- `hirrapp_candidates_v1` (5 weighted fields across fullName, headline, skills, location, summary)
- `hirrapp_documents_v1` (4 weighted fields across title, summary, tags, content)

Because BM25 scores depend on index-specific inverse document frequency (IDF), average field length (`avgdl`), and the number of active `should` clauses per domain profile, a raw score of `12.4` in `hirrapp_jobs_v1` is not mathematically comparable to a raw score of `8.1` in `hirrapp_companies_v1`.

---

## 2. Two-Stage Domain-Scoped Ranking and Rank-Priority Interleaving

1. **Stage 1 — Intra-Domain Relevance Ranking (`SearchRelevanceRankingEngine`)**:
   - Each domain (`JOB`, `COMPANY`, `CANDIDATE`, `DOCUMENT`) is scored, validated, and ranked independently within its own score distribution using `SearchRelevanceRankingEngine.rankDomainItems(...)`.
2. **Stage 2 — Cross-Domain Rank-Priority Interleaving (`UniversalResultBlender`)**:
   - `UniversalResultBlender.normalizeDomainItems(...)` assigns each item its zero-based intra-domain rank (`domainRank = 0, 1, 2, ...`).
   - `UniversalResultBlender.deduplicateAndBlend(...)` blends multi-domain results using `(domainRank ASC, domainPriority ASC, canonicalId ASC)` rather than comparing incompatible raw BM25 scores across separate index families.
   - Within duplicate canonical ID resolution (`shouldReplaceDuplicate`), only finite non-negative scores (`isValidNonNegativeFinite`) are compared for the same canonical entity.

