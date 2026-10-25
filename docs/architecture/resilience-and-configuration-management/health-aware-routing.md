# MODULE 06 — HEALTH-AWARE ROUTING & GRACEFUL DEGRADATION

## 1. Decoupled Health Probes: Liveness vs Readiness

To prevent cascading container restart storms across Kubernetes and Docker clusters, HirrApp strictly decouples **Liveness** from **Readiness**.

| Probe Type | Actuator Endpoint | Responsibilities & Failure Policy | Recovery Action |
|---|---|---|---|
| **Liveness** | `GET /actuator/health/liveness` | Asserts JVM runtime health (deadlock detection, internal thread responsiveness). **NEVER fails due to downstream dependency outages.** | Container restart by orchestrator |
| **Readiness** | `GET /actuator/health/readiness` | Verifies that authoritative local dependencies (e.g. local PostgreSQL database) are reachable. Downstream microservice outages do NOT mark the service unready if degraded fallbacks exist. | Traffic removal from service pool (no container restart) |

---

## 2. Dependency Health Indicators

### 2.1. Critical Database vs Optional Cache Distinction
Implemented in [`ProductionHealthIndicator.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/ProductionHealthIndicator.java) and [`ServiceDependencyHealthIndicator.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/observability/health/ServiceDependencyHealthIndicator.java):

```java
// Authoritative Database check: Critical for readiness
try {
    jdbcTemplate.queryForObject("SELECT 1", Integer.class);
    builder.withDetail("database", "UP");
} catch (Exception e) {
    builder.down().withDetail("database", "DOWN: " + e.getMessage());
}

// Distributed Cache (Redis) check: Optional (fail-open)
try {
    redisConnectionFactory.getConnection().ping();
    builder.withDetail("redis", "UP");
} catch (Exception e) {
    // Redis failure warns but DOES NOT mark service DOWN
    builder.withDetail("redis", "DEGRADED (Falling back to DB cache-aside)");
}
```

### 2.2. Gateway Health Indicator
[`GatewayHealthIndicator.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayHealthIndicator.java) tracks downstream routes without blocking ingress traffic. If a route target is unresponsive, the route is marked degraded while the gateway remains live and able to serve other microservices.

---

## 3. Graceful Draining & Process Shutdown

When a service container receives a `SIGTERM` signal during autoscaling, rolling deployment, or node maintenance:

```yaml
server:
  shutdown: graceful

spring:
  lifecycle:
    timeout-per-shutdown-phase: 30s
```

### Shutdown Lifecycle Sequence:
1. **Unregistration / Readiness Flap**: The orchestrator marks `/actuator/health/readiness` as `OUT_OF_SERVICE`. The load balancer stops routing new client requests to this instance.
2. **In-Flight Request Drain**: Active HTTP requests, in-flight transactions, and ongoing outbox dispatches are allowed up to 30 seconds to complete cleanly.
3. **Connection Pool Draining**: HikariCP completes pending queries and shuts down connections gracefully (`HikariPool-1 - Shutdown completed`).
4. **Clean Process Termination**: JVM exits with status code `0`, preventing connection resets (`ECONNRESET`) for end users.
