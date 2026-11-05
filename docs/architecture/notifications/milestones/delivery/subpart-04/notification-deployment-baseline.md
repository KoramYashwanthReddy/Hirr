# Notification Module 40: Deployment Baseline

## 1. Executive Summary & Objective
Module 40 establishes the authoritative deployment baseline, container packaging validation, independent executable verification, and performance readiness assessment for the **HirrApp Notification & Email Microservices Platform**.

This audit verifies whether the services comprising the notification architecture (`hyrrapp-common`, `hyrrapp-gateway`, `hyrrapp-notification-service`, `hyrrapp-billing-service`, and frontend clients) can be independently built, packaged into production container images, started in isolated runtimes with externalized configuration, operated safely under concurrent workloads, gracefully shut down, and rolled back in failure conditions.

## 2. Service Inventory & Deployment Boundaries

| Service Artifact | Type | Directory | Entry Point | Expected Packaging | Target Port |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`hyrrapp-common`** | Shared Library | `services/hyrrapp-common` | N/A | JAR (Library) | N/A |
| **`hyrrapp-gateway`** | Spring Boot Service | `services/hyrrapp-gateway` | `GatewayApplication` | Executable Fat JAR | `8080` |
| **`hyrrapp-notification-service`** | Spring Boot Service | `services/hyrrapp-notification-service` | `NotificationServiceApplication` | Executable Fat JAR | `8082` |
| **`hyrrapp-billing-service`** | Spring Boot Service | `services/hyrrapp-billing-service` | `BillingServiceApplication` | Executable Fat JAR | `8083` |
| **`hyrrapp-core-backend`** | Legacy Monolith | Root (`.`) | `CareertrackBackendApplication` | Executable Fat JAR | `8081` |
| **Frontend Web Client** | Static SPA | `frontend/` | N/A (`index.html`) | Nginx / Static Asset Host | `80` / `3000` |

## 3. Container & Orchestration Baseline
1. **Container Runtime Configuration**:
   - Dockerfile: Multi-stage / minimal runtime utilizing `eclipse-temurin:21-jre-alpine`.
   - Security: Runs strictly as non-root user `10001:10001` (`hyrrapp`).
   - Healthcheck: Actuator liveness polling (`wget --quiet --spider http://localhost:8082/actuator/health/liveness`).
   - JVM Flags: Container-aware memory allocation (`-XX:+UseContainerSupport`, `-XX:MaxRAMPercentage=75.0`, `-XX:+ExitOnOutOfMemoryError`).
2. **Docker Compose Orchestration (`docker-compose.microservices.yml`)**:
   - Network: `hyrrapp-ms-net` (bridge).
   - PostgreSQL: Container `postgres-services` mapped to host port `5433:5432`, strictly preserving developer host port `5432`.
   - Redis: Container `redis-services` mapped to host port `6380:6379`.
   - Kafka KRaft: Container `kafka-services` on port `9094`.
3. **Kubernetes Deployment Manifests (`deploy/k8s/`)**:
   - `00-namespace.yaml`: Dedicated `hyrrapp` namespace.
   - `01-serviceaccount-rbac.yaml`: Least-privilege ServiceAccount.
   - `02-configmap.yaml` & `03-secret-template.yaml`: Externalized runtime configurations.
   - `04-backend-deployment.yaml`: Rolling-update deployment strategy (`maxSurge: 25%`, `maxUnavailable: 0`).
   - `06-backend-hpa.yaml`: Horizontal Pod Autoscaler (target CPU 70%, memory 80%).
   - `07-backend-pdb.yaml`: Pod Disruption Budget (`minAvailable: 1`).
   - `08-network-policy.yaml`: Zero-trust network segmentation.

## 4. Configuration & Secrets Baseline
- All sensitive variables (`SPRING_DATASOURCE_PASSWORD`, `JWT_SECRET`, `HYRRAPP_INTERNAL_SERVICE_KEY`, `EMAIL_PROVIDER_API_KEY`) are externalized via environment variables.
- Production profiles (`application-prod.yaml`) strictly disable development credential fallbacks.
- Database URLs are dynamically injected (`SPRING_DATASOURCE_URL`).

