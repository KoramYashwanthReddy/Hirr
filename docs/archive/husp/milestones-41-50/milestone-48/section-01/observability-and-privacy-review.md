# HUSP Module 48 — Observability and Privacy Review

## 1. Executive Summary

Operational monitoring and failure diagnostics must never compromise user privacy, leak Personally Identifiable Information (PII), or expose internal security credentials. This document reviews the telemetry infrastructure in `SearchOperationMetrics` and verifies compliance with HUSP privacy, metric cardinality, and audit governance rules.

---

## 2. Bounded Low-Cardinality Metric Dimensions

To prevent metric series explosion in Micrometer and Prometheus, all metric tags are validated against strict allowlists:

### Allowed Error Categories (`ALLOWED_ERROR_CATEGORIES`)
```java
Set.of(
    "invalid_request", "authorization_denied", "dependency_unavailable",
    "timeout", "indexing_error", "event_processing_error", "cache_error",
    "cluster_error", "connection_refused", "unmapped", "internal_error",
    "circuit_open", "retry_exhausted", "bulkhead_rejected", "quarantined_poison", "rate_limited"
)
```

### Allowed Domains (`ALLOWED_DOMAINS`)
```java
Set.of(
    "job", "jobs", "company", "companies", "candidate", "candidates",
    "document", "documents", "content", "recruitment_content", "facet", "facets",
    "suggestion", "suggestions", "autocomplete", "typeahead", "recent", "popular",
    "query_suggestions", "unified", "admin", "history", "all"
)
```

If an unapproved or arbitrary tag is passed (e.g. raw SQL exception strings, candidate names, or search queries), `SearchOperationMetrics.sanitize()` automatically clamps the value to a safe default (`internal_error` or `all`).

---

## 3. Dedicated Resilience Metric Instruments

| Metric Name | Type | Tag Dimensions | Description |
| :--- | :---: | :--- | :--- |
| `husp.search.retries` | Counter | `op`, `outcome` (`retry`, `success`) | Tracks retry attempts and successful recovery counts. |
| `husp.search.circuit_breaker.transitions` | Counter | `name`, `from`, `to` | Tracks state changes between `CLOSED`, `OPEN`, and `HALF_OPEN`. |
| `husp.search.bulkhead.rejections` | Counter | `name` | Tracks fast-fail rejections due to concurrency saturation. |
| `husp.search.errors` | Counter | `category`, `domain` | Categorized error counters across all failure modes. |
| `husp.search.cache.operations` | Counter | `tier`, `op`, `outcome` | Tracks L1/L2 cache hits, misses, and Redis fallbacks. |

---

## 4. Privacy and Security Invariants during Failures

1. **Zero Stack Trace Leakage**:
   - `SearchExceptionHandler` catches all unhandled exceptions and returns standardized error envelopes.
   - Internal stack traces, package structures, SQL queries, and hostnames are **never** returned in the response body.
2. **Payload Masking in Ingestion Dead-Letter Logging**:
   - `SearchIngestionWorker.recordInboxEvent()` sanitizes message payloads via `SearchPrivacySanitizer.maskSensitiveText()`.
   - Passwords, email tokens, and secret keys are masked before writing to `SearchInboxEvent`.
3. **Audit Log Hygiene**:
   - Correlation IDs (`correlationId`) track end-to-end request flows across gateway, search service, and downstream systems without logging user PII.

