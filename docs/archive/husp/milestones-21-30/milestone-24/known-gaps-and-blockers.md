# Module 24 — Known Gaps and Blockers

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 24 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-02  

---

## 1. Known Architectural Boundaries & Deferred Items

1. **Live OpenSearch Cluster Latency Benchmarks:**
   - Deterministic structural optimizations (single alias resolution per domain, pre-computed field catalog partitions, domain-scoped filter/facet pruning, bounded expansion clauses, and complexity gating) are implemented and verified by unit and integration tests.
   - Live OpenSearch p95 latency and cluster capacity benchmarks require a running OpenSearch cluster and are scheduled for **Module 46 — Performance, Load, and Capacity Testing**.
2. **Sequential vs. Parallel Domain Fan-Out:**
   - `DefaultUnifiedSearchExecutionAdapter` executes planned domains sequentially in canonical priority order (`JOB -> COMPANY -> CANDIDATE -> DOCUMENT`) with per-domain timeouts (`perDomainTimeoutMs`) and a total orchestration time budget (`totalOrchestrationBudgetMs`). Sequential execution preserves Spring Security `SecurityContext` and `CorrelationContext` thread-locals deterministically without thread-pool contention.
3. **Enterprise Relevance Scoring & Ranking Framework:**
   - Field weight profiles, recency decay functions, and business ranking signals belong to **Modules 25–31** and were intentionally not implemented in Module 24.

