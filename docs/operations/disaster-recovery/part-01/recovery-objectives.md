# HirrApp Recovery Objectives & Prioritization Matrix (RPO & RTO)

## 1. Objectives & Policy Baseline

In accordance with enterprise business continuity standards, this document establishes the **Recovery Point Objective (RPO)** and **Recovery Time Objective (RTO)** for each subsystem across **HirrApp** (`careertrack-backend`).

* **Recovery Point Objective (RPO)**: The maximum acceptable data loss measured in elapsed time from the point of failure back to the most recent recoverable state.
* **Recovery Time Objective (RTO)**: The maximum acceptable elapsed duration between disaster declaration and restoration of service to a verified, operational state.

> [!IMPORTANT]
> **Governance Status**: In accordance with Module 53 specifications, all targets listed below are currently **PROPOSED — NOT APPROVED** by executive leadership pending formal staging recovery drill sign-offs. No target shall be claimed as achieved without verified, timed drill evidence.

---

## 2. Recovery Objective Matrix

| Component / Subsystem | Criticality Tier | Proposed RPO | Proposed RTO | Approved Target Status | Verification & Testing Method |
|---|---|---|---|---|---|
| **Authoritative PostgreSQL Database** | **Tier 1 (Critical)** | **< 15 minutes** (with WAL archiving) / **< 24 hours** (logical dump) | **< 30 minutes** | **PROPOSED — NOT APPROVED** | Automated isolated database restoration drill (`Module53BackupAndDisasterRecoveryTest`) |
| **Resumes & Document Storage** | **Tier 1 (Critical)** | **< 1 hour** (sync volume snapshot) / **< 24 hours** (nightly archive) | **< 45 minutes** | **PROPOSED — NOT APPROVED** | Archive extraction & SHA-256 integrity reconciliation |
| **Billing, Ledgers & Entitlements** | **Tier 1 (Critical)** | **0 seconds** (Strict WAL replication) / **< 15 minutes** | **< 20 minutes** | **PROPOSED — NOT APPROVED** | Balance reconciliation test against payment gateway ledger |
| **Authentication & IAM State** | **Tier 1 (Critical)** | **< 15 minutes** | **< 15 minutes** | **PROPOSED — NOT APPROVED** | Login simulation and JWT verification check |
| **Kafka Domain Event Topics** | **Tier 2 (High)** | **< 5 minutes** (cluster replica sync) | **< 20 minutes** | **PROPOSED — NOT APPROVED** | Consumer group offset replay drill & outbox replay |
| **Interviews & Calendar Reminders**| **Tier 2 (High)** | **< 1 hour** | **< 30 minutes** | **PROPOSED — NOT APPROVED** | Foreign key integrity check & reminder state reset |
| **Audit Logs & Compliance** | **Tier 2 (High)** | **0 seconds** (Append-only storage) | **< 2 hours** | **PROPOSED — NOT APPROVED** | Log continuity audit & sequence verification |
| **Redis Cache & Rate Limiters** | **Tier 3 (Medium)** | **Ephemeral (0 RPO needed)** | **< 5 minutes** (Cold rebuild) | **PROPOSED — NOT APPROVED** | Health check probe & cache warming verification |
| **Elasticsearch Search Indexes** | **Tier 4 (Low)** | **Derived (0 RPO needed)** | **< 60 minutes** (Full reindex) | **PROPOSED — NOT APPROVED** | Automated background reindexing from PostgreSQL |

---

## 3. Strict Recovery Sequence & Dependency Graph

To prevent dependent microservices or frontend clients from accepting traffic before foundational security and data stores are online, recovery operations must execute in the following strict order:

```
[Phase 1: Foundation]
  1. Secrets & KMS Encryption Keys
  2. Kubernetes Infrastructure & Network Policies
         |
         v
[Phase 2: Authoritative Data]
  3. PostgreSQL Primary Database Restoration
  4. Document Storage PVC / Object Store Restoration
  5. Post-Restore Integrity Verification & Outbox State Reset
         |
         v
[Phase 3: Core Security & Domain Engines]
  6. IAM, Spring Security & Tenant Isolation
  7. Jobs Service & Dynamic Form Engine
  8. Job Applications & Recruiter Pipeline Engine
  9. Billing, Subscriptions & Workspace Entitlements
         |
         v
[Phase 4: Communication & Event Processing]
  10. Kafka Brokers & Outbox Event Relay
  11. Calendar Scheduling & Email/Notification Dispatchers
         |
         v
[Phase 5: Derived Indexes & Auxiliary Services]
  12. Redis Cache Re-warming
  13. Elasticsearch Search Reindexing
  14. Recommendation Engine & Career Intelligence Models
  15. Public Traffic Routing (Kubernetes Ingress & DNS Cutover)
```

### Safety Gate Invariant:
Under no circumstances may the Kubernetes Ingress route live traffic to the backend application until Phase 3 and Phase 4 health probes return `UP` on both `/actuator/health/liveness` and `/actuator/health/readiness`.
