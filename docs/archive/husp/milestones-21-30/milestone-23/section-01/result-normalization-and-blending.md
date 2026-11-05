# Module 23 — Result Normalization and Blending

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 23 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Normalized Universal Result Model (`UniversalSearchHitDto`)

Every domain-specific result DTO is normalized into `UniversalSearchHitDto` with consistent cross-domain metadata:
- `canonicalId`: Composite identifier `<entityType>:<entityId>` (`job:501`, `company:10`, `candidate:77`, `document:42`).
- `entityType`: Canonical lowercase domain code (`job`, `company`, `candidate`, `document`).
- `entityId`: Numeric source entity identifier.
- `title`: Sanitized primary title (`job.title`, `company.name`, `candidate.fullName`, `document.title`).
- `subtitle`: Sanitized secondary heading (`job.companyName`, `company.industry`, `candidate.headline`, `document.documentCategory`).
- `summary`: Sanitized and truncated (`<= 240` chars) description snippet.
- `location`: Sanitized location string where applicable.
- `navigationPath`: Safe frontend route (`/jobs/{id}`, `/companies/{id}`, `/candidates/{id}`, `/documents/{id}`).
- `domainRank`: 0-based intra-domain rank on the current page.
- `domainPriority`: Canonical priority (`JOB=1`, `COMPANY=2`, `CANDIDATE=3`, `DOCUMENT=4`).
- `rawScore`: Unmodified intra-domain score for diagnostics.
- `timestamp`: Normalized timestamp (`job.postedAt`, `document.updatedAt`).
- `metadata`: Domain-specific safe key-value attributes.

---

## 2. Why Raw Cross-Index BM25 Scores Are Not Directly Compared

In OpenSearch, each index family (`hirrapp_jobs_v1`, `hirrapp_companies_v1`, `hirrapp_candidates_v1`, `hirrapp_documents_v1`) maintains independent term frequencies (TF), inverse document frequencies (IDF), and average field lengths. A raw BM25 score of `14.2` in `hirrapp_companies_v1` is not mathematically comparable to a raw BM25 score of `9.8` in `hirrapp_jobs_v1`.

### Deterministic Blending Rules (`UniversalResultBlender`)
1. **Relevance / Domain-Specific Sorts:** Uses **Rank-Priority Interleaving**:
   - Primary key: `domainRank ASC` (0, 1, 2, ...)
   - Secondary key: `domainPriority ASC` (`JOB=1`, `COMPANY=2`, `CANDIDATE=3`, `DOCUMENT=4`)
   - Tertiary tie-breaker: `canonicalId ASC`
2. **Shared Cross-Domain Sorts (`title_asc`, `title_desc`, `date_desc`, `date_asc`):**
   - Primary key: Normalized `title` (case-insensitive) or `timestamp`
   - Secondary tie-breakers: `domainPriority ASC`, `domainRank ASC`, `canonicalId ASC`

