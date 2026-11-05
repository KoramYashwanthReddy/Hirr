# HirrApp Microservices Observability & Operational Readiness Standard

## 1. Observability Architecture

Every microservice must integrate with the centralized observability stack established in Module 34:
- **Logging**: SLF4J / Logback with MDC context logging (`traceId`, `corrId`, `tenantId`).
- **Metrics**: Micrometer exporting to Prometheus endpoint (`/actuator/prometheus`).
- **Health Probes**: Spring Boot Actuator `/actuator/health/liveness` and `/actuator/health/readiness`.
- **Distributed Tracing**: W3C `traceparent` propagation across HTTP calls and message headers.

---

## 2. Health & Readiness Probes

Container orchestrators (Kubernetes / ECS) use separate probes to manage pod lifecycle:

### 2.1 Liveness Probe (`/actuator/health/liveness`)
- **Purpose**: Checks whether the JVM process is alive and internal event loops are responsive.
- **Rule**: Must NEVER be coupled to external databases, Redis, or third-party APIs. A temporary database blip must not trigger liveness failure, which would induce cascading container restarts across the cluster.

### 2.2 Readiness Probe (`/actuator/health/readiness`)
- **Purpose**: Checks whether the service is ready to accept incoming user traffic.
- **Rule**: Validates database connectivity, cache connection, and warm caches. If unhealthy, the service is removed from the load balancer rotation while remaining running to recover.

---

## 3. Structured MDC Logging Format

Logs must output structured correlation headers for centralized log ingestion:

```
2026-11-01 01:25:00.123 INFO  [http-nio-8080-exec-1] [traceId=4bf92f3577b34da6a3ce929d0e0e4736] [corrId=c1a2b3] [tenantId=10] c.h.t.c.TemplateItemController - Template item created successfully
```

### Sensitive Data Redaction
- Services must NEVER log raw credentials, JWT tokens, credit card numbers, or full PII payloads.
- Passwords and tokens must be masked using `SensitiveDataRedactor` from `hyrrapp-common`.

