# MODULE 10: SEARCHABLE FIELD CATALOG

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 10 — Recruitment Content and Document Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This field catalog establishes explicit search, filter, sort, and display capabilities for all fields in the OpenSearch recruitment documents index `hirrapp_documents_v1`.

---

## 2. Field Classification & Capability Matrix

| Field Path | Target Type | Analyzer / Normalizer | Searchable | Filterable | Facetable | Sortable | Usage Description |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `title` | `text` | `document_name_analyzer` | Yes (Boost: 3.0) | No | No | No | Primary matching on document title or descriptive name. |
| `title.raw` | `keyword` | `document_keyword_normalizer` | Yes (Prefix) | Yes | Yes | Yes | Exact match and alphabetical sorting on document titles. |
| `content` | `text` | `document_text_analyzer` | Yes (Boost: 1.0) | No | No | No | Full-text search across title, category, filename, and content summary. |
| `visibility` | `keyword` | None | No | Yes | No | No | Access control filter (`PUBLIC` vs `COMPANY_INTERNAL`). |
| `companyId` | `keyword` | None | No | Yes | No | No | Multi-tenant company partition filter. |
| `attributes.documentCategory` | `keyword` | `document_keyword_normalizer` | Yes (Exact) | Yes | Yes | Yes | Category facet (e.g., `RESUME`, `QUALIFICATION_CERTIFICATE`). |
| `attributes.originalFilename` | `text` | `document_name_analyzer` | Yes (Boost: 1.5) | No | No | No | Free-text search on uploaded file names (e.g., `resume.pdf`). |
| `attributes.originalFilename.raw` | `keyword`| `document_keyword_normalizer` | Yes (Exact) | Yes | No | Yes | Exact file name matching and sorting. |
| `attributes.mimeType` | `keyword` | `document_keyword_normalizer` | Yes (Exact) | Yes | Yes | No | File format filter (e.g., `application/pdf`, `image/png`). |
| `attributes.fileSize` | `long` | None | No | Yes (Range) | Yes | Yes | File size range filter (e.g., `< 5MB`). |
| `attributes.fileChecksum` | `keyword` | None (`"index": false`) | No | No | No | No | Stored cryptographic SHA-256 hash for deduplication/verification. |
| `attributes.verificationStatus` | `keyword`| `document_keyword_normalizer` | Yes (Exact) | Yes | Yes | No | Verification state filter (`UNVERIFIED`, `VERIFIED`, `REJECTED`). |
| `attributes.candidateId` | `long` | None | No | Yes | No | No | Foreign key linking document to candidate profile. |
| `attributes.applicationId` | `long` | None | No | Yes | No | No | Foreign key linking document to recruitment application. |
| `attributes.ownerId` | `long` | None | No | Yes | No | No | User ID of the uploading candidate or recruiter. |
| `attributes.isActive` | `boolean` | None | No | Yes | Yes | No | Operational status filter (`true` = active, `false` = deleted). |
| `attributes.isPublic` | `boolean` | None | No | Yes | Yes | No | Public discoverability flag. |

---

## 3. Query Scenarios & Relevance Tuning

1. **Document Name & Title Search**:
   * Target: `title` (Boost 3.0) and `attributes.originalFilename` (Boost 1.5) combined with `content` (Boost 1.0).
   * Analyzer: `document_name_analyzer` ensures underscores, dots, and file extensions are parsed cleanly without stop-word stripping.
2. **Category & Status Facets**:
   * Facet fields: `attributes.documentCategory`, `attributes.verificationStatus`, `attributes.mimeType`.
3. **Application & Hiring Team Retrieval**:
   * Scoped queries filter by `attributes.applicationId: {id}` or `attributes.candidateId: {id}` inside authenticated recruiter context.

