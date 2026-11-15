# Service Deployment Baseline, Containerization & Environment Provisioning

## 1. Executive Summary

This architecture document formally specifies the deployment baseline, containerization standards, and environment provisioning strategy for the HirrApp recruitment and enterprise support platform.

In alignment with **ADR-0001 (Modular Monolith Baseline)** and **ADR-0004 (Environment-Driven Deployment)** established in Modules 5–9, HirrApp operates as an **In-Application Modular Monolith Container**. Rather than decomposing the support platform into dozens of independently deployed microservice containers prematurely, the platform establishes a reproducible, hardened deployment baseline for the Spring Boot host container alongside essential managed backing services (PostgreSQL 16 and Redis 7).

---

## 2. Deployable Units & Infrastructure Topology

```
                         ┌──────────────────────────────────────────────┐
                         │           External Clients / Web UI          │
                         └──────────────────────┬───────────────────────┘
                                                │ Port 80 (HTTP)
                                                ▼
                         ┌──────────────────────────────────────────────┐
                         │  UNIT-HYRRAPP-FRONTEND (Nginx Alpine)        │
                         │  - Static Asset Server & Admin Dashboard     │
                         │  - Reverse Proxy for /api/**                 │
                         └──────────────────────┬───────────────────────┘
                                                │ Port 8080 (REST / Internal)
                                                ▼
                         ┌──────────────────────────────────────────────┐
                         │  UNIT-HYRRAPP-CORE (Spring Boot 4 / Java 21) │
                         │  - Multi-stage Hardened Runtime Image        │
                         │  - Non-Root Execution (UID 10001)            │
                         │  - In-App Modular Monolith Architecture      │
                         └──────────────┬────────────────────────┬──────┘
                                        │                        │
                   ┌────────────────────┘                        └────────────────────┐
                   ▼                                                                  ▼
┌──────────────────────────────────────┐                           ┌──────────────────────────────────────┐
│  postgres (PostgreSQL 16 Alpine)     │                           │  redis (Redis 7 Alpine)              │
│  - Port 5432 (Localhost bound)       │                           │  - Port 6379 (Localhost bound)       │
│  - Volume: hyrrapp_postgres_data     │                           │  - Volume: hyrrapp_redis_data        │
│  - Relational persistence            │                           │  - Distributed caching & rate limits │
└──────────────────────────────────────┘                           └──────────────────────────────────────┘
```

---

## 3. Container Image Hardening & Reproducibility

### 3.1 Multi-Stage Build Architecture
The production `Dockerfile` enforces a strict separation between build dependencies and runtime execution:
1. **Builder Stage (`maven:3.9.9-eclipse-temurin-21-alpine`):**
   - Resolves dependencies via Maven wrapper.
   - Compiles and packages application JAR (`target/hyrrapp.jar`).
   - Discards build tools, source code, and intermediate caches.
2. **Runtime Stage (`eclipse-temurin:21-jre-alpine`):**
   - Minimal JRE footprint (~180MB).
   - Contains only the compiled executable artifact and required runtime configurations.

### 3.2 Non-Root Least Privilege
- Dedicated unprivileged application user and group created: `hyrrapp:hyrrapp` with explicit UID/GID `10001:10001`.
- Runtime execution explicitly switches to `USER 10001:10001`.
- Root filesystem is read-only except for dedicated, explicitly mounted writable storage paths (`/app/data`, `/app/logs`).

### 3.3 JVM Container Ergonomics
The container entry point enforces JVM ergonomics tailored for containerized environments:
```bash
java \
  -XX:+UseContainerSupport \
  -XX:MaxRAMPercentage=75.0 \
  -XX:+ExitOnOutOfMemoryError \
  -Djava.security.egd=file:/dev/./urandom \
  -jar /app/app.jar
```

---

## 4. Environment Provisioning & Configuration Isolation

Configuration is strictly separated by environment profile, adhering to the configuration governance catalog established in Module 7:

| Environment | Spring Profile | Backing Database | Redis Status | Secret Management Strategy | Production DDL Mode |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Local Dev** | `dev` | `localhost:5432` | Optional / Disabled | `.env` local file (via `DotenvEnvironmentPostProcessor`) | `update` |
| **Integration Test** | `test` | In-Memory / Local | Disabled | In-memory `application-test.yaml` | `create-drop` |
| **Staging** | `staging` | `postgres:5432` | Enabled | Container environment variables | `validate` |
| **Production** | `prod` | Managed RDS / HA | Enabled | External Secret Vault (AWS Secrets Manager / Vault) | `validate` |

---

## 5. Health Checks & Graceful Shutdown

1. **Liveness Probe:** `/actuator/health/liveness` verifies that the JVM process is healthy and responsive.
2. **Readiness Probe:** `/actuator/health/readiness` verifies that database and backing services are initialized and ready to accept client traffic.
3. **Graceful Shutdown:** Configured via `server.shutdown=graceful` with a 30-second timeout (`spring.lifecycle.timeout-per-shutdown-phase=30s`). In-flight HTTP requests and active background tasks are allowed to finish cleanly before container SIGKILL.

---

## 6. Verification & Governance

Deployment compliance is tracked in [deployment-baseline-catalog.json](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/architecture/deployment-baseline-catalog.json) and inspected via the **HirrApp Deployment & Environment Management Center** frontend dashboard.

