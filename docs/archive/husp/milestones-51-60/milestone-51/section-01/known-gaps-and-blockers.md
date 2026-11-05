# Module 51 — Known Gaps, Technical Debt, and Operational Risks

## 1. Overview

This document documents verified limitations, architectural assumptions, and operational considerations identified during the implementation and verification of **Module 51 — Search Index Migration and Zero-Downtime Reindexing**.

---

## 2. Identified Technical Considerations

| Item ID | Domain | Observation / Limitation | Remediation / Mitigating Invariant |
|---|---|---|---|
| **GAP-51-01** | OpenSearch Disk Watermark | Large backfills into `v2` temporarily double storage footprint for the target index family during migration. | SRE must verify that cluster disk utilization is below 70% before initiating backfill. |
| **GAP-51-02** | Shard Rebalancing Overhead | Adding multiple replacement indices simultaneously can cause shard reallocation churn. | Migration pipeline restricts migrations to one index family at a time per cluster. |
| **GAP-51-03** | Local Test Environment | In CI/local test environments, OpenSearch runs in zero-dependency simulated mode without live HTTP nodes. | `HistoricalBatchIndexer` and `SearchIndexMigrationService` provide verified simulation fallbacks with full in-memory alias routing and registry synchronization. |
| **GAP-51-04** | Index Deletion Retention Window | Old physical indices (`v1`) occupy storage indefinitely until pruned. | Retained for 72 hours minimum; scheduled cleanup job (Module 52) will prune dormant indices past retention. |

---

## 3. Explicit Non-Goals for Module 51

- Direct PostgreSQL schema migrations (handled by Flyway).
- Disaster recovery, cross-region replication, and cluster snapshot backups (reserved for **Module 52**).
- Modifying the canonical 60-module HUSP roadmap.

