# HUSP Module 54 — OpenSearch Capacity and Scaling Plan

## 1. OpenSearch Cluster Architecture & Shard Topology

The OpenSearch cluster powers full-text lexical search (BM25), multi-field matching, filtered aggregations, and vector embeddings across the four canonical HUSP index families.

### Canonical Index Sharding Strategy:

| Index Family | Primary Index Name | Primary Shards | Replica Shards | Total Shards | Target Sizing Range |
| :--- | :--- | :---: | :---: | :---: | :---: |
| **CANDIDATE** | `hirrapp_candidates_v1` | 1 | 1 | 2 | 2 GB – 10 GB |
| **JOB** | `hirrapp_jobs_v1` | 1 | 1 | 2 | 500 MB – 5 GB |
| **COMPANY** | `hirrapp_companies_v1` | 1 | 1 | 2 | 100 MB – 1 GB |
| **DOCUMENT** | `hirrapp_documents_v1` | 1 | 1 | 2 | 5 GB – 20 GB |
| **TOTAL** | — | **4** | **4** | **8** | **< 40 GB** |

---

## 2. The Over-Sharding Hazard & Anti-Pattern Avoidance

In smaller or mid-sized enterprise applications, a frequent architectural defect is allocating too many shards (e.g. 5 shards per index).
- **The Problem**: Each Lucene shard incurs JVM heap overhead for term dictionaries, doc values, and segment file handles. Having 40 shards for a 2GB dataset wastes up to 1GB of JVM heap on metadata alone.
- **HUSP Policy**: Every HUSP index family starts with **exactly 1 primary shard and 1 replica shard**.
- **Shard Splitting Threshold**: An index family will only be migrated to 2 primary shards when physical shard size exceeds **30 GB** (handled via Module 51 Zero-Downtime Index Migration).

---

## 3. Node Sizing and Growth Tiers

### Tier 1: Small Deployment (Current Baseline)
- **Node Count**: 3 combined master/data nodes.
- **Instance Sizing**: 2 vCPU, 4 GB RAM (JVM heap: 2 GB, OS filesystem cache: 2 GB).
- **Supported Capacity**: Up to 500,000 total documents, 50 QPS sustained.

### Tier 2: Mid-Sized Enterprise (Growth Scenario)
- **Node Count**: 3 combined nodes upgraded to 4 vCPU, 8 GB RAM (JVM heap: 4 GB).
- **Supported Capacity**: Up to 2,000,000 total documents, 200 QPS sustained.

### Tier 3: High-Scale Deployment (Dedicated Roles)
- **Node Topology**:
  - 3 dedicated master nodes (1 vCPU, 2 GB RAM each) for cluster coordination and state management.
  - 3–5 dedicated data nodes (4 vCPU, 16 GB RAM, 8 GB heap each) for query execution and Lucene indexing.
  - Dedicated ingest/coordinating node for high-concurrency aggregations.

