# ACTUATOR ENDPOINT EXPOSURE POLICY
## Management Surface Hardening, Authentication, and Health Disclosure Rules

**Module:** 24 — Metrics, Health & SLO Instrumentation  

---

### 1. Exposed Management Surface
In alignment with enterprise zero-trust security, Spring Boot Actuator endpoints are strictly minimized in `application.yaml`:
```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics
  endpoint:
    health:
      show-details: when_authorized
      roles: "ADMIN,SUPER_ADMIN"
      group:
        liveness:
          include: livenessState
        readiness:
          include: readinessState,db
      probes:
        enabled: true
```

### 2. Endpoint Access Control Matrix

| Endpoint Path | Access Level | Permitted Roles | Content Disclosed |
| :--- | :--- | :--- | :--- |
| `/actuator/health` | Public | Anonymous | Obscured aggregate status (`UP` / `DOWN`). Zero database URLs, IPs, or credentials. |
| `/actuator/health/liveness` | Public | Kubernetes / Ingress | Minimal probe status (`UP`) confirming JVM process health. |
| `/actuator/health/readiness`| Public | Kubernetes / Ingress | Readiness status (`UP`) confirming application can accept traffic. |
| `/actuator/info` | Public | Anonymous | Git commit, build version, application artifact name. |
| `/actuator/health/**` (Details) | Authenticated | `ADMIN`, `SUPER_ADMIN` | Detailed subsystem breakdowns, connection pools, and cache states. |
| `/actuator/metrics` | Authenticated | `ADMIN`, `SUPER_ADMIN` | Metric names catalog. |
| `/actuator/metrics/**` | Authenticated | `ADMIN`, `SUPER_ADMIN` | Individual metric series, dimensions, and counters. |
| `/actuator/env` | **DISABLED** | None | Completely disabled to prevent environment variable or secret leakage. |
| `/actuator/beans` | **DISABLED** | None | Disabled to prevent internal topology leakage. |
| `/actuator/heapdump` | **DISABLED** | None | Disabled to prevent memory exfiltration. |

### 3. Security Implementation in SecurityConfig
In `SecurityConfig.java`:
```java
// Public Probe Access for Kubernetes Load Balancers
.requestMatchers("/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness", "/actuator/info").permitAll()

// Protected Diagnostic Telemetry
.requestMatchers("/actuator/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
```
