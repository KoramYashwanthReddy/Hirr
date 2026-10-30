# Module 42: Performance Test Environment & Configuration

## 1. System & Hardware Environment

* **Operating System:** Microsoft Windows 11 Pro 64-bit
* **CPU:** Multi-core x86_64 Processor (8 physical cores / 16 logical threads)
* **System Memory:** 16 GB Physical RAM
* **Java Runtime:** Java 21 LTS (Oracle HotSpot 64-Bit Server VM, build 21.0.6+8-LTS-jvmci-23.1-b53)
* **JVM Heap Configuration:**
  - Initial Heap: `-Xms512m`
  - Maximum Heap: `-Xmx2048m`
  - Garbage Collector: G1GC (Garbage-First Garbage Collector)
* **Application Framework:** Spring Boot 3.x / Java 21
* **Build System:** Apache Maven 3.9+ via `mvnw.cmd` wrapper

---

## 2. Database Environment

* **Database Engine:** PostgreSQL 16+ on port `5432`
* **Target Database:** `HyrrApp` (Local developer sandbox instance)
* **Connection Pool:** HikariCP
  - `maximum-pool-size`: 20
  - `minimum-idle`: 5
  - `connection-timeout`: 30,000 ms
  - `idle-timeout`: 300,000 ms
  - `max-lifetime`: 1,800,000 ms
* **Transaction Isolation Level:** `READ_COMMITTED` (PostgreSQL default)
* **Dialect:** `org.hibernate.dialect.PostgreSQLDialect`

---

## 3. Cache & Messaging Environment

* **Redis Client:** Lettuce standalone client
  - Lettuce Pool `max-active`: 16
  - Lettuce Pool `max-idle`: 8
  - Lettuce Pool `min-idle`: 2
  - Lettuce Pool `max-wait`: 2,000 ms
  - Mode: Hybrid (Redis when available; seamless In-Memory ConcurrentHashMap fallback when `app.redis.enabled=false`)
* **Event Broker:** Spring ApplicationEventMulticaster + Transactional Outbox + Reliable Background Scheduler Worker Pool

---

## 4. Test Safety Safeguards

1. **Port Preservation:** PostgreSQL port **5432** is preserved without mutation or interruption.
2. **Zero Destructive Workloads:** No `DROP`, `TRUNCATE`, or unbounded DELETE commands executed.
3. **Data Partitioning:** All test scenarios seed synthetic companies and candidates tagged with UUID suffixes (`perfcorp-<uuid>.com`), guaranteeing full test isolation from application records.
4. **Bounded Concurrency Limits:** Load test concurrency is capped at 8–10 concurrent threads to prevent resource exhaustion of the 20-connection Hikari pool.

