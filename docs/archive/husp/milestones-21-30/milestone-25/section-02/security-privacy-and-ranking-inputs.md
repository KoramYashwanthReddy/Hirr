# HUSP Module 25 — Security, Privacy, and Ranking Inputs

**Module:** 25 of 60  
**Phase:** 4 — Query Processing and Search Experience  

---

## 1. Post-Authorization Ranking Boundary

- `SearchRelevanceRankingEngine` operates exclusively on candidates that have already passed:
  - Entity-type RBAC validation in `UnifiedSearchRequestValidator` (e.g., `CANDIDATE` restricted to `ROLE_RECRUITER`/`ROLE_ADMIN`; `DOCUMENT` restricted to `ROLE_RECRUITER`/`ROLE_COMPANY`/`ROLE_ADMIN`).
  - Mandatory tenant isolation (`companyId` scoping in OpenSearch via `OpenSearchRetrievalQueryBuilder` and in local projection via `SearchService`).
  - Eligibility status filtering (`ACTIVE` jobs/companies/candidates/documents).
- The ranking framework has no database or index read access of its own and can never resurrect or include unauthorized, cross-tenant, or deleted records.

---

## 2. Privacy and Prohibited Ranking Signals

- Only verified, non-sensitive retrieval and domain fields are exposed on candidate DTOs.
- Sensitive, demographic, or protected personal attributes (gender, age, race, ethnicity, religion, marital status, disability, national origin, or private contact credentials) are never present in `RankingCandidate` and are strictly prohibited as ranking inputs.
- Structured logs and `RankingExecutionDiagnosticsDto` record only aggregate counts, policy identifiers, entity types, and execution duration — never raw candidate PII or sensitive payloads.

