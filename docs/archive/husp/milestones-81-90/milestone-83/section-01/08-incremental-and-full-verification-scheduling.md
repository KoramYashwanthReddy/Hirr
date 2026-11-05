# HUSP Module 83: Search Index Freshness and Data Quality Monitoring

## Document 08 — Incremental and Full Verification Scheduling Strategies

---

### 1. Dual-Track Verification Strategy

To maintain high data quality without overburdening production databases and search clusters, HUSP implements a complementary dual-track verification strategy:

```mermaid
flowchart TD
    subgraph Track1 [Track 1: Continuous Incremental Verification]
        Trigger1[Runs every 5 minutes] --> HighWatermark[Query PostgreSQL updated_at > LastCheckpoint]
        HighWatermark --> ScanDelta[Evaluate Delta against OpenSearch]
        ScanDelta --> CatchLag[Detect Near-Real-Time Stale / Missing Entities]
        CatchLag --> UpdateWatermark[Advance Checkpoint Watermark]
    end

    subgraph Track2 [Track 2: Periodic Deep Parity Full Scan]
        Trigger2[Scheduled Off-Peak / Nightly 02:00 UTC] --> ChunkScanner[Scroll OpenSearch & Stream PostgreSQL in 1,000-doc Chunks]
        ChunkScanner --> ParityCheck[Comprehensive Key & Field Cross-Reference]
        ParityCheck --> CatchOrphans[Detect Silent Drops, Ghost Deletions & Field Skew]
        CatchOrphans --> QualityScore[Generate System-Wide Parity Scorecard]
    end

    subgraph Track3 [Track 3: On-Demand Interactive Spot Check]
        AdminTrigger[Admin UI / User Inquiry] --> SingleCheck[Execute Point-in-Time Single Document Parity Evaluation]
        SingleCheck --> ImmediateResolution[Enable One-Click Admin Reindex]
    end
```

---

### 2. Operational Scheduling Matrix

| Verification Mode | Frequency | Scope | Resource Impact | Objective |
| :--- | :--- | :--- | :--- | :--- |
| **Incremental** | Every 5 minutes | Entities updated in last 15 minutes | Low (< 2% CPU) | Detect ingestion lag and transient sync failures quickly. |
| **Full Scan** | Daily (Off-Peak) | 100% of canonical records in category | Controlled (~15% background I/O) | Detect silent deletion failures, unindexed orphans, and duplicate keys. |
| **Spot Check** | On-Demand | Single document (`category` + `documentId`) | Negligible (< 10 ms) | Troubleshoot user inquiries or recruiter bug reports immediately. |

---

### 3. Resource Throttling & Adaptive Backoff

1. **Adaptive Chunk Sizing**: Full scans dynamically throttle batch sizes between 250 and 2,000 documents based on cluster search latency and thread pool queue depths.
2. **Search Load Sensitivity**: If OpenSearch P99 query latency exceeds 250ms, background verification pauses automatically until query latency normalizes.
3. **Partition Isolation**: Background verification queries run with read uncommitted isolation or against read replicas where available, ensuring zero lock contention on write transactions.

