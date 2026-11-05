# MODULE 39 — ELASTICSEARCH INDEXING & DATA CONSISTENCY

## 1. Index Architecture & Document Models

The Search Service manages three distinct Elasticsearch index projections designed for full-text relevance, fast faceted filtering, and autocomplete token matching:

### 1.1 `hyrr_jobs_search_v1`
```json
{
  "settings": {
    "number_of_shards": 2,
    "number_of_replicas": 1,
    "analysis": {
      "analyzer": {
        "job_text_analyzer": {
          "type": "custom",
          "tokenizer": "standard",
          "filter": ["lowercase", "asciifolding", "stop", "snowball"]
        },
        "autocomplete_analyzer": {
          "type": "custom",
          "tokenizer": "edge_ngram_tokenizer",
          "filter": ["lowercase", "asciifolding"]
        }
      },
      "tokenizer": {
        "edge_ngram_tokenizer": {
          "type": "edge_ngram",
          "min_gram": 2,
          "max_gram": 15,
          "token_chars": ["letter", "digit"]
        }
      }
    }
  },
  "mappings": {
    "properties": {
      "id": { "type": "long" },
      "title": {
        "type": "text",
        "analyzer": "job_text_analyzer",
        "fields": {
          "suggest": { "type": "text", "analyzer": "autocomplete_analyzer" },
          "keyword": { "type": "keyword" }
        }
      },
      "companyName": {
        "type": "text",
        "analyzer": "job_text_analyzer",
        "fields": { "keyword": { "type": "keyword" } }
      },
      "companyId": { "type": "long" },
      "location": {
        "type": "text",
        "fields": { "keyword": { "type": "keyword" } }
      },
      "workMode": { "type": "keyword" },
      "employmentType": { "type": "keyword" },
      "experienceLevel": { "type": "keyword" },
      "department": { "type": "keyword" },
      "skills": {
        "type": "text",
        "analyzer": "job_text_analyzer",
        "fields": { "keyword": { "type": "keyword" } }
      },
      "salaryMin": { "type": "integer" },
      "salaryMax": { "type": "integer" },
      "currency": { "type": "keyword" },
      "description": { "type": "text", "analyzer": "job_text_analyzer" },
      "status": { "type": "keyword" },
      "postedAt": { "type": "date" },
      "easyApply": { "type": "boolean" },
      "applicantCount": { "type": "integer" }
    }
  }
}
```

### 1.2 `hyrr_companies_search_v1`
```json
{
  "mappings": {
    "properties": {
      "id": { "type": "long" },
      "name": {
        "type": "text",
        "fields": { "keyword": { "type": "keyword" } }
      },
      "industry": { "type": "keyword" },
      "location": {
        "type": "text",
        "fields": { "keyword": { "type": "keyword" } }
      },
      "description": { "type": "text" },
      "website": { "type": "keyword" },
      "sizeRange": { "type": "keyword" },
      "logoUrl": { "type": "keyword", "index": false },
      "activeJobsCount": { "type": "integer" },
      "verified": { "type": "boolean" },
      "status": { "type": "keyword" }
    }
  }
}
```

### 1.3 `hyrr_candidates_search_v1`
```json
{
  "mappings": {
    "properties": {
      "id": { "type": "long" },
      "userId": { "type": "long" },
      "fullName": {
        "type": "text",
        "fields": { "keyword": { "type": "keyword" } }
      },
      "headline": { "type": "text" },
      "location": { "type": "text" },
      "skills": {
        "type": "text",
        "fields": { "keyword": { "type": "keyword" } }
      },
      "experienceYears": { "type": "integer" },
      "currentCompany": { "type": "text" },
      "avatarUrl": { "type": "keyword", "index": false },
      "publicProfile": { "type": "boolean" },
      "searchable": { "type": "boolean" }
    }
  }
}
```

---

## 2. Ingestion & Event Consistency

* **Asynchronous Topic Subscriptions**:
  * `jobs.events`: Ingests `JobPostingPublishedEvent`, `JobPostingUpdatedEvent`, `JobPostingClosedEvent`.
  * `companies.events`: Ingests `CompanyCreatedEvent`, `CompanyUpdatedEvent`, `CompanyVerifiedEvent`.
  * `profiles.events`: Ingests `ProfileUpdatedEvent`, `PrivacySettingsChangedEvent`.
* **Idempotent Ingestion**:
  * Every event is recorded in the `search_inbox_events` table before processing.
  * Duplicate event IDs are skipped with an audit log line, preventing out-of-order race conditions from corrupting search projections.
* **Deletion Lifecycle**:
  * When a job is closed or expired, its status is updated to `CLOSED` in the projection index.
  * Queries filter strictly on `status = 'ACTIVE'`, ensuring closed jobs disappear immediately from candidate searches without destructive database deletes.

---

## 3. Reindexing & Zero-Downtime Index Aliases

1. **Reindexing Command**:
   `POST /internal/v1/search/reindex` with JSON payload `{"entityType": "ALL"}`.
2. **Blue-Green Index Switching**:
   * Create new versioned index: `hyrr_jobs_search_v2`.
   * Stream documents from authoritative data projections in bounded batches (50 items/batch).
   * Update Elasticsearch alias `hyrr_jobs_search` atomically from `v1` to `v2`.
   * Preserves historical indices for immediate rollback if validation metrics detect an anomaly.
