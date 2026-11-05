# Module 55 — Service Level Indicators (SLIs)

## 1. Overview
Service Level Indicators (SLIs) provide empirical, quantifiable measurements of service quality over defined evaluation intervals. This document outlines the exact mathematical definitions, collection sources, metric tags, and operational limitations for all HUSP search SLIs.

---

## 2. SLI Definitions and Calculations

### SLI-1: Search API Availability
* **Mathematical Definition**:
  $$\text{SLI}_{\text{avail}} = \frac{\sum \text{Successful Valid Search Requests}}{\sum \text{Total Valid Search Requests}} \times 100\%$$
* **Measurement Source**: Micrometer metric `husp.search.requests` collected by `SearchOperationMetrics`.
* **Inclusions**: Statuses `success` and `empty` (zero results found for valid criteria is valid execution).
* **Exclusions**: Client-side validation errors (`validation_error` / HTTP 400), unauthenticated requests (`auth_error` / HTTP 401).
* **Failures**: Unhandled exceptions, HTTP 500, dependency timeouts, open circuit breakers (`circuit_open`), bulkhead rejections (`bulkhead_rejected`).
* **Tags / Dimensions**: `domain` (`job`, `candidate`, `company`), `status`, `auth_tier`. (Low-cardinality strictly enforced).

---

### SLI-2: Search API Latency (p95 and p99)
* **Mathematical Definition**:
  The 95th (and 99th) percentile duration of request execution measured from API ingress to response serialization:
  $$P_{95} = \text{percentile}(D_{\text{requests}}, 0.95)$$
* **Measurement Source**: Micrometer timer `husp.search.duration`.
* **Inclusions**: All completed search requests regardless of result hit count.
* **Exclusions**: Requests aborted before reaching the controller.
* **Separation of Concerns**: Engine retrieval duration is measured separately via `husp.search.retrieval.duration` to distinguish OpenSearch latency from Spring Boot overhead.

---

### SLI-3: Search Index Data Freshness
* **Mathematical Definition**:
  Elapsed time between authoritative database commit timestamp ($T_{\text{db}}$) and the moment the document is searchable in OpenSearch ($T_{\text{indexed}}$):
  $$\text{Freshness Lag} = T_{\text{indexed}} - T_{\text{db}}$$
* **Measurement Source**: Timestamp delta recorded during Kafka CDC event consumption in `SearchIngestionWorker`.
* **Target Units**: Milliseconds or seconds.
* **Known Limitations**: Dependent on clock synchronization (NTP) between database host and search ingestion pods.

---

### SLI-4: Ingestion Processing Success Rate
* **Mathematical Definition**:
  $$\text{SLI}_{\text{ingestion}} = \frac{\sum \text{Successfully Indexed Events}}{\sum \text{Total Consumed Events}} \times 100\%$$
* **Measurement Source**: Micrometer counters `husp.search.ingestion.indexed` vs `husp.search.ingestion.errors` and DLT emissions.
* **Failures**: Schema deserialization errors, unparseable payloads, OpenSearch bulk rejections, persistent timeout quarantines.

---

### SLI-5: Search Correctness and Isolation
* **Mathematical Definition**:
  $$\text{SLI}_{\text{correctness}} = \frac{\sum (\text{Requests} - \text{Isolation / Contract Violations})}{\sum \text{Requests}} \times 100\%$$
* **Measurement Source**: `TenantIsolationValidator` audit logs and `errors.authorization_denied` counters.
* **Critical Rule**: Any tenant isolation violation constitutes an automatic SEV-1 incident.

---

## 3. High-Cardinality Safeguards
In compliance with enterprise observability standards:
- **Prohibited Metric Tags**: Candidate IDs, user IDs, tenant/company IDs, email addresses, search query strings, IP addresses, session tokens.
- **Enforced Tags**: Bounded enumerations (`domain`, `status`, `auth_tier`, `engine`, `tier`, `outcome`).

