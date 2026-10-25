# Graceful Shutdown & Lifecycle Management Policy

**Project:** HirrApp Enterprise Microservices Migration  
**Module:** 08 of 50 — Service Runtime Template & Health Contracts  
**Standard Status:** MANDATORY SRE SPECIFICATION  

---

## 1. Overview and Rationale

In high-concurrency cloud environments, services frequently scale up, scale down, and undergo rolling updates. When a container termination signal (`SIGTERM`) is received, an abrupt process termination causes:
* Dropped in-flight client HTTP requests (producing HTTP 502/504 errors on clients).
* Corrupted database transactions and dangling locks.
* Uncommitted asynchronous jobs or partial outbox records.

Graceful shutdown ensures that a service stops accepting new work while providing in-flight operations a bounded window to complete cleanly.

---

## 2. Standard Spring Boot Graceful Shutdown Configuration

Every HirrApp service must declare the following properties in its base `application.yaml`:

```yaml
server:
  shutdown: graceful

spring:
  lifecycle:
    timeout-per-shutdown-phase: 30s
```

### 2.1 Configuration Semantics
1. **`server.shutdown: graceful`:**
   * Stops the embedded Tomcat/Netty web server from accepting new incoming HTTP connections immediately upon receiving `SIGTERM`.
   * Sends HTTP `Connection: close` headers on active responses.
   * Keeps existing worker threads alive until active HTTP requests finish or the phase timeout expires.
2. **`spring.lifecycle.timeout-per-shutdown-phase: 30s`:**
   * Defines a maximum bounded grace period of 30 seconds for active requests to complete.
   * If requests remain uncompleted after 30 seconds, Spring terminates them forcibly to prevent hanging processes.

---

## 3. Four-Phase Shutdown Workflow

```mermaid
sequenceDiagram
    participant K8s as Orchestrator (Kubernetes / Docker)
    participant Pod as Service Pod / JVM
    participant Client as Client Application
    participant DB as Authoritative Database

    K8s->>Pod: 1. Remove Pod from Service Endpoints (readiness fails)
    K8s->>Pod: 2. Send SIGTERM Signal
    Pod->>Pod: 3. Stop embedded Tomcat acceptor (reject new HTTP requests)
    Client->>Pod: In-flight HTTP request continues processing
    Pod->>DB: Complete active database transaction
    DB-->>Pod: Transaction committed
    Pod-->>Client: HTTP 200 Response sent (with Connection: close)
    Pod->>Pod: 4. Close HikariCP connection pool & beans
    Pod->>K8s: Process exits with return code 0
```

1. **Traffic Draining:** Orchestrator stops routing traffic to the pod.
2. **Signal Handling:** JVM catches `SIGTERM` and initiates Spring context shutdown hook.
3. **In-Flight Draining:** Active HTTP threads are allowed up to 30 seconds to complete execution.
4. **Resource Release:** HikariCP connection pools drain, thread pools shut down, and JVM exits cleanly.

---

## 4. Limitations & Async Operational Concerns

* **HTTP Draining vs. Background Jobs:** `server.shutdown: graceful` primarily governs embedded Tomcat HTTP request threads. It does NOT automatically pause or rollback scheduled `@Scheduled` tasks or Kafka consumer polling loops.
* **Transactional Outbox / Inbox Workers:** Background dispatch workers (e.g. `FeatureAnalyticsEventBuffer`, outbox publisher) must implement `SmartLifecycle` or destroy callbacks (`@PreDestroy`) to flush in-memory buffers before JVM termination.
* **Kubernetes Termination Grace Period:** The Kubernetes deployment pod specification `terminationGracePeriodSeconds` must be set to at least 45 seconds to accommodate Spring's 30-second phase timeout plus connection pool drain time:
  ```yaml
  spec:
    terminationGracePeriodSeconds: 45
  ```
