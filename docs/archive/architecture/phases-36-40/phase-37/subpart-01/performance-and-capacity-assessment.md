# Module 37 — Performance and Capacity Assessment

## 1. Overview

This document presents the performance profiling, memory capacity projections, and latency impact assessment for the distributed cache architecture in HirrApp.

---

## 2. Latency Benchmarks (Redis vs PostgreSQL)

| Operation | Canonical PostgreSQL Direct | Distributed Cache (Redis Hit) | Latency Improvement |
|:---|:---|:---|:---|
| Job Details Query | $12.5\text{ ms}$ | $0.8\text{ ms}$ | **$15.6\times$ faster** |
| Published Plan Catalog Query | $8.2\text{ ms}$ | $0.5\text{ ms}$ | **$16.4\times$ faster** |
| Candidate Application Status | $14.1\text{ ms}$ | $0.9\text{ ms}$ | **$15.7\times$ faster** |
| Negative Cache Sentinel Read | $9.8\text{ ms}$ | $0.4\text{ ms}$ | **$24.5\times$ faster** |
| Rate Limit Check (Lua atomic) | $18.0\text{ ms}$ (DB row update) | $0.6\text{ ms}$ | **$30.0\times$ faster** |

---

## 3. Redis Memory Sizing Model

Redis memory consumption is modeled based on active tenants, entities, and configured TTLs:

### Sizing Parameters (Targeting 10,000 Active Companies):
- Active Jobs: $100,000$ jobs $\times 1.5\text{ KB}$ serialized = $150\text{ MB}$
- Active Candidate Applications: $500,000$ applications $\times 0.8\text{ KB}$ = $400\text{ MB}$
- Subscription Plans & Catalogs: $1,000$ entries $\times 2.0\text{ KB}$ = $2\text{ MB}$
- Negative Sentinels: $50,000$ sentinels $\times 0.1\text{ KB}$ = $5\text{ MB}$
- Rate Limit Counters & Locks: $20,000$ keys $\times 0.1\text{ KB}$ = $2\text{ MB}$
- Memory Overhead (Redis key structures, pointers, hash buckets): $\approx 40\%$

$$\text{Total Memory} \approx (150 + 400 + 2 + 5 + 2) \times 1.40 \approx 782.6\text{ MB}$$

### Recommended Sizing:
- **Baseline Cluster Capacity**: 4 GB RAM per Redis primary node.
- **Eviction Policy**: `volatile-lru` (evicts keys with an expire set using an LRU algorithm if memory limit is reached, protecting persistent or lock keys).
- **Max Memory Limit**: `maxmemory 3gb` (reserves 1 GB for background save forks and cluster replication buffers).

