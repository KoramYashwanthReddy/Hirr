# Module 08 — Health Checks, Liveness vs. Readiness & Credential Sanitization

## 1. Health Probe Taxonomy & Semantics

In cloud-native microservices environments (Kubernetes, ECS, Docker Swarm), improper health check configuration is a primary source of cascading outages and routing failures. If a dependency outage (e.g. transient database connection timeout) trips a **Liveness Probe**, the orchestrator restarts the pod container, inducing crash-loops and amplifying traffic storms.

Module 08 strictly separates **Process Liveness**, **Application Readiness**, and **Dependency Health**:

| Probe Type | Actuator Endpoint | Primary Objective | Failure Action by Platform | Triggering Conditions |
| :--- | :--- | :--- | :--- | :--- |
| **Liveness Probe** | `/actuator/health/liveness` | Verify JVM process is running and not deadlocked. | Orchestrator terminates and restarts container. | JVM crash, fatal unrecoverable deadlock, internal threading loop hang. |
| **Readiness Probe** | `/actuator/health/readiness` | Verify service instance is ready to receive and process traffic. | Pod is removed from Service endpoint routing table; zero traffic sent. | Authoritative database unreachable, connection pool exhausted, schema migration in progress. |
| **Startup Probe** | `/actuator/health/liveness` | Allow cold-start initialization before liveness checks begin. | Delays liveness probe failure count until initial startup completes. | Heavy Spring Boot classloading, Flyway migrations, cache warming. |
| **Dependency Health** | Custom indicators (`ServiceDependencyHealthIndicator`) | Report internal and downstream subsystem telemetry without killing container. | Logged and collected by Prometheus metrics; triggers alert. | Cache fallback to memory, Redis degradation, downstream service degradation. |

---

## 2. Implementation: `ServiceDependencyHealthIndicator`

Both `hyrrapp-common` and the deployable applications incorporate `ServiceDependencyHealthIndicator`, providing standardized health contributor behavior:

```java
@Component("serviceObservability")
@Slf4j
public class ServiceDependencyHealthIndicator implements HealthIndicator {

    private final ObjectProvider<DataSource> dataSourceProvider;
    private final String serviceName;

    // Checks authoritative database health via JDBC connection validation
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
                // Readiness failure: Service cannot accept traffic when its authoritative DB is down
                return Health.down().withDetails(details).build();
            }
        } else {
            // Stateless services (e.g., API Gateway) do not require a direct database
            details.put("databaseConnectivity", "NOT_REQUIRED");
        }

        return Health.up().withDetails(details).build();
    }
}
```

---

## 3. Kubernetes Manifest Probe Specifications

From [`deploy/k8s/04-backend-deployment.yaml`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/deploy/k8s/04-backend-deployment.yaml#L80-L108):

```yaml
          startupProbe:
            httpGet:
              path: /actuator/health/liveness
              port: http
            initialDelaySeconds: 15
            periodSeconds: 5
            timeoutSeconds: 3
            failureThreshold: 30
          livenessProbe:
            httpGet:
              path: /actuator/health/liveness
              port: http
            initialDelaySeconds: 10
            periodSeconds: 15
            timeoutSeconds: 5
            failureThreshold: 3
          readinessProbe:
            httpGet:
              path: /actuator/health/readiness
              port: http
            initialDelaySeconds: 10
            periodSeconds: 10
            timeoutSeconds: 5
            failureThreshold: 2
          lifecycle:
            preStop:
              exec:
                command: ["sh", "-c", "sleep 15"]
```

### 3.1 Graceful Shutdown & Traffic Draining

- **PreStop Hook**: The `sleep 15` hook delays container termination signals, giving `kube-proxy` and ingress controllers sufficient time to deregister the pod IP from active load-balancing endpoints.
- **Graceful Shutdown**: All services configure `server.shutdown: graceful` and `spring.lifecycle.timeout-per-shutdown-phase: 30s`, ensuring in-flight HTTP requests and database transactions complete before the JVM halts.

---

## 4. Credential Sanitization & Zero-Leakage Guarantee

Health endpoints must never expose sensitive internal topology or secrets to unauthorized callers:

1. **Actuator Endpoint Exposure**:
   Actuator web endpoints are strictly locked down to `health, info, metrics`. High-risk endpoints (`env`, `heapdump`, `beans`, `configprops`) are completely excluded from web exposure.
2. **Authorized Detail Visibility**:
   Configured as `management.endpoint.health.show-details: when_authorized`. Anonymous callers receive only `{"status": "UP"}` or `{"status": "DOWN"}` without internal subsystem breakdowns.
3. **Payload Sanitization**:
   As verified by `ServiceRuntimeAndHealthContractsTest` and `Module08ServiceRoutingAndHealthCheckTest`, health contributor payloads strictly redact:
   - Database passwords, user credentials, and authentication secrets.
   - Database connection strings (`jdbc:postgresql://...`).
   - Downstream bearer tokens or HMAC signing keys.

