# MODULE 11: INDEX NAMING, ALIASES, AND VERSIONING

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 11 — Multi-Tenant Search Index Design and Lifecycle Management  
**Date**: November 2026  

---

## 1. Executive Summary

This standard establishes the deterministic naming grammar, alias abstraction patterns, and schema versioning conventions governing all physical OpenSearch indices within HUSP.

---

## 2. Deterministic Naming Grammar

All index resources adhere to a strictly controlled, lowercase naming standard:

$$\text{Physical Index Name} = \text{"hirrapp\_"} + \text{\{family\_collection\}} + \text{"\_v"} + \text{\{generation\}}$$

$$\text{Read Alias} = \text{"hirrapp\_"} + \text{\{family\_collection\}} + \text{"\_read"}$$

$$\text{Write Alias} = \text{"hirrapp\_"} + \text{\{family\_collection\}} + \text{"\_write"}$$

### Production Index Catalog:
1. **Candidates**:
   * Physical: `hirrapp_candidates_v1`
   * Read Alias: `hirrapp_candidates_read`
   * Write Alias: `hirrapp_candidates_write`
2. **Jobs**:
   * Physical: `hirrapp_jobs_v1`
   * Read Alias: `hirrapp_jobs_read`
   * Write Alias: `hirrapp_jobs_write`
3. **Companies**:
   * Physical: `hirrapp_companies_v1`
   * Read Alias: `hirrapp_companies_read`
   * Write Alias: `hirrapp_companies_write`
4. **Documents**:
   * Physical: `hirrapp_documents_v1`
   * Read Alias: `hirrapp_documents_read`
   * Write Alias: `hirrapp_documents_write`

---

## 3. Alias Abstraction Layer

* **Zero Direct Client Coupling**: Application code, search query services, and ingestion pipelines never reference physical index names directly.
* **Separation of Read and Write Roles**:
  * `*_read`: Targets all active generations serving read traffic.
  * `*_write`: Points specifically to the designated write index (`is_write_index: true`).
* **Zero-Downtime Migration Support**: When a new schema generation is introduced (e.g. `hirrapp_jobs_v2`), backfill can proceed against `v2` while `hirrapp_jobs_read` continues serving queries against `v1` until atomic alias swap.

---

## 4. Invariants Enforced

1. **Deterministic Construction**: No unvalidated user strings or dynamic company names are ever embedded in physical index names.
2. **Cluster Namespace Isolation**: The `hirrapp_` prefix guarantees namespace isolation within shared Elasticsearch / OpenSearch clusters.

