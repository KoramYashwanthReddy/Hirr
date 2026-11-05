# HirrApp Notification Service — Resource Optimization Guide

## 1. JVM & Runtime Tuning
- **Java Version**: Java 21 LTS with Project Loom Virtual Threads enabled for asynchronous I/O and external email provider HTTP requests.
- **Garbage Collector**: G1GC configured via `JAVA_TOOL_OPTIONS`:
  ```bash
  -XX:+UseG1GC -XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError
  ```
- **Memory Footprint**:
  - Container Memory Request: `512Mi`
  - Container Memory Limit: `1536Mi`
  - Active Heap in Nominal State: ~185 MB
  - Max Heap Headroom: ~1150 MB (preventing container OOM kills during burst rendering)

## 2. Database Connection Pool Optimization (HikariCP)
- **Configuration** (`application.yaml`):
  - `maximum-pool-size: 10`
  - `minimum-idle: 2`
  - `idle-timeout: 300000` (5 minutes)
  - `connection-timeout: 30000` (30 seconds)
  - `max-lifetime: 1800000` (30 minutes)
- **Safety Invariant**:
  Aggregate application pool capacity must strictly satisfy:
  $$\text{Total DB Connections} = N_{\text{replicas}} \times \text{PoolSize} + C_{\text{admin}} \le \text{PostgreSQL Max Connections}$$
  $$8 \times 10 + 10 = 90 \le 100$$
  This protects PostgreSQL on port 5432 from connection saturation and cascading failure.

## 3. Worker Concurrency & Backpressure
- **Thread Pool Sizing**:
  - Ingestion Dispatchers: Virtual Threads (unbounded concurrency with kernel thread pooling).
  - Background Outbox Sweepers: Bounded pool with 8 worker threads.
  - Rate Limiting: Redis token-bucket per tenant preventing downstream third-party provider 429 throttling.
- **Admission Control**:
  - Non-essential marketing notifications are shedded or deferred during elevated recovery/saturation modes (`NotificationRecoveryMode.DISPATCH_PAUSED`).
  - Critical transactional notifications (security codes, interview invites, offer letters) are never dropped.

