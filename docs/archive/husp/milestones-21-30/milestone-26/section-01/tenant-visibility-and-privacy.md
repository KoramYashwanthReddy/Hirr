# HUSP Module 26 — Tenant Visibility and Privacy

**Module:** 26 of 60  
**Phase:** 4 — Query Processing and Search Experience  

---

## 1. Pre-Ranking Authorization and Visibility Enforcement

1. **Role-Based Access Control (RBAC)**:
   - Enforced before retrieval in `UnifiedSearchRequestValidator`, `OpenSearchMultiFieldQueryBuilder`, and `SearchServiceImpl`: only authenticated principals holding `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`, `ROLE_COMPANY_OWNER`, `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`, or `ROLE_INTERNAL_SERVICE` can execute `CANDIDATE` searches.
   - `ROLE_CANDIDATE`, `ROLE_USER`, or unauthenticated callers are rejected with `AccessDeniedException` (HTTP `403 Forbidden`) before any retrieval or ranking occurs.
2. **Candidate Visibility & Searchability Gates**:
   - In OpenSearch (`OpenSearchMultiFieldQueryBuilder`), mandatory `filter` clauses require `visibility == "PUBLIC"`, `attributes.searchable == true`, and `attributes.publicProfile == true`, plus `must_not` `visibility == "DELETED"`.
   - In `OpenSearchHitResultMapper.mapCandidateHits`, a secondary guard drops any hit where `searchable == false` or `publicProfile == false`.
   - In `LocalProjectionSearchEngine.searchCandidates`, candidates are filtered by `Boolean.TRUE.equals(c.getSearchable()) && Boolean.TRUE.equals(c.getPublicProfile())` before scoring.

---

## 2. Privacy & Non-Discrimination Safeguards in Ranking

- `CandidateRelevanceRankingStrategy` performs zero database or index queries of its own and cannot access private or unindexed candidate data.
- Identity proxies (`fullName`, `avatarUrl`, `userId`), employer pedigree (`currentCompany`), unconditional seniority (`experienceYears`), and protected personal characteristics are excluded from the scoring formula (`CandidateRankingSignal.PROHIBITED_RANKING_ATTRIBUTES`).
- Diagnostics (`RankingExecutionDiagnosticsDto`) and logs never record candidate names, headlines, skills, or PII.

