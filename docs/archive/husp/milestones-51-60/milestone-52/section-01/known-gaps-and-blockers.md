# HUSP Module 52 — Known Gaps and Blockers

## 1. Environmental & Infrastructure Constraints

While Module 52 provides full application-level disaster recovery orchestration, preflight validation, tombstone suppression, consistency gating, and degraded mode failover, several infrastructure-level capabilities depend on external cloud hosting configurations:

### 1. External Cloud Snapshot Automation
- **Constraint**: The `SearchSnapshotMetadata` model tracks snapshots within the application tier, but actual snapshot invocation against AWS S3 / GCS buckets requires an authenticated S3 repository plugin registered in the OpenSearch cluster.
- **Remediation**: In production, CloudOps must configure OpenSearch Snapshot Lifecycle Management (SLM) policies at the cluster infrastructure level.

### 2. Multi-Region Replication (Active-Active)
- **Constraint**: HUSP currently operates in an Active-Passive disaster recovery model. Active-Active multi-region OpenSearch cross-cluster replication (CCR) requires bidirectional Kafka mirror-maker pipelines and geo-routed DNS, which are out of scope for the single-cluster backend.
- **Remediation**: The current architecture guarantees recovery within targeted RTO/RPO via PostgreSQL projection rebuilds and degraded mode fallback.

### 3. Kafka CDC Log Compaction Retention Window
- **Constraint**: Event replay from Kafka depends on partition retention settings (currently set to 7 days). If an outage extends beyond 7 days, event-based reconciliation must be supplemented by full projection backfill from PostgreSQL.
- **Remediation**: Full backfill from PostgreSQL is always the primary, non-expiring disaster recovery path.

---

## 2. Roadmap Alignment & Non-Interference

The remaining 8 modules in the 60-module canonical HUSP roadmap will address complementary production aspects:
- **Module 53**: Search API and Event Contract Evolution (Schema versioning & backwards compatibility).
- **Module 54**: Search Multi-Tenancy Hardening and Resource Quotas.
- **Module 55**: Search Compliance, Auditing, and Retention Governance.
- **Module 56**: Production Readiness Review and Operational Acceptance.
- **Module 57**: Search Documentation, Runbooks, and Developer Guides.
- **Module 58**: Search Chaos Engineering and Failure Injection.
- **Module 59**: Search Capacity Planning and Cost Optimization.
- **Module 60**: HUSP Final Production Sign-Off and Platform Stabilization.

None of these future modules were started or compromised during Module 52 implementation.

