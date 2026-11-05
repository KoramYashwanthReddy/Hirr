# MODULE 07: SEARCHABLE FIELD CATALOG

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 07 — People and Candidate Search Index  
**Date**: November 2026  

---

## 1. Candidate Field Catalog Overview

The candidate search field catalog establishes explicit capabilities (full-text search, exact filtering, numerical sorting, or display-only presentation) for all properties in the OpenSearch candidate index `hirrapp_candidates_v1`.

---

## 2. Comprehensive Field Catalog

| Field Name | OpenSearch Type | Analyzer / Normalizer | Searchable | Filterable | Sortable | Facetable | Display | Description & Justification |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `id` | `keyword` | None | No | Yes | No | No | Yes | Deterministic document identity (`candidate:{sourceId}`). |
| `entityType` | `keyword` | None | No | Yes | No | Yes | Yes | Discriminator (`CANDIDATE`). |
| `sourceId` | `long` | None | No | Yes | Yes | No | Yes | Source database primary key. |
| `schemaVersion` | `integer` | None | No | Yes | No | No | Yes | Schema version tracker (baseline 1). |
| `title` | `text` + `raw` | `candidate_name_analyzer` / `candidate_keyword_normalizer` | Yes | Yes | Yes | No | Yes | Candidate full name. Supports fuzzy token search and exact case-insensitive sorting. |
| `content` | `text` | `candidate_text_analyzer` | Yes | No | No | No | No | BM25 retrieval corpus combining name, headline, skills, and employer. |
| `visibility` | `keyword` | None | No | Yes | No | Yes | Yes | Access tier (`PUBLIC`, `PRIVATE`, `COMPANY_INTERNAL`, `DELETED`). |
| `tenantId` | `keyword` | None | No | Yes | No | No | Yes | Tenant isolation partition key. |
| `companyId` | `keyword` | None | No | Yes | No | No | Yes | Owning company partition key (null for global candidates). |
| `sourceUpdatedAt` | `date` | `strict_date_optional_time` | No | Yes | Yes | No | Yes | Source database mutation timestamp. |
| `indexedAt` | `date` | `strict_date_optional_time` | No | Yes | Yes | No | Yes | Indexing timestamp for freshness validation. |
| `attributes.userId` | `long` | None | No | Yes | No | No | Yes | User account reference. |
| `attributes.headline` | `text` + `raw` | `candidate_text_analyzer` / `candidate_keyword_normalizer` | Yes | Yes | Yes | No | Yes | Professional headline/title. |
| `attributes.location` | `text` + `raw` | `candidate_name_analyzer` / `candidate_keyword_normalizer` | Yes | Yes | Yes | Yes | Yes | Geographic location. Normalizer enables case-insensitive faceted filtering. |
| `attributes.skills` | `keyword` (multi) | `candidate_keyword_normalizer` | Yes | Yes | No | Yes | Yes | Normalized skill tokens for exact multi-term aggregation. |
| `attributes.skillsText` | `text` | `candidate_text_analyzer` | Yes | No | No | No | No | Space-delimited string of skills for fuzzy full-text matching. |
| `attributes.experienceYears`| `integer` | None | No | Yes | Yes | Yes | Yes | Total calculated years of relevant experience. Supports range queries (`>= 5`). |
| `attributes.currentCompany` | `text` + `raw` | `candidate_name_analyzer` / `candidate_keyword_normalizer` | Yes | Yes | Yes | Yes | Yes | Most recent employing company. |
| `attributes.avatarUrl` | `keyword` | `index: false` | No | No | No | No | Yes | Unindexed avatar URL for UI rendering. |
| `attributes.publicProfile` | `boolean` | None | No | Yes | No | Yes | Yes | Candidate profile visibility flag. |
| `attributes.searchable` | `boolean` | None | No | Yes | No | Yes | Yes | Candidate search eligibility flag. |

---

## 3. Prohibited Field Registry

The following fields are strictly excluded from indexing, mappings, and attributes bags:

* **Authentication Credentials**: `password`, `password_hash`, `salt`, `token`, `jwt`, `api_key`.
* **Personal Direct Contact**: `phone_number`, `personal_email`, `street_address`.
* **Government Identifiers**: `ssn`, `national_id`, `passport_number`, `tax_id`.
* **Demographic Privacy**: `date_of_birth`, `gender`, `marital_status`, `religion`.
* **Confidential Financials**: `current_salary`, `expected_salary`, `compensation`.
* **Internal Feedback**: `interviewer_notes`, `screening_notes`, `rejection_reasons`.

