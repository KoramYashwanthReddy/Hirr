# MODULE 08: SEARCHABLE FIELD CATALOG

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 08 — Jobs and Job Requisition Search Index  
**Date**: November 2026  

---

## 1. Job Field Catalog Overview

The job search field catalog establishes explicit search, filter, sort, and display capabilities for all fields in the OpenSearch job index `hirrapp_jobs_v1`.

---

## 2. Comprehensive Field Catalog

| Field Name | OpenSearch Type | Analyzer / Normalizer | Searchable | Filterable | Sortable | Facetable | Display | Description & Justification |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `id` | `keyword` | None | No | Yes | No | No | Yes | Deterministic document identity (`job:{sourceId}`). |
| `entityType` | `keyword` | None | No | Yes | No | Yes | Yes | Discriminator (`JOB`). |
| `sourceId` | `long` | None | No | Yes | Yes | No | Yes | Source database primary key (`job_postings.id`). |
| `schemaVersion` | `integer` | None | No | Yes | No | No | Yes | Schema version tracker (baseline 1). |
| `title` | `text` + `raw` | `job_title_analyzer` / `job_keyword_normalizer` | Yes | Yes | Yes | No | Yes | Job position title. Supports stopword-preserving token search and exact sorting. |
| `content` | `text` | `job_text_analyzer` | Yes | No | No | No | No | BM25 retrieval corpus combining title, company, location, department, skills, description. |
| `visibility` | `keyword` | None | No | Yes | No | Yes | Yes | Access tier (`PUBLIC`, `COMPANY_INTERNAL`, `DELETED`). |
| `tenantId` | `keyword` | None | No | Yes | No | No | Yes | System tenant isolation partition key. |
| `companyId` | `keyword` | None | No | Yes | No | Yes | Yes | Foreign key to the employing company; used for tenant routing and scoping. |
| `sourceUpdatedAt` | `date` | `strict_date_optional_time` | No | Yes | Yes | No | Yes | Last modified timestamp from authoritative store. |
| `indexedAt` | `date` | `strict_date_optional_time` | No | Yes | Yes | No | Yes | Freshness validation timestamp. |
| `attributes.companyName` | `text` + `raw` | `job_title_analyzer` / `job_keyword_normalizer` | Yes | Yes | Yes | Yes | Yes | Employing company name. Normalizer supports case-insensitive exact aggregation. |
| `attributes.workMode` | `keyword` | `job_keyword_normalizer` | No | Yes | No | Yes | Yes | `REMOTE`, `HYBRID`, `ONSITE`. Term filtering. |
| `attributes.employmentType` | `keyword` | `job_keyword_normalizer` | No | Yes | No | Yes | Yes | `FULL_TIME`, `PART_TIME`, `CONTRACT`, `INTERNSHIP`. |
| `attributes.experienceLevel`| `keyword` | `job_keyword_normalizer` | No | Yes | No | Yes | Yes | `ENTRY_LEVEL`, `MID_LEVEL`, `SENIOR_LEVEL`, `LEAD`, `EXECUTIVE`. |
| `attributes.department` | `text` + `raw` | `job_title_analyzer` / `job_keyword_normalizer` | Yes | Yes | Yes | Yes | Yes | Hiring department (e.g., Engineering, Sales). |
| `attributes.location` | `text` + `raw` | `job_title_analyzer` / `job_keyword_normalizer` | Yes | Yes | Yes | Yes | Yes | Geographical work location. |
| `attributes.skills` | `keyword` (multi) | `job_keyword_normalizer` | Yes | Yes | No | Yes | Yes | Normalized skill tokens for exact multi-term aggregation and filtering. |
| `attributes.skillsText` | `text` | `job_text_analyzer` | Yes | No | No | No | No | Space-delimited string of skills for fuzzy full-text matching. |
| `attributes.salaryMin` | `integer` | None | No | Yes | Yes | No | Yes | Minimum salary boundary for range queries. |
| `attributes.salaryMax` | `integer` | None | No | Yes | Yes | No | Yes | Maximum salary boundary for range queries. |
| `attributes.currency` | `keyword` | None | No | Yes | No | Yes | Yes | ISO currency code (e.g. `INR`, `USD`). |
| `attributes.easyApply` | `boolean` | None | No | Yes | No | Yes | Yes | Easy Apply indicator flag. |
| `attributes.status` | `keyword` | `job_keyword_normalizer` | No | Yes | No | Yes | Yes | Authoritative status (`ACTIVE`, `DRAFT`, `PAUSED`, `CLOSED`). |
| `attributes.applicantCount` | `integer` | None | No | Yes | Yes | No | Yes | Number of applicants; used for sorting by popularity. |

---

## 3. Prohibited Internal Field Registry

The following fields are strictly excluded from indexing, mappings, and attributes bags:

* **Approval Notes & Workflows**: `approval_notes`, `approved_by`, `approved_at`, `approval_status`.
* **Internal Closure Details**: `close_reason`, `internal_budget_code`, `billing_reference`.
* **Private Recruiter Notes**: `recruiter_notes`, `screening_questions`, `candidate_evaluations`.
* **Authentication Secrets**: Passwords, hashes, tokens, API keys.

