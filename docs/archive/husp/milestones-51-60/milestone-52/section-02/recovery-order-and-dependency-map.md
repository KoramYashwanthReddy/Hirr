# HUSP Module 52 — Recovery Order and Dependency Map

## 1. System Recovery Dependency Map

During a major catastrophic disaster affecting multiple tiers of the HirrApp infrastructure, recovery must follow a strict, deterministic sequence. Attempting to recover downstream components before upstream dependencies are healthy causes catastrophic failure cascades.

```
       [ 1. Network & Cloud Infrastructure (VPC, IAM, DNS) ]
                                |
                                v
       [ 2. PostgreSQL Relational Database (Primary & Replicas) ]  <-- AUTHORITATIVE SOURCE
                                |
                                v
       [ 3. Apache Kafka Cluster & Core Messaging Brokers ]
                                |
                                v
       [ 4. Redis Caching Cluster ]
                                |
                                v
       [ 5. OpenSearch Cluster & Cluster State ]
                                |
                                v
       [ 6. HUSP Search Ingestion & CDC Consumers ]
                                |
                                v
       [ 7. HUSP Disaster Recovery Engine (Module 52 Service) ]
                                |
                                v
       [ 8. Search Index Reconstruction & Consistency Gates ]
                                |
                                v
       [ 9. Atomic Alias Cutover & Cache Purge ]
                                |
                                v
       [ 10. Degraded Mode Deactivation -> Full Production Service ]
```

---

## 2. Recovery Order Matrix

| Order | Subsystem | Prerequisite | Verification Command / Gate | Failure Action |
| :---: | :--- | :--- | :--- | :--- |
| **Step 1** | Cloud VPC & Subnets | Cloud Provider availability | Security groups & VPC routing table operational | Escalate to Cloud Ops |
| **Step 2** | PostgreSQL 16 | VPC Networking | `SELECT 1;` + PITR consistency validation | Halt DR; DB must be authoritative |
| **Step 3** | Redis Cluster | PostgreSQL healthy | `PING` -> `PONG` | Continue with cache disabled if needed |
| **Step 4** | OpenSearch Cluster | VPC Networking | `GET /_cluster/health` -> `status: green/yellow` | Activate Degraded Continuity Mode |
| **Step 5** | Preflight Dependency Check | PostgreSQL + OS + Redis | `POST /api/v1/search/admin/recovery/preflight` returns `ALL_READY` | Remediate missing component |
| **Step 6** | Shadow Index Provisioning | Preflight OK | Create `hirrapp_{family}_dr_{timestamp}` | Re-check index template mappings |
| **Step 7** | Bulk Projection Load | Shadow Index ready | `SearchBackfillOrchestrator.reconstructIndex()` with tombstone filtering | Abort if DB connection fails |
| **Step 8** | Pre-Cutover Consistency Gate | Bulk load complete | Verification: discrepancy within tolerance (<= 0.001) | Block cutover; investigate missing records |
| **Step 9** | Atomic Alias Swap | Gate Passed | `POST /_aliases` (remove old, add new) | Revert alias pointer (Safe Rollback) |
| **Step 10** | Cache Eviction | Alias swapped | `searchCacheService.evictAll()` | Manual Redis flushall |
| **Step 11** | Degraded Mode Exit | All families healthy | `setDegradedModeActive(false)` | Keep degraded mode active until stable |

