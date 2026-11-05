# HUSP Module 28 — Gaps and Limitations Report

## 1. Intentional Architectural Boundaries

Module 28 is strictly bounded to domain-specific ranking for companies and recruitment documents. In accordance with the canonical 60-module roadmap, the following areas are intentionally deferred to subsequent modules:

1. **Cross-Domain Relevance, Diversification, and Deduplication (Module 29)**:
   - Module 28 computes within-domain relevance scores for `SearchEntityType.COMPANY` and `SearchEntityType.DOCUMENT`.
   - Normalizing scores across heterogeneous domains (e.g. comparing a job score with a company score in universal search) is assigned to Module 29.
   - De-duplicating entities appearing in multiple domains and applying diversity guarantees (e.g. MMR - Maximal Marginal Relevance) belong to Module 29.

2. **Search Relevance Governance, Policy Management, and Auditing (Module 30)**:
   - Dynamic runtime tuning of signal weights via administrative dashboards and auditing policy shifts are assigned to Module 30.

3. **Relevance Benchmarking, Evaluation, and Offline Metrics (Module 31)**:
   - Golden test sets, NDCG@10, MAP, and automated judgment lists belong to Module 31.

4. **Standalone `RECRUITMENT_CONTENT` Index**:
   - `RECRUITMENT_CONTENT` is modeled in `SearchEntityRegistry` as an extension type. In OpenSearch, recruitment documents and content are unified under `hirrapp_documents_v1`. Standalone content indexing is deferred.

---

## 2. Technical Limitations

1. **Local Projection Document Execution**:
   - In local database projection search, documents require OpenSearch multi-field retrieval or an active tenant filter. Local projection search engine executes candidate, job, and company projections; document searches in production are serviced via OpenSearch.
2. **Text Normalization Length Boundaries**:
   - Text fields evaluated for company names, industries, locations, and document titles are capped at 256 characters; descriptions are capped at 1024 characters to prevent catastrophic regex or memory exhaustion.

