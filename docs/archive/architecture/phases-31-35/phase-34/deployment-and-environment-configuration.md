# HirrApp Module 34 — Deployment and Environment Configuration

## 1. Overview

HirrApp supports differentiated observability configurations across development, staging, and production environments through externalized Spring Boot properties and environment variables.

---

## 2. Environment Configuration Matrix

| Configuration Variable | Development | Staging | Production | Description |
| :--- | :--- | :--- | :--- | :--- |
| `HYRRAPP_TRACING_ENABLED` | `true` | `true` | `true` | Distributed tracing master switch |
| `HYRRAPP_TRACING_SAMPLE_RATE`| `1.0` (100%) | `0.5` (50%) | `0.1` (10%) | Head-based probabilistic sampling ratio |
| `HYRRAPP_TRACING_EXPORTER_TYPE`| `in-memory` | `otlp` | `otlp` | Span exporter mechanism |
| `HYRRAPP_TRACING_OTLP_ENDPOINT`| `http://localhost:4318/v1/traces` | `http://otel-collector:4318/v1/traces` | `https://telemetry.internal.hyrrapp.com/v1/traces` | OTLP HTTP collector target |
| `HYRRAPP_TRACING_IN_MEMORY_CAPACITY` | `1000` | `5000` | `5000` | Max in-memory spans retained |
| `HYRRAPP_TRACING_SANITIZE_ATTRIBUTES` | `true` | `true` | `true` | Sensitive credential strip guarantee |
| `LOGGING_LEVEL_ROOT` | `INFO` | `INFO` | `WARN` | Root log level |
| `LOGGING_LEVEL_HYRRAPP` | `DEBUG` | `INFO` | `INFO` | HirrApp package log level |
| `MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE`| `health,info,metrics,prometheus` | `health,info,metrics,prometheus` | `health,info,metrics,prometheus` | Actuator exposed endpoints |

---

## 3. Kubernetes Manifest Snippet

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: hyrrapp-service
  labels:
    app: hyrrapp
spec:
  replicas: 3
  template:
    metadata:
      labels:
        app: hyrrapp
    spec:
      containers:
        - name: hyrrapp
          image: hyrrapp:0.0.1-SNAPSHOT
          env:
            - name: HYRRAPP_TRACING_ENABLED
              value: "true"
            - name: HYRRAPP_TRACING_ENVIRONMENT
              value: "production"
            - name: HYRRAPP_TRACING_SAMPLE_RATE
              value: "0.1"
            - name: HYRRAPP_TRACING_EXPORTER_TYPE
              value: "otlp"
            - name: HYRRAPP_TRACING_OTLP_ENDPOINT
              value: "http://otel-collector.monitoring.svc:4318/v1/traces"
          livenessProbe:
            httpGet:
              path: /actuator/health/liveness
              port: 8080
            initialDelaySeconds: 30
            periodSeconds: 10
            timeoutSeconds: 3
            failureThreshold: 3
          readinessProbe:
            httpGet:
              path: /actuator/health/readiness
              port: 8080
            initialDelaySeconds: 20
            periodSeconds: 10
            timeoutSeconds: 3
            failureThreshold: 3
```

