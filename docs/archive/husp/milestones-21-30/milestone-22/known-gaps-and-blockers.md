# Module 22 — Known Gaps and Blockers

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 22 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Known Limitations and Roadmap Boundaries

1. **Cross-Domain Result Blending & Global Cursor Pagination:**
   - Module 22 paginates and sorts within each requested entity category (`categories.jobs`, `categories.companies`, `categories.candidates`, `categories.documents`) and enforces entity-compatible sort options when multiple entity types are requested simultaneously.
   - Cross-domain unified result blending and global score normalization belong to **Module 23 (Universal Search Orchestration and Result Blending)**.
2. **Disjunctive (Multi-Query) Faceting:**
   - Module 22 implements single-request **Filtered-Result-Set** faceting so each domain executes at most one bounded OpenSearch `SearchRequest` without issuing $N+1$ secondary aggregation queries.
3. **Live External OpenSearch Cluster in CI/Test Environment:**
   - The local developer/CI test profile (`@ActiveProfiles("test")`) runs against embedded H2/PostgreSQL projections and verifies OpenSearch `SearchRequest` AST construction, `SortOptions`, `TermsAggregation`, and `SearchResponse` extraction via `OpenSearchMultiFieldQueryBuilder` and `OpenSearchMultiFieldRetrievalEngine` unit tests (`SearchPaginationSortingFacetsTest`), while end-to-end HTTP `POST /api/v1/search` pagination, sorting, filtering, and faceting are verified via `@SpringBootTest` MockMvc (`SearchPaginationSortingFacetsApiIntegrationTest`).

