# Module 22 — Stable Sorting Design

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 22 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Server-Controlled Sort Registry (`SearchSortRegistry`)

All sort options are governed by `SearchSortRegistry` (`com.hyrrapp.search.navigation.SearchSortRegistry`). Clients supply a symbolic public sort key (`UnifiedSearchRequest.sort`), which is resolved to a `SearchSortOption` and validated against all requested `entityTypes`.

| Canonical Sort Key | Accepted Aliases | Supported Entities | OpenSearch Field | Primary Order | Missing Policy | Tie-Breaker |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `relevance` (default) | `relevance`, `relevance_desc`, `score`, `default` | `JOB`, `COMPANY`, `CANDIDATE`, `DOCUMENT` | `_score` | `DESC` | `_last` | `id ASC` |
| `date_desc` | `date_desc`, `recent`, `newest`, `date`, `createdat`, `updatedat` | `JOB`, `COMPANY`, `CANDIDATE`, `DOCUMENT` | `sourceUpdatedAt` | `DESC` | `_last` | `id ASC` |
| `date_asc` | `date_asc`, `oldest`, `createdat_asc`, `updatedat_asc` | `JOB`, `COMPANY`, `CANDIDATE`, `DOCUMENT` | `sourceUpdatedAt` | `ASC` | `_last` | `id ASC` |
| `title_asc` | `title_asc`, `name`, `name_asc`, `title` | `JOB`, `COMPANY`, `CANDIDATE`, `DOCUMENT` | `title.raw` | `ASC` | `_last` | `id ASC` |
| `title_desc` | `title_desc`, `name_desc` | `JOB`, `COMPANY`, `CANDIDATE`, `DOCUMENT` | `title.raw` | `DESC` | `_last` | `id ASC` |
| `salary_desc` | `salary_desc`, `salary_high` | `JOB` | `attributes.salaryMax` | `DESC` | `_last` | `id ASC` |
| `salary_asc` | `salary_asc`, `salary_low` | `JOB` | `attributes.salaryMin` | `ASC` | `_last` | `id ASC` |
| `applicants_desc` | `applicants_desc`, `applicantcount` | `JOB` | `attributes.applicantCount` | `DESC` | `_last` | `id ASC` |
| `experience_desc` | `experience_desc`, `experienceyears` | `CANDIDATE` | `attributes.experienceYears` | `DESC` | `_last` | `id ASC` |
| `experience_asc` | `experience_asc` | `CANDIDATE` | `attributes.experienceYears` | `ASC` | `_last` | `id ASC` |
| `active_jobs_desc` | `active_jobs_desc`, `activejobscount` | `COMPANY` | `attributes.activeJobsCount` | `DESC` | `_last` | `id ASC` |
| `file_size_desc` | `file_size_desc`, `filesize` | `DOCUMENT` | `attributes.fileSize` | `DESC` | `_last` | `id ASC` |
| `file_size_asc` | `file_size_asc` | `DOCUMENT` | `attributes.fileSize` | `ASC` | `_last` | `id ASC` |

---

## 2. Deterministic Tie-Breaking

- Every OpenSearch `SearchRequest` built by `OpenSearchMultiFieldQueryBuilder` attaches two `SortOptions`:
  1. Primary sort (`_score DESC` or `<openSearchFieldPath> <ASC|DESC>` with `missing: "_last"`).
  2. Secondary tie-breaker: `id ASC` (`keyword` canonical document ID).
- Local projection fallback comparators in `DefaultUnifiedSearchExecutionAdapter` and `LocalProjectionSearchEngine` likewise chain `.thenComparing(id ASC)` to guarantee duplicate-free page boundaries when primary scores or sort attributes tie.

