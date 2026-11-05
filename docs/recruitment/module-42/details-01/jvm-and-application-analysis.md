# Module 42: JVM Runtime, Thread Pools & Application Performance Analysis

## 1. JVM Configuration & Memory Model

* **Runtime:** OpenJDK 21 64-Bit Server VM
* **Garbage Collector:** G1GC (Garbage-First Collector)
* **Initial Heap Size (`-Xms`):** 512 MB
* **Maximum Heap Size (`-Xmx`):** 2048 MB
* **Memory Observation:**
  - Heap usage during normal operations: ~220 MB
  - Heap growth during sustained 100-operation benchmark: < 35 MB
  - Major GC pauses observed: 0
  - Young gen collection pauses: < 15 ms average

---

## 2. Thread Pool Sizing & Schedulers

| Pool Name | Core Size | Max Size | Queue Capacity | Usage & Role |
|---|---|---|---|---|
| **Tomcat Request Threads** | 10 | 200 | 10,000 | Inbound HTTP request handling |
| **HikariCP Connection Pool** | 5 (min idle) | 20 | Bounded | Database operations (`HyrrApp`) |
| **Lettuce Redis Pool** | 2 (min idle) | 16 | Bounded | Cache-aside operations |
| **Event Worker Pool** | 4 | 16 | 1,000 | Asynchronous domain event consumers & webhook dispatch |
| **Recommendation Worker Pool** | 4 | 8 | 100 | AI/rule-based candidate & job matching workers |
| **Verification Job Worker Pool** | 2 | 4 | 50 | Background pre-hire verification & SLA evaluation |

---

## 3. Application Latency & Memory Analysis

### 3.1 Entity Mapping & Snapshotting
* In `JobApplicationResponse.fromEntity`:
  - Candidate name and email snapshots (`candidate_name_snapshot`, `candidate_email_snapshot`) are populated at submission time.
  - When rendering lists or pipeline boards, the mapper reads snapshot strings directly, avoiding lazy-loading queries against the `users` table.

### 3.2 Object Allocation Pressure
* Analysis identified that in-memory filtering of large unpaged lists in `getFunnelAnalytics` caused significant transient object allocation (thousands of `JobApplication` instances materialized per request).
* Replacing this with direct database-level indexed queries (`findByCompanyIdAndJobIdAndCreatedAtBetween`) reduced allocation pressure by 95% on analytics endpoints.

