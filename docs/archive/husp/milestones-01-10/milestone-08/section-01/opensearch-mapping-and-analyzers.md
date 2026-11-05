# MODULE 08: OPENSEARCH MAPPING AND ANALYZERS

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 08 — Jobs and Job Requisition Search Index  
**Date**: November 2026  

---

## 1. Index Settings & Sharding

The job search index `hirrapp_jobs_v1` is configured with deterministic shard counts, replica topology, and custom text analysis:

```json
{
  "settings": {
    "index": {
      "number_of_shards": 1,
      "number_of_replicas": 0,
      "analysis": {
        "normalizer": {
          "job_keyword_normalizer": {
            "type": "custom",
            "char_filter": [],
            "filter": ["lowercase", "asciifolding"]
          }
        },
        "analyzer": {
          "job_text_analyzer": {
            "type": "custom",
            "tokenizer": "standard",
            "filter": ["lowercase", "asciifolding", "stop"]
          },
          "job_title_analyzer": {
            "type": "custom",
            "tokenizer": "standard",
            "filter": ["lowercase", "asciifolding"]
          }
        }
      }
    }
  }
}
```

---

## 2. Analysis Strategy & Rationale

### A. `job_keyword_normalizer`
* **Target Fields**: `title.raw`, `attributes.companyName.raw`, `attributes.location.raw`, `attributes.department.raw`, `attributes.skills`, `attributes.workMode`, `attributes.employmentType`, `attributes.experienceLevel`, `attributes.status`.
* **Purpose**: Performs lowercase and diacritic-insensitive normalization on exact keyword values. Guarantees that filtering by `workMode: "remote"` matches `REMOTE`, `Remote`, and `remote` without full-text tokenizer overhead.

### B. `job_title_analyzer`
* **Target Fields**: `title`, `attributes.companyName`, `attributes.department`, `attributes.location`.
* **Purpose**: Performs word tokenization with lowercase and asciifolding, but **omits English stop words**. This preserves essential grammatical tokens in job titles (e.g., "Director **of** Engineering", "Head **of** Product", "Software Engineer **in** Test").

### C. `job_text_analyzer`
* **Target Fields**: `content`, `attributes.skillsText`.
* **Purpose**: Comprehensive BM25 search corpus analyzer with stop words and asciifolding for free-text search relevance across job descriptions and responsibilities.

---

## 3. Dynamic Mapping Enforcement

* **Root Dynamic Policy**: `"dynamic": "strict"`. Any top-level field not explicitly declared in `properties` causes an immediate rejection.
* **Attributes Dynamic Policy**: `"dynamic": "strict"`. The `attributes` map enforces explicit property declarations, preventing accidental indexing of internal notes or unvetted entity fields.

