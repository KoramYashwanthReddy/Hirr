# Module 56 — Zero-Result and Search Refinement Analytics

## 1. Zero-Result Search Analysis
A zero-result search occurs when an authorized, syntactically valid query executes against the search index and returns zero document hits (`result_count == 0`).

### Critical Distinction: Zero-Result vs Search Failure
* **Search Failure (HTTP 500 / 503 / Timeout)**:
  - System or dependency outage (e.g. OpenSearch node down, circuit breaker open).
  - Governed by **Module 55 SLOs** (Availability SLI).
* **Zero-Result Search (HTTP 200 with 0 hits)**:
  - System operated correctly; the requested terms/filters matched no active index documents.
  - Governed by **Module 56 Analytics** to detect taxonomy misalignment or missing synonym mappings.
  - **Zero-result searches are NEVER counted as availability errors in Module 55 SLOs.**

---

## 2. Search Refinement Tracking
A search refinement is defined as a subsequent search query executed within the same session window ($\le 15\text{ minutes}$) where the user modifies:
- Keywords or search phrasing.
- Applied facet filters (e.g., expanding salary range or changing work mode from `REMOTE` to `HYBRID`).
- Sort orders or result page sizes.

### Mathematical Formulation
$$\text{Refinement Rate} = \frac{N_{\text{refinements}}}{N_{\text{total searches}}} \times 100\%$$

High refinement rates ($> 60\%$) in specific search domains indicate that users struggle to find relevant results on their first attempt, highlighting candidate opportunities for query expansion or relevance tuning.

