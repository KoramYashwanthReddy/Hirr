# HUSP Module 54 — Capacity Monitoring and Scaling Thresholds

## 1. Operational Telemetry Signals

HUSP exposes capacity telemetry through standard Spring Boot Actuator metrics (`/actuator/metrics`), Prometheus scraping endpoints (`/actuator/prometheus`), and dedicated administrative APIs (`/api/v1/search/admin/capacity/report`).

---

## 2. Threshold Matrix (Measured, Approved, Proposed)

| Signal Name | Source | Warning Threshold | Critical Threshold | Classification | Action Triggered |
| :--- | :--- | :---: | :---: | :---: | :--- |
| **Search Request Rate** | Micrometer | > 150 QPS / pod | > 300 QPS / pod | **Approved** | Scale out application pods |
| **Search Latency (p95)**| Micrometer | > 250 ms | > 500 ms | **Approved** | Inspect OpenSearch query threads |
| **JVM Heap Usage** | `Runtime.maxMemory()` | > 75% | > 85% | **Measured** | Trigger pod restart or scale-out |
| **Bulkhead Saturation** | `SearchCapacityGovernor`| > 80% permits | > 95% permits | **Measured** | Shed non-essential load |
| **PostgreSQL Pool Saturation** | HikariCP MBean | > 80% (8 conns) | > 95% (10 conns) | **Measured** | Block horizontal pod scaling |
| **Kafka Ingestion Lag** | Kafka Consumer MBean | > 1,000 records | > 5,000 records | **Approved** | Increase partition count |
| **OpenSearch Cluster Status**| OpenSearch Health | Yellow (replica unassigned)| Red (shards unallocated)| **Measured** | Alert SRE; activate degraded mode |

---

## 3. Scaling Decision Framework

```
                          [ Telemetry Alert Triggered ]
                                       |
                                       v
               +-----------------------------------------------+
               | Which component is breaching warning/critical? |
               +-----------------------------------------------+
                       /               |               \
                      /                |                \
                     v                 v                 v
          [ JVM / Web Pods ]    [ OpenSearch ]     [ PostgreSQL Pool ]
          - Breaches 150 QPS    - p95 > 250ms      - > 80% saturated
          - Heap > 75%          - Shard queue full - Total conns near 100
                 |                     |                 |
                 v                     v                 v
          [ Scale Out Pods ]   [ Scale Out Nodes]  [ HALT Pod Scale-Out ]
          (Up to 10 pods max)  (Add data nodes;    (Deploy PgBouncer or
                                adjust replicas)    tune idle timeouts)
```

