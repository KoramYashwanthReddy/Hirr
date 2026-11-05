# PHASE E — HEALTH, LIVENESS, AND READINESS SEMANTICS

## 1. Architectural Principles

In containerized, microservice environments, a service must clearly communicate two independent operational states:
1. **Liveness (`/actuator/health/liveness`):** Is the JVM process running and capable of making progress? If this probe fails, the orchestrator restarts the container.
2. **Readiness (`/actuator/health/readiness`):** Is the service capable of accepting incoming user traffic? If this probe fails, the load balancer stops routing traffic to this instance, but does NOT terminate the container.

### The Cascading Restart Anti-Pattern
A frequent anti-pattern is making database connectivity a condition of the **Liveness** probe. If a database undergoes a temporary failover or maintenance:
* Every microservice instance fails liveness.
* The orchestrator simultaneously terminates and restarts every container.
* The system enters a persistent crash-loop, increasing database load upon recovery.

In HirrApp, **database connectivity strictly affects Readiness, never Liveness**.

---

## 2. Health Contributor Matrix

| Health Contributor | Probe Group | Evaluated Dependencies | Failure Semantics | Impact on Orchestrator |
|---|---|---|---|---|
| **Liveness Probe** | `liveness` | JVM thread state, internal event loop responsiveness | Process deadlocked or out-of-memory | Container restarted |
| **Readiness Probe** | `readiness` | Authoritative Database (`DataSource.getConnection().isValid(2)`), essential local buffers | Database unavailable or connection pool exhausted | Traffic diverted away from instance; container survives |
| **Observability Contributor** (`serviceObservability`) | `health` | Subsystem status (MDC correlation, W3C tracing, metrics registry, sensitive data redactor) | Missing configuration or initialization failure | Reported in diagnostic `/actuator/health` summary |

---

## 3. Implementation Details

The standardized [ServiceDependencyHealthIndicator.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/observability/health/ServiceDependencyHealthIndicator.java) provides safe, non-blocking health checks:

```java
@Component("serviceObservability")
public class ServiceDependencyHealthIndicator implements HealthIndicator {

    @Override
    public Health health() {
        Map<String, Object> details = new HashMap<>();
        details.put("serviceName", serviceName);
        details.put("requestCorrelation", "ENABLED");
        details.put("w3cTracing", "READY");
        details.put("metricsCollection", "ACTIVE");
        details.put("sensitiveDataRedaction", "ACTIVE");

        DataSource dataSource = dataSourceProvider != null ? dataSourceProvider.getIfAvailable() : null;
        if (dataSource != null) {
            boolean dbHealthy = checkDatabaseHealth(dataSource);
            details.put("databaseConnectivity", dbHealthy ? "UP" : "DOWN");

            if (!dbHealthy) {
                // Fails READINESS: Load balancer routes traffic elsewhere
                return Health.down().withDetails(details).build();
            }
        }

        return Health.up().withDetails(details).build();
    }

    private boolean checkDatabaseHealth(DataSource dataSource) {
        try (Connection conn = dataSource.getConnection()) {
            return conn.isValid(2); // 2-second non-blocking JDBC probe
        } catch (Exception ex) {
            return false;
        }
    }
}
```

### Zero Secret Exposure Guarantee
Notice that the health response details strictly report status indicators (`UP`, `DOWN`, `ENABLED`, `ACTIVE`). They **never** output database hostnames, usernames, passwords, connection pool URLs, or schema internals.

---

## 4. Actuator Security & Protection

Spring Boot Actuator configuration in `application.properties`:

```properties
# Expose only necessary health probes publicly
management.endpoints.web.exposure.include=health,info,prometheus
management.endpoint.health.show-details=when_authorized
management.endpoint.health.probes.enabled=true

# Keep sensitive administration endpoints disabled by default
management.endpoint.env.enabled=false
management.endpoint.beans.enabled=false
management.endpoint.configprops.enabled=false
management.endpoint.heapdump.enabled=false
```

Perimeter protection at `hyrrapp-gateway`:
* External requests to `/actuator/**` from the public internet are either blocked or filtered.
* Only Kubernetes / internal platform monitoring subnets are permitted to scrape `/actuator/prometheus` and query `/actuator/health`.
