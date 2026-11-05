# HUSP Module 54 — Load Balancing and Traffic Distribution

## 1. Traffic Routing Topology

Incoming HTTP search requests from web clients, mobile apps, and recruiter dashboards pass through an edge reverse proxy / load balancer (e.g. NGINX, HAProxy, AWS ALB, or Kubernetes Ingress) before reaching `hyrrapp-search-service` pods.

```
       [ Client Web / Recruiter Traffic ]
                       |
                       v
       [ Edge Load Balancer (Round Robin / Least Conn) ]
                       |
          +------------+------------+
          |                         |
          v                         v
  [ Pod 1 (Port 8088) ]     [ Pod 2 (Port 8088) ]
  - Spring Boot 3.3.5       - Spring Boot 3.3.5
  - Stateless JWT Auth      - Stateless JWT Auth
  - Local Bulkhead (50)     - Local Bulkhead (50)
```

---

## 2. Health Probes & Readiness Separation

To prevent traffic routing to pods during initialization, unrecoverable crashes, or index migrations:

### Liveness Probe (`GET /actuator/health/liveness`)
- **Purpose**: Validates JVM process is running and responding to HTTP requests.
- **Failure Action**: Orchestrator restarts the unresponsive pod.

### Readiness Probe (`GET /actuator/health/readiness`)
- **Purpose**: Validates database connectivity, OpenSearch cluster reachability (or degraded continuity mode active), and Redis connectivity.
- **Failure Action**: Load balancer temporarily detaches pod from the active routing pool.

---

## 3. Graceful Shutdown & Drain Invariants

Configured in `application.yaml`:
- `server.shutdown: graceful`
- `spring.lifecycle.timeout-per-shutdown-phase: 30s`

### Behavior during Rolling Restart / Scale-Down:
1. Pod receives `SIGTERM`.
2. Load balancer marks pod unhealthy and stops sending new HTTP requests.
3. Active in-flight search queries are allowed up to 30 seconds to complete and return responses.
4. Kafka consumers pause polling and commit last processed offsets cleanly.
5. HikariCP closes idle database connections.
6. Pod terminates with zero dropped search queries or uncommitted Kafka offsets.

