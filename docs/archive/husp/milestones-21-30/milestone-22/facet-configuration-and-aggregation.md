# Module 22 — Facet Configuration and Aggregation

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 22 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Approved Facet Registry (`SearchFacetRegistry`)

All facets are registered in `SearchFacetRegistry` (`com.hyrrapp.search.navigation.SearchFacetRegistry`). Clients request up to `10` facets via `UnifiedSearchRequest.facets`.

| Public Facet Key | Display Label | Applicable Entities | OpenSearch Field | Max Buckets | Privacy Classification |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `workMode` | Work Mode | `JOB` | `attributes.workMode` | `10` | `PUBLIC` |
| `employmentType` | Employment Type | `JOB` | `attributes.employmentType` | `10` | `PUBLIC` |
| `experienceLevel` | Experience Level | `JOB` | `attributes.experienceLevel` | `10` | `PUBLIC` |
| `location` | Location | `JOB`, `COMPANY`, `CANDIDATE` | `attributes.location.raw` | `15` | `PUBLIC` (`JOB`/`COMPANY`), `RECRUITER_VISIBLE` (`CANDIDATE`) |
| `department` | Department | `JOB` | `attributes.department.raw` | `15` | `PUBLIC` |
| `company` | Company | `JOB` | `attributes.companyName.raw` | `15` | `PUBLIC` |
| `skills` | Skills | `JOB`, `CANDIDATE` | `attributes.skills` | `20` | `PUBLIC` (`JOB`), `RECRUITER_VISIBLE` (`CANDIDATE`) |
| `industry` | Industry | `COMPANY` | `attributes.industry` | `15` | `PUBLIC` |
| `sizeRange` | Company Size | `COMPANY` | `attributes.sizeRange` | `10` | `PUBLIC` |
| `documentCategory` | Document Category | `DOCUMENT` | `attributes.documentCategory` | `10` | `TENANT_RESTRICTED` |
| `verificationStatus` | Verification Status | `DOCUMENT` | `attributes.verificationStatus` | `10` | `TENANT_RESTRICTED` |
| `mimeType` | MIME Type | `DOCUMENT` | `attributes.mimeType` | `10` | `TENANT_RESTRICTED` |

---

## 2. Filtered-Result-Set Aggregation Strategy

- Each facet uses a bounded OpenSearch `terms` aggregation (`size = min(def.maxBuckets, 20)`) attached directly to the domain's `SearchRequest`.
- Because the aggregation is scoped to `SearchRequest.query` (`rootBoolQuery`), **facet bucket counts reflect the exact filtered, visibility-constrained, and tenant-isolated result set** (`Filtered-Result-Set` strategy).
- Empty or zero-count buckets are excluded, and if OpenSearch fails to return a requested facet aggregation, `OpenSearchMultiFieldRetrievalEngine` throws `SearchExecutionUnavailableException` rather than misreporting a failed aggregation as an empty facet.

