# MODULE 08: CANONICAL JOB DOCUMENT SCHEMA

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 08 — Jobs and Job Requisition Search Index  
**Date**: November 2026  

---

## 1. Schema Overview

The job search document represents an approved, display-safe job posting derived from authoritative PostgreSQL `job_postings`. The document conforms to the canonical `SearchDocumentEnvelope` contract established in Module 06, retaining `schemaVersion = 1`.

---

## 2. Envelope Specification

```json
{
  "id": "job:1001",
  "entityType": "JOB",
  "sourceId": 1001,
  "companyId": 88,
  "tenantId": null,
  "schemaVersion": 1,
  "title": "Lead Cloud Security Architect",
  "content": "Lead Cloud Security Architect FinTech Innovations Hyderabad, India Information Security AWS Zero Trust OpenSearch Kubernetes Lead the zero-trust cloud architecture across enterprise services.",
  "visibility": "PUBLIC",
  "sourceUpdatedAt": "2026-11-01T20:30:00",
  "indexedAt": "2026-11-01T20:45:00",
  "attributes": {
    "companyName": "FinTech Innovations",
    "workMode": "HYBRID",
    "employmentType": "FULL_TIME",
    "experienceLevel": "LEAD",
    "department": "Information Security",
    "location": "Hyderabad, India",
    "skills": ["AWS", "Zero Trust", "OpenSearch", "Kubernetes"],
    "skillsText": "AWS Zero Trust OpenSearch Kubernetes",
    "salaryMin": 4000000,
    "salaryMax": 5500000,
    "currency": "INR",
    "easyApply": true,
    "status": "ACTIVE",
    "applicantCount": 18
  }
}
```

---

## 3. Top-Level Field Definitions

* **`id`** (`keyword`): Composite deterministic document identifier formatted as `job:{sourceId}`.
* **`entityType`** (`keyword`): Enum constant `JOB`.
* **`sourceId`** (`long`): Authoritative primary key from PostgreSQL `job_postings.id`.
* **`companyId`** (`keyword`): Foreign key identifying the employing company/tenant.
* **`tenantId`** (`keyword` / null): Tenant partition key.
* **`schemaVersion`** (`integer`): Baseline schema version `1`.
* **`title`** (`text` + `raw` keyword): Role title (e.g., `Lead Cloud Security Architect`).
* **`content`** (`text`): Unified BM25 text corpus aggregating title, company, location, department, skills, and full description.
* **`visibility`** (`keyword`): `PUBLIC`, `COMPANY_INTERNAL`, `PRIVATE`, or `DELETED`.
* **`sourceUpdatedAt`** (`date`): Last updated or posted timestamp from the source database.
* **`indexedAt`** (`date`): Timestamp when serialized into the search platform.

---

## 4. Structured Attributes Specification

All attributes are encapsulated in the `attributes` object with `"dynamic": "strict"` enforcement:

* **`companyName`** (`text` + `raw` keyword): Display name of the employing company.
* **`workMode`** (`keyword`): `REMOTE`, `HYBRID`, or `ONSITE`.
* **`employmentType`** (`keyword`): `FULL_TIME`, `PART_TIME`, `CONTRACT`, `INTERNSHIP`.
* **`experienceLevel`** (`keyword`): `ENTRY_LEVEL`, `MID_LEVEL`, `SENIOR_LEVEL`, `LEAD`, `EXECUTIVE`.
* **`department`** (`text` + `raw` keyword): Organizational department.
* **`location`** (`text` + `raw` keyword): Geographical workplace or office location.
* **`skills`** (`keyword` array): Normalized lowercase array of required skills used for exact-match multi-term facet filtering.
* **`skillsText`** (`text`): Whitespace-delimited concatenation of skills for fuzzy full-text retrieval.
* **`salaryMin`** / **`salaryMax`** (`integer`): Validated compensation boundaries for range filters.
* **`currency`** (`keyword`): ISO currency code (default: `INR`).
* **`easyApply`** (`boolean`): One-click quick apply availability flag.
* **`status`** (`keyword`): Authoritative lifecycle state (`ACTIVE`, `DRAFT`, `PAUSED`, `CLOSED`, etc.).
* **`applicantCount`** (`integer`): Number of received applications (used for sorting / popularity).

