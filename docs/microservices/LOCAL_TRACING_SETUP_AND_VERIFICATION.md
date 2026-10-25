# Local Tracing Setup & Verification Guide

### 1. Zero-Dependency In-Memory Exporter (Default)
By default in tests and local development, HirrApp uses `InMemorySpanExporter`.
No external Jaeger, Zipkin, or OpenTelemetry Collector is required to run tests or develop features.
```properties
hyrrapp.tracing.enabled=true
hyrrapp.tracing.exporter-type=in-memory
hyrrapp.tracing.in-memory-capacity=5000
```

### 2. Optional OpenTelemetry Collector / Jaeger Setup
For local visual inspection using Docker Compose:
```yaml
services:
  jaeger:
    image: jaegertracing/all-in-one:1.54
    ports:
      - "16686:16686" # Jaeger UI
      - "4318:4318"   # OTLP HTTP receiver
```
Enable OTLP export in `application-local.yaml`:
```yaml
hyrrapp:
  tracing:
    enabled: true
    exporter-type: otlp
    otlp-endpoint: http://localhost:4318/v1/traces
```

### 3. Fail-Safe Guarantee
If Jaeger or the OTel collector is offline, `OtlpHttpSpanExporter` logs a debug failure and drops spans without blocking or crashing the application.\n