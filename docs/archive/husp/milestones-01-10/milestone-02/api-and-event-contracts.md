# Hirr Unified Search Platform (HUSP) — Module 02: API & Event Contracts

## 1. Document Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 02: Enterprise Search Architecture and Service Boundaries
* **Status**: Complete & Verified Architecture Baseline
* **Target Path**: `docs/husp/module-02/MODULE_02_API_AND_EVENT_CONTRACTS.md`

---

## 2. Canonical Contracts Specification

This document defines the formal data contracts, DTO schemas, and event payloads that govern communication across HUSP boundaries. These contracts provide the exact structural specifications for implementation in subsequent roadmap modules.

---

### Contract 1: Universal Search Request Contract
* **Owner**: Search API Boundary (`hyrrapp-search-service`)
* **Consumers**: Client Frontend (`husp-search-client.js`), Internal Microservices
* **Implementing Module**: Module 22
* **Schema Definition**:
  ```json
  {
    "q": "Senior Java Developer",
    "domain": "ALL",
    "page": 0,
    "size": 20,
    "sort": "RELEVANCE",
    "filters": {
      "locations": ["Bengaluru", "Remote"],
      "workModes": ["REMOTE", "HYBRID"],
      "employmentTypes": ["FULL_TIME"],
      "experienceLevels": ["SENIOR", "LEAD"],
      "salaryMin": 1500000,
      "salaryMax": 3500000,
      "skills": ["Java", "Spring Boot", "Kafka"],
      "companyIds": [42, 99]
    }
  }
  ```
* **Validation Rules**:
  - `q`: Max length 255 characters; sanitized against Lucene injection syntax.
  - `page`: Minimum 0, default 0. Deep paging clamped to max 100 pages.
  - `size`: Minimum 1, maximum 100, default 20.
  - `sort`: Enum (`RELEVANCE`, `DATE_DESC`, `SALARY_DESC`, `SALARY_ASC`).

---

### Contract 2: Universal Search Response Contract
* **Owner**: Search API Boundary (`hyrrapp-search-service`)
* **Consumers**: Client Frontend (`husp-search-client.js`)
* **Implementing Module**: Module 22
* **Schema Definition**:
  ```json
  {
    "success": true,
    "message": "Search executed successfully",
    "data": {
      "query": "Senior Java Developer",
      "tookMs": 28,
      "totalHits": 142,
      "page": 0,
      "size": 20,
      "totalPages": 8,
      "degraded": false,
      "results": [
        {
          "id": "1001",
          "domain": "JOB",
          "title": "Senior Java Backend Engineer",
          "companyName": "TechCorp Global",
          "companyId": 42,
          "companyLogoUrl": "/assets/logos/techcorp.svg",
          "location": "Bengaluru, India",
          "workMode": "HYBRID",
          "employmentType": "FULL_TIME",
          "experienceLevel": "SENIOR",
          "salaryMin": 2400000,
          "salaryMax": 3200000,
          "currency": "INR",
          "skills": ["Java", "Spring Boot", "OpenSearch", "Kafka"],
          "score": 4.82,
          "postedAt": "2026-10-28T09:30:00Z",
          "easyApply": true,
          "applicantCount": 14
        }
      ],
      "facets": {
        "workModes": [
          {"key": "HYBRID", "count": 68},
          {"key": "REMOTE", "count": 45},
          {"key": "ON_SITE", "count": 29}
        ],
        "experienceLevels": [
          {"key": "SENIOR", "count": 85},
          {"key": "LEAD", "count": 32},
          {"key": "MID", "count": 25}
        ],
        "salaryBounds": {
          "min": 1200000,
          "max": 4500000
        }
      }
    },
    "timestamp": "2026-11-01T20:00:00Z"
  }
  ```

---

### Contract 3: Autocomplete & Typeahead Suggestion Contract
* **Owner**: Search API Boundary (`hyrrapp-search-service`)
* **Consumers**: Global Topbar Search Input (`topbar.js`)
* **Implementing Module**: Module 29 & Module 30
* **Endpoint**: `GET /api/v1/search/suggestions?prefix={term}&limit=10`
* **Schema Definition**:
  ```json
  {
    "success": true,
    "data": {
      "prefix": "postg",
      "suggestions": [
        {"text": "PostgreSQL Database Administrator", "category": "JOB", "score": 9.5},
        {"text": "PostgreSQL", "category": "SKILL", "score": 8.7},
        {"text": "Postgrest Inc.", "category": "COMPANY", "score": 6.2}
      ]
    }
  }
  ```

---

### Contract 4: Search Projections Document Contracts

