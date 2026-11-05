# MODULE 10: OPENSEARCH MAPPING AND ANALYZERS

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 10 — Recruitment Content and Document Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This specification documents the text analysis pipeline, tokenizers, normalizers, and physical index settings configured for the `hirrapp_documents_v1` index in OpenSearch. The configuration enables precise matching on file names and document titles, case/accent normalization on attributes, and high-relevance BM25 full-text discovery on content summaries.

---

## 2. Text Analysis Pipeline Specification

```json
"analysis": {
  "normalizer": {
    "document_keyword_normalizer": {
      "type": "custom",
      "char_filter": [],
      "filter": [
        "lowercase",
        "asciifolding"
      ]
    }
  },
  "analyzer": {
    "document_text_analyzer": {
      "type": "custom",
      "tokenizer": "standard",
      "filter": [
        "lowercase",
        "asciifolding",
        "stop"
      ]
    },
    "document_name_analyzer": {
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

### 1. `document_name_analyzer`
* **Tokenizer**: `standard`
* **Token Filters**: `lowercase`, `asciifolding`
* **Design Rationale (No Stop Words)**:
  * File names and document titles commonly feature numbers, version markers, and articles (e.g., *"Offer Letter of Acceptance.pdf"*, *"The Standard Onboarding Guide.docx"*).
  * Stripping stop words from titles results in severe token loss.
  * `document_name_analyzer` retains all tokens while standardizing case and diacritics.

### 2. `document_text_analyzer`
* **Tokenizer**: `standard`
* **Token Filters**: `lowercase`, `asciifolding`, `stop`
* **Purpose**: Applied to the broad `content` corpus (content summaries and descriptive texts). English stop words are filtered to compress the inverted index and elevate BM25 term frequency signals on descriptive keywords.

### 3. `document_keyword_normalizer`
* **Type**: `custom` normalizer on `keyword` fields
* **Token Filters**: `lowercase`, `asciifolding`
* **Purpose**: Enables case-insensitive exact matching and aggregation on: `title.raw`, `originalFilename.raw`, `documentCategory`, `mimeType`, and `verificationStatus`.

---

## 4. Physical Index Settings

* **Index Name**: `hirrapp_documents_v1`
* **Read Alias**: `hirrapp_documents_read`
* **Write Alias**: `hirrapp_documents_write`
* **Primary Shards**: `1` (Optimized for document metadata catalog volume < 5 million documents).
* **Replicas**: `0` (Development/Testing profile) / scalable to `1+` in production.
* **Refresh Interval**: `1s` (Near-real-time index visibility).

