# MODULE 55 — CAPACITY PLANNING & HORIZONTAL SCALING MODEL

**HirrApp Capacity Modeling, Sizing Formulas & Bottleneck Forecasting**  
**Document Reference:** `docs/performance/module-55-capacity-planning.md`  
**Execution Timestamp:** 2026-10-25T21:00:00+05:30  
**Status:** COMPLETE & DEFENDED  

---

## 1. Capacity Planning Methodology & Mathematical Model

Capacity estimates in HirrApp are derived using standard queueing theory and Little's Law rather than speculative linear extrapolations.

The mathematical model is implemented in [`CapacityPlanningEngine`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/performance/CapacityPlanningEngine.java).

### Fundamental Equations

1. **Expected Aggregate Request Rate:**
   $$\text{Expected RPS} = \text{Active Concurrent Users} \times \text{Average Requests per User per Second}$$
2. **Little's Law (Average In-Flight Concurrency):**
   $$L = \lambda \times W$$
   $$\text{In-Flight Requests} = \text{Expected RPS} \times \left(\frac{\text{P95 Latency (ms)}}{1000}\right)$$
3. **Application Pod Sizing (with Headroom Multiplier):**
   $$\text{Required Pods} = \left\lceil \frac{\text{Expected RPS} \times \text{Headroom Multiplier}}{\text{Sustainable RPS per Pod}} \right\rceil$$
4. **Database Connection Pool Sizing (HikariCP):**
   $$\text{Connections per Pod} = (\text{CPU Cores} \times 2) + 2 \quad [\text{Bounded between } 10 \text{ and } 30]$$
   $$\text{Total DB Connection Budget} = \text{Required Pods} \times \text{Connections per Pod}$$
5. **Redis Memory Working Set Sizing:**
   $$\text{Redis Memory (MB)} = \left(\frac{\text{Active Users} \times 2.5\text{ KB}}{1024}\right) + 128\text{ MB Baseline}$$

---

## 2. Multi-Tier Workload Scenarios

Below are calculated capacity requirements across three standardized traffic tiers:

| Workload Tier | Concurrent Users | User Req/Sec | Expected Total RPS | In-Flight Requests (at 50ms P95) | Pod Throughput Target | Pods Required (1.5x Headroom) | DB Connections per Pod | Total DB Connections | Redis Memory (MB) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **Tier 1: Baseline / Routine** | 500 users | 0.2 req/s | **100 RPS** | 5.0 | 250 RPS | **1 pod** | 10 conns | 10 conns | 129.2 MB |
| **Tier 2: Enterprise Peak** | 2,500 users | 0.2 req/s | **500 RPS** | 25.0 | 250 RPS | **3 pods** | 10 conns | 30 conns | 134.1 MB |
| **Tier 3: Platform Surge** | 10,000 users | 0.3 req/s | **3,000 RPS** | 150.0 | 250 RPS | **18 pods** | 10 conns | 180 conns | 152.4 MB |

---

## 3. Bottleneck Analysis & Horizontal Scaling Limits

### 3.1 The PostgreSQL Connection Pool Ceiling
* **Observation:** In Tier 3 (3,000 RPS), 18 application pods each requesting 10 connections demand a total of 180 database connections.
* **Bottleneck:** Default PostgreSQL server configurations typically set `max_connections = 100` to `200`. At 180 connections, backend PostgreSQL processes risk thread-context thrashing and connection exhaustion.
* **Remediation & Architecture Directive:**
  - Before scaling beyond 8 application pods (80 connections), deploy a connection pooler such as **PgBouncer** in transaction-pooling mode.
  - Alternatively, route read-only job discovery and candidate search queries to PostgreSQL read replicas.

### 3.2 Kubernetes HPA (Horizontal Pod Autoscaler) Tuning
* **HPA Target CPU Threshold:** Recommended **70% CPU**.
* **Scale-Up Stabilization Window:** 0 seconds (rapid scale-out to absorb bursts).
* **Scale-Down Stabilization Window:** 300 seconds (5 minutes cooldown to prevent pod flapping).
* **Pod Resource Constraints:**
  - `requests.cpu: 500m`, `requests.memory: 1Gi`
  - `limits.cpu: 2000m`, `limits.memory: 2Gi`

---

## 4. Confidence Levels and Real-World Limitations

| Parameter | Classification | Confidence Level | Notes |
| :--- | :---: | :---: | :--- |
| In-Memory CPU & Serialization Overhead | **MEASURED** | **HIGH** | Verified via high-resolution benchmarking (> 20,000 ops/s). |
| Application Thread Concurrency | **MEASURED** | **HIGH** | Verified via Java 21 thread pools up to 16-32 concurrent workers. |
| Redis In-Memory Fallback Overhead | **MEASURED** | **HIGH** | Instant in-memory sliding window fallback verified (< 0.01ms). |
| End-to-End PostgreSQL Latency | **ESTIMATED** | **MEDIUM** | Network round-trip and disk I/O on production DB port 5432 was strictly unmeasured to conform with safety restrictions. |
| PgBouncer Connection Saturation | **PROPOSED** | **MEDIUM** | Theoretical calculation based on 10 conns/pod. Requires live staging cluster load test. |
