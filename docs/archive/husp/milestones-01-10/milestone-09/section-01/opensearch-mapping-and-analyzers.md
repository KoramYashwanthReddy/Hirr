# MODULE 09: OPENSEARCH MAPPING AND ANALYZERS

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 09 — Company and Organization Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This specification documents the text analysis pipeline, tokenizers, normalizers, and indexing settings configured for the `hirrapp_companies_v1` index. The configuration is optimized for accurate corporate name matching, diacritics folding, exact casing normalization, and high-precision BM25 full-text discovery.

---

## 2. Text Analysis Pipeline Specification

```json
"analysis": {
  "normalizer": {
    "company_keyword_normalizer": {
      "type": "custom",
      "char_filter": [],
      "filter": [
        "lowercase",
        "asciifolding"
      ]
    }
  },
  "analyzer": {
    "company_text_analyzer": {
      "type": "custom",
      "tokenizer": "standard",
      "filter": [
        "lowercase",
        "asciifolding",
        "stop"
      ]
    },
    "company_name_analyzer": {
      "type": "custom",
      "tokenizer": "standard",
      "filter": [
        "lowercase",
        "asciifolding"
      ]
    }
  }
}
```

---

## 3. Analyzer & Normalizer Technical Breakdown

### 1. `company_name_analyzer`
* **Tokenizer**: `standard`
* **Token Filters**: `lowercase`, `asciifolding`
* **Critical Design Choice (No Stop Words)**:
  * Company names frequently include common prepositions and articles (e.g., *"The Company of Engineers"*, *"Bank of America"*, *"Up and Away Ltd"*).
  * Removing stop words from names causes destructive token loss where queries for "The Company" would match only "Company".
  * `company_name_analyzer` preserves every token verbatim while applying lowercase and diacritics folding (e.g., `Société` $\rightarrow$ `societe`).

### 2. `company_text_analyzer`
* **Tokenizer**: `standard`
* **Token Filters**: `lowercase`, `asciifolding`, `stop`
* **Purpose**: Applied to the broad `content` corpus (company mission, descriptions, culture summaries). It filters out English stop words to compress inverted indices and maximize BM25 term frequency signals on substantive keywords.

### 3. `company_keyword_normalizer`
* **Type**: `custom` normalizer on `keyword` fields
* **Token Filters**: `lowercase`, `asciifolding`
* **Purpose**: Enables case-insensitive, accent-insensitive exact matching and aggregations on structured attributes: `title.raw`, `industry`, `location.raw`, `website`, `sizeRange`, and `status`.

---

## 4. Physical Index Settings

* **Index Name**: `hirrapp_companies_v1`
* **Read Alias**: `hirrapp_companies_read`
* **Write Alias**: `hirrapp_companies_write`
* **Primary Shards**: `1` (Optimized for company catalog volume < 5 million documents).
* **Replicas**: `0` (Development/Testing profile) / configurable to `1+` in production clusters.
* **Refresh Interval**: `1s` (Default near-real-time search availability).

