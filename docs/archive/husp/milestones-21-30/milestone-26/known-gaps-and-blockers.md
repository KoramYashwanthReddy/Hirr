# HUSP Module 26 — Known Gaps and Blockers

**Module:** 26 of 60  
**Phase:** 4 — Query Processing and Search Experience  

---

## 1. Current Architectural Limitations (Documented Honestly)

1. **Education and Structured Work-History Fields Not Present in Candidate Schema**:
   - Inspection of `candidates-index-v1.json`, `CandidateSearchProjection`, and `CandidateSearchResultDto` confirmed that structured education degrees/institutions and multi-role work history arrays are not part of the canonical candidate projection or DTO schema (`id`, `userId`, `fullName`, `headline`, `location`, `skills`, `experienceYears`, `currentCompany`, `avatarUrl`).
   - Accordingly, Module 26 uses only verified fields that actually exist (`score`, `skills`, `headline`, `location`) and does not invent unsupported education or work-history ranking signals.
2. **OpenSearch Page-Window Ranking Boundary**:
   - In OpenSearch mode, primary multi-field BM25 scoring (`OpenSearchMultiFieldQueryBuilder`) orders documents across the index before returning the page window `[from, from + size]`, and `CandidateRelevanceRankingStrategy` refines the ordering of the retrieved candidates within that window.

---

## 2. Deferred Scope (Modules 27–31)

- **Module 27**: Job and Recruitment Relevance Ranking (`SearchEntityType.JOB`)
- **Module 28**: Company and Recruitment Content Ranking (`SearchEntityType.COMPANY`, `SearchEntityType.DOCUMENT`)
- **Module 29**: Cross-Domain Relevance, Diversification, and Deduplication
- **Module 30**: Search Ranking Configuration and Feature Management
- **Module 31**: Search Relevance Benchmarking and Ranking Regression Testing

