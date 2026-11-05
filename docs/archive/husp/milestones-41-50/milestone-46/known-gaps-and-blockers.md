# HUSP Module 46 — Known Gaps and Blockers

## 1. Executive Summary

This deliverable explicitly identifies known environment limits, operational boundaries, and architectural items that are out of scope for Module 46 or deferred to future modules.

---

## 2. Environmental Limitations

1. **Local Test Environment Concurrency vs. Production Load**:
   - The hermetic test suites run in-process using Maven Surefire with Spring Boot's mock servlet container (`MockMvc`) and in-memory or embedded database configurations.
   - While `MockMvc` reliably verifies request validation, query planning, security filtering, and database transaction concurrency without socket overhead, full network socket saturation, HTTP/2 multiplexing, and TLS handshake costs are evaluated via `load-test-runner.mjs` against dedicated staging environments.
2. **OpenSearch Multi-Node Cluster Chaos**:
   - Resilience tests in Module 46 verify socket timeouts, connection failures, and cluster offline states via client mocks and fallback execution engines.
   - Physical split-brain and multi-node quorum loss testing requires a live multi-node OpenSearch cluster orchestrated via Docker Compose or Kubernetes chaos engineering tools.

---

## 3. Scope Boundaries & Deferred Capabilities

1. **Relevance Quality Testing (Module 47)**:
   - Module 46 focuses strictly on latency, throughput, capacity, and resilience.
   - Relevance evaluation metrics (NDCG@10, Mean Reciprocal Rank (MRR), Precision@K, query intent accuracy) belong strictly to **Module 47 — Search Relevance Evaluation and Continuous Quality Testing**.
2. **AI & Semantic Search Embeddings (Module 48+)**:
   - AI reranking, vector similarity search, and semantic embedding generation are explicitly out of scope for Module 46 and belong to later roadmap phases.
3. **No Uncontrolled Production Load Testing**:
   - In accordance with enterprise safety guidelines, all load tests are capped and run against isolated test fixtures. No destructive or unmetered tests were run against production infrastructure.

