# HirrApp Notification & Email Microservices — Health & Readiness Model

**Document Reference:** `docs/architecture/notification-health-readiness-model.md`  
**Modules:** Module 08 & Module 34 — Service Discovery, Inter-Service Connectivity, Health & Centralized Observability  
**Status:** Approved & Implemented  
**Date:** October 31, 2026  
**Audience:** SREs, DevOps Engineers, Platform Architects  

---

## 1. Executive Summary & Core Principles

In high-reliability distributed systems:
> **An HTTP 200 from `/actuator/health` does not imply all systems are functional, and a single degraded dependency must not cause process termination.**

The HirrApp Notification & Email Microservices ecosystem strictly segregates **Liveness** from **Readiness**:
1. **Liveness (`/actuator/health/liveness`):** Indicates whether the JVM process is alive, un-deadlocked, and capable of executing bytecode. An external database outage or SMTP downtime **must never** trip the liveness probe, avoiding catastrophic Kubernetes restart storms.
2. **Readiness (`/actuator/health/readiness`):** Indicates whether the service is prepared to accept user and internal traffic. An outage of the authoritative PostgreSQL database trips readiness to `DOWN`, signaling the ingress router / Kubernetes Service to stop sending traffic to the affected pod until recovery.

---

## 2. Health Indicator Classification Matrix

| Component Probe | Owning Health Indicator | Included in Liveness? | Included in Readiness? | Degradability Policy |
| :--- | :--- | :--- | :--- | :--- |
| **JVM Runtime State** | `LivenessStateHealthIndicator` | **YES** | **YES** | Process crash / Fatal OOM trips liveness. |
| **PostgreSQL Database** | `DataSourceHealthIndicator` & `NotificationDeliveryHealthIndicator` | **NO** | **YES** | **Mandatory:** DB failure turns readiness DOWN; stops traffic ingress; liveness remains UP. |
| **Redis Cache Connectivity** | `NotificationDeliveryHealthIndicator` | **NO** | **NO** | **Degradable:** Cache failure reports `DEGRADED`; in-memory fallbacks allow service to remain ready. |
| **Email Delivery Engine**| `NotificationDeliveryHealthIndicator` | **NO** | **NO** | **Degradable:** When SMTP is disabled or degraded, moves to simulated sandbox or recovery queue; readiness remains UP. |
| **Realtime SSE Broker** | `NotificationDeliveryHealthIndicator` | **NO** | **NO** | **Degradable:** Active client connection degradation does not affect batch or REST readiness. |
| **Graceful Shutdown** | Spring Boot Graceful Shutdown | **NO** | **YES** | Signals readiness DOWN immediately on SIGTERM; allows 30-second drain for in-flight requests. |

---

## 3. Actuator Configuration & Endpoint Security

### 3.1 Actuator Web Exposure
Only `health`, `info`, `metrics`, and `prometheus` endpoints are exposed via HTTP:
```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus
  endpoint:
    health:
      show-details: when-authorized
      probes:
        enabled: true
      group:
        liveness:
          include: livenessState
        readiness:
          include: readinessState,db,notificationHealth
    prometheus:
      enabled: true
  metrics:
    export:
      prometheus:
        enabled: true
    tags:
      application: ${spring.application.name}
      environment: ${ENVIRONMENT:local}
```

### 3.2 Information Leakage Prevention
- Public unauthenticated calls to `/actuator/health` return only:
  ```json
  {"status":"UP"}
  ```
- Detailed component breakdowns (e.g. database connectivity, provider status, retention policies) require authenticated roles `ADMIN` or `SUPER_ADMIN`.
- Detailed operational metrics, traces, and alert evaluations are exposed to administrative operators via `/api/admin/observability/summary` and `/api/v1/admin/observability/summary` routed through `hyrrapp-gateway`.
