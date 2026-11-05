# MODULE 09: SEARCHABLE FIELD CATALOG

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 09 — Company and Organization Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This catalog enumerates all searchable, filterable, facetable, and stored fields within the `hirrapp_companies_v1` index. It dictates text analysis parameters, ranking weights, keyword normalizers, and query usage scenarios to ensure uniform, high-relevance search across corporate entities.

---

## 2. Field Classification & Behavior Matrix

| Field Path | Target Type | Analyzer / Normalizer | Searchable | Filterable | Facetable | Sortable | Usage Description |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `title` | `text` | `company_name_analyzer` | Yes (Boost: 4.0) | No | No | No | Primary matching on company name (case/accent insensitive, no stop words). |
| `title.raw` | `keyword` | `company_keyword_normalizer` | Yes (Prefix) | Yes | Yes | Yes | Exact match, autocomplete prefix, and alphabetical sorting. |
| `content` | `text` | `company_text_analyzer` | Yes (Boost: 1.0) | No | No | No | Broad full-text search across corporate summary and descriptions. |
| `visibility` | `keyword` | None | No | Yes | No | No | Access control filter (`PUBLIC` vs `COMPANY_INTERNAL`). |
| `companyId` | `keyword` | None | No | Yes | No | No | Tenant partition filter (`companyId = sourceId`). |
| `attributes.industry` | `keyword` | `company_keyword_normalizer` | Yes (Exact) | Yes | Yes | Yes | Industry sector facet (e.g., `Information Technology`, `Healthcare`). |
| `attributes.location` | `text` | `company_name_analyzer` | Yes (Boost: 1.5) | No | No | No | Free-text search on company headquarters or campus cities. |
| `attributes.location.raw` | `keyword`| `company_keyword_normalizer` | Yes (Exact) | Yes | Yes | Yes | Exact city / country filter and location faceting. |
| `attributes.website` | `keyword` | `company_keyword_normalizer` | Yes (Exact) | Yes | No | No | Company URL lookup and verification cross-referencing. |
| `attributes.sizeRange`| `keyword` | `company_keyword_normalizer` | Yes (Exact) | Yes | Yes | Yes | Company headcount bucket filter (e.g., `1000-5000`). |
| `attributes.logoUrl` | `keyword` | None (`"index": false`) | No | No | No | No | Stored UI asset link; completely omitted from inverted index. |
| `attributes.activeJobsCount` | `integer` | None | No | Yes (Range) | Yes | Yes | Requisition volume filter (e.g., hiring now: `activeJobsCount > 0`). |
| `attributes.verified`| `boolean` | None | No | Yes | Yes | No | Verification filter badge (`true` / `false`). |
| `attributes.status` | `keyword` | `company_keyword_normalizer` | No | Yes | Yes | No | Lifecycle status filter (`ACTIVE`, `PENDING`, `SUSPENDED`). |

---

## 3. Query Scenarios & Relevance Tuning

1. **Company Autocomplete & Suggestion**:
   * Target: `title.raw` with prefix queries or edge-n-gram queries, coupled with `attributes.verified: true`.
2. **Corporate Name Search**:
   * Target: `title` (Boost 4.0) combined with `content` (Boost 1.0).
   * Analyzer: `company_name_analyzer` ensures corporate prefixes and common particles (e.g. "The", "of", "and") are retained without being stripped by stop word filters.
3. **Faceted Company Discovery**:
   * Facet fields: `attributes.industry`, `attributes.sizeRange`, `attributes.location.raw`.
   * Live hiring filter: `attributes.activeJobsCount: { "gt": 0 }`.