#### 4.1 `JobSearchDocument` (Index: `husp_jobs_v1`)
* **Implementing Module**: Module 16
```json
{
  "id": 1001,
  "title": "Senior Java Backend Engineer",
  "company_name": "TechCorp Global",
  "company_id": 42,
  "company_logo_url": "/assets/logos/techcorp.svg",
  "location": "Bengaluru, India",
  "work_mode": "HYBRID",
  "employment_type": "FULL_TIME",
  "experience_level": "SENIOR",
  "department": "Engineering",
  "skills": ["Java", "Spring Boot", "Kafka", "PostgreSQL"],
  "salary_min": 2400000,
  "salary_max": 3200000,
  "currency": "INR",
  "description": "We are seeking a senior backend engineer to build enterprise systems...",
  "status": "ACTIVE",
  "posted_at": "2026-10-28T09:30:00Z",
  "expires_at": "2026-11-28T09:30:00Z",
  "easy_apply": true,
  "applicant_count": 14,
  "verified_employer": true
}
```

#### 4.2 `CandidateSearchDocument` (Index: `husp_candidates_v1` — Strictly Masked)
* **Implementing Module**: Module 17
```json
{
  "user_id": 501,
  "full_name": "Arjun Sharma",
  "headline": "Lead Distributed Systems Architect",
  "location_city": "Bengaluru",
  "location_country": "India",
  "skills": ["Java", "OpenSearch", "Distributed Systems", "Kubernetes"],
  "years_of_experience": 11,
  "current_company": "Enterprise Tech Corp",
  "current_title": "Staff Engineer",
  "avatar_url": "/data/avatars/user_501.png",
  "is_open_to_work": true,
  "searchable": true
}
```
*Note*: Sensitive personal contact data is strictly excluded from the document schema.

---

### Contract 5: Domain Ingestion Event Contracts

#### 5.1 `JobPostingPublishedEvent` (Kafka Topic: `search-job-events`)
* **Producer**: Authoritative Jobs Service (`modules.jobs`)
* **Consumer**: `hyrrapp-search-service`
* **Implementing Module**: Module 09 & Module 16
```json
{
  "eventId": "evt_job_pub_8829104",
  "eventType": "JOB_POSTING_PUBLISHED",
  "aggregateId": "1001",
  "aggregateType": "JOB_POSTING",
  "timestamp": "2026-10-28T09:30:00Z",
  "version": 1,
  "traceContext": {
    "traceparent": "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01",
    "correlationId": "corr_req_998124"
  },
  "payload": {
    "id": 1001,
    "companyId": 42,
    "title": "Senior Java Backend Engineer",
    "companyName": "TechCorp Global",
    "location": "Bengaluru, India",
    "workMode": "HYBRID",
    "employmentType": "FULL_TIME",
    "experienceLevel": "SENIOR",
    "department": "Engineering",
    "skills": ["Java", "Spring Boot", "Kafka"],
    "salaryMin": 2400000,
    "salaryMax": 3200000,
    "currency": "INR",
    "description": "We are seeking...",
    "status": "ACTIVE",
    "postedAt": "2026-10-28T09:30:00Z",
    "expiresAt": "2026-11-28T09:30:00Z"
  }
}
```

#### 5.2 `EntityDeletedEvent` (Kafka Topic: `search-domain-events`)
* **Producer**: Any Authoritative Domain Service (GDPR / Purge)
* **Consumer**: `hyrrapp-search-service`
* **Implementing Module**: Module 40
```json
{
  "eventId": "evt_del_449102",
  "eventType": "ENTITY_DELETED",
  "aggregateId": "501",
  "aggregateType": "CANDIDATE_PROFILE",
  "timestamp": "2026-11-01T20:01:00Z",
  "version": 4,
  "payload": {
    "entityId": 501,
    "reason": "GDPR_RIGHT_TO_BE_FORGOTTEN",
    "hardPurge": true
  }
}
```

---

### Contract 6: Error Response Contract (RFC 7807 Aligned)
* **Owner**: Search API Boundary
* **Consumers**: All Client Applications
* **Implementing Module**: Module 22
```json
{
  "success": false,
  "message": "Invalid search parameters supplied",
  "errorCode": "SEARCH_PARAM_INVALID",
  "timestamp": "2026-11-01T20:00:00Z",
  "errors": [
    {
      "field": "size",
      "rejectedValue": 500,
      "message": "Page size cannot exceed 100 results"
    }
  ]
}
```

---

### Contract 7: Index Versioning & Alias Migration Contract
* **Owner**: Index Management Boundary
* **Implementing Module**: Module 20
* **Conventions**:
  - Physical index name: `husp_<domain>_v<version>` (e.g. `husp_jobs_v1`, `husp_jobs_v2`).
  - Search read alias: `husp_<domain>_active` (e.g. `husp_jobs_active`).
  - Ingestion write alias: `husp_<domain>_write` (e.g. `husp_jobs_write`).
  - Atomic Alias Swap Request:
    ```json
    POST /_aliases
    {
      "actions": [
        {"remove": {"index": "husp_jobs_v1", "alias": "husp_jobs_active"}},
        {"add":    {"index": "husp_jobs_v2", "alias": "husp_jobs_active"}}
      ]
    }
    ```

