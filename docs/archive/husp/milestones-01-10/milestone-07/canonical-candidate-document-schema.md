# MODULE 07: CANONICAL CANDIDATE DOCUMENT SCHEMA

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 07 — People and Candidate Search Index  
**Date**: November 2026  

---

## 1. Schema Overview

The candidate search document represents an approved, display-safe, full-text searchable candidate profile derived from authoritative user profile entities. The document conforms to the canonical `SearchDocumentEnvelope` contract established in Module 06, retaining `schemaVersion = 1`.

---

## 2. Envelope Specification

```json
{
  "id": "candidate:777",
  "entityType": "CANDIDATE",
  "sourceId": 777,
  "companyId": null,
  "tenantId": null,
  "schemaVersion": 1,
  "title": "Sarah Connor",
  "snippet": "Principal Distributed Systems Engineer",
  "content": "Sarah Connor Principal Distributed Systems Engineer Java Kafka OpenSearch Distributed Systems Cyberdyne Systems Seattle, WA, USA",
  "visibility": "PUBLIC",
  "sourceUpdatedAt": "2026-11-01T20:30:00",
  "indexedAt": "2026-11-01T20:45:00",
  "attributes": {
    "userId": 101,
    "headline": "Principal Distributed Systems Engineer",
    "location": "Seattle, WA, USA",
    "skills": ["Java", "Kafka", "OpenSearch", "Distributed Systems"],
    "skillsText": "Java Kafka OpenSearch Distributed Systems",
    "experienceYears": 12,
    "currentCompany": "Cyberdyne Systems",
    "avatarUrl": "https://assets.hirrapp.com/avatars/777.png",
    "publicProfile": true,
    "searchable": true
  }
}
```

---

## 3. Top-Level Field Definitions

* **`id`** (`keyword`): Composite deterministic document identifier formatted as `candidate:{sourceId}`.
* **`entityType`** (`keyword`): Enum constant `CANDIDATE`.
* **`sourceId`** (`long`): Authoritative primary key from PostgreSQL `user_profiles.id` / `search_candidate_projections.id`.
* **`companyId`** (`keyword` / null): Null for independent platform candidates; populated only if the candidate is restricted to a private company talent pool.
* **`tenantId`** (`keyword` / null): Tenant partition key.
* **`schemaVersion`** (`integer`): Baseline schema version `1`.
* **`title`** (`text` + `raw` keyword): Candidate full name (`first_name` + `last_name`). Defaults to `Anonymous Candidate` if empty.
* **`snippet`** (`text`): Professional headline extracted for hit summary display.
* **`content`** (`text`): Aggregated full-text corpus combining name, headline, skills, current employer, and location for comprehensive BM25 matching.
* **`visibility`** (`keyword`): `PUBLIC`, `COMPANY_INTERNAL`, `PRIVATE`, or `DELETED`.
* **`sourceUpdatedAt`** (`date`): Timestamp of the last authoritative mutation in the primary database.
* **`indexedAt`** (`date`): Timestamp when the document was serialized into the search platform.

---

## 4. Structured Attributes Specification

All attributes are encapsulated in the `attributes` object with `"dynamic": "strict"` enforcement:

* **`userId`** (`long`): User account identifier.
* **`headline`** (`text` + `raw` keyword): Professional headline.
* **`location`** (`text` + `raw` keyword): City, state, country.
* **`skills`** (`keyword` array): Normalized lowercase array of professional skills used for exact-match multi-term facet filtering.
* **`skillsText`** (`text`): Whitespace-delimited concatenation of skills for fuzzy full-text retrieval.
* **`experienceYears`** (`integer`): Calculated total years of relevant professional experience.
* **`currentCompany`** (`text` + `raw` keyword): Name of the current employing organization.
* **`avatarUrl`** (`keyword`, `index: false`): Unindexed profile photo URL for rendering search result cards.
* **`publicProfile`** (`boolean`): Candidate public profile toggle.
* **`searchable`** (`boolean`): Candidate search discovery toggle.

