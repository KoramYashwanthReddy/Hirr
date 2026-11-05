# MODULE 07: OPENSEARCH MAPPING AND ANALYZERS

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 07 — People and Candidate Search Index  
**Date**: November 2026  

---

## 1. Index Settings & Sharding

The candidate search index `hirrapp_candidates_v1` is configured with deterministic shard counts, replica topology, and custom text analysis:

```json
{
  "settings": {
    "index": {
      "number_of_shards": 1,
      "number_of_replicas": 0,
      "analysis": {
        "normalizer": {
          "candidate_keyword_normalizer": {
            "type": "custom",
            "char_filter": [],
            "filter": ["lowercase", "asciifolding"]
          }
        },
        "analyzer": {
          "candidate_text_analyzer": {
            "type": "custom",
            "tokenizer": "standard",
            "filter": ["lowercase", "asciifolding", "stop"]
          },
          "candidate_name_analyzer": {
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

## 2. Analysis Rationale

### A. `candidate_keyword_normalizer`
* **Target Fields**: `title.raw`, `attributes.skills`, `attributes.location.raw`, `attributes.headline.raw`, `attributes.currentCompany.raw`.
* **Purpose**: Performs case-insensitive and diacritic-insensitive exact filtering and term aggregation. For example, filtering by `skills: "java"` matches `Java`, `JAVA`, and `java` uniformly without breaking the keyword into individual tokens.

### B. `candidate_name_analyzer`
* **Target Fields**: `title` (candidate full name), `attributes.currentCompany`, `attributes.location`.
* **Purpose**: Standard tokenization with lowercase and asciifolding, but **omitting English stop words**. This ensures names like "Will", "May", or "Rob" are never discarded by stop-word filters.

### C. `candidate_text_analyzer`
* **Target Fields**: `content`, `attributes.headline`, `attributes.skillsText`.
* **Purpose**: Full-text BM25 tokenization with lowercase, asciifolding, and stop-word filtering for relevant free-text document scoring and snippet highlighting.

---

## 3. Dynamic Mapping Enforcement

* **Root Dynamic Policy**: `"dynamic": "strict"`. Any attempt to index top-level fields not declared in the mapping immediately throws a `strict_dynamic_mapping_exception`.
* **Attributes Dynamic Policy**: `"dynamic": "strict"`. Attributes cannot accept arbitrary unvalidated JSON properties, safeguarding the index against schema drift and accidental PII leakage.

