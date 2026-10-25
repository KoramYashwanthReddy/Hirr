# HirrApp Container Builds & Hardening Specification

## 1. Containerization Principles & Standards

Every container image built across the HirrApp platform adheres to strict container security, minimal footprint, and production observability standards:

1. **Minimal Distroless / Alpine Base:** Built upon `eclipse-temurin:21-jre-alpine` (official OpenJDK 21 Alpine JRE) to minimize CVE attack surfaces (~180MB total size).
2. **Least Privilege Non-Root Execution:** Containers never execute as root. Dedicated system user and group `10001:10001` (`hyrrapp`) are created, owning `/app` and log directories.
3. **Multi-Stage & Context Isolation:** Dedicated `.dockerignore` files prevent local build caches, class files, environment files (`.env*`), and security credentials (`*.pem`, `*.key`) from entering the build context.
4. **JVM Ergonomics in Containers:** Explicit runtime JVM flags ensure the JVM respects cgroup resource limits and handles OOM gracefully:
   - `-XX:+UseContainerSupport`
   - `-XX:MaxRAMPercentage=75.0`
   - `-XX:+ExitOnOutOfMemoryError`
   - `-Djava.security.egd=file:/dev/./urandom`
5. **Configurable Server Ports & Graceful Shutdown:** Ports and database URLs are externalized through standard Spring Boot environment variables. Graceful shutdown (`server.shutdown=graceful`) allows 30 seconds for in-flight requests to complete before terminating.
6. **Built-in Health Checks:** Embedded Docker `HEALTHCHECK` with HTTP probes against Spring Boot Actuator endpoints.

---

## 2. Service Dockerfile Inventory

### A. Root Application Monolith (`Dockerfile`)

- **Location:** `Dockerfile`
- **Build Strategy:** Multi-stage build (Stage 1: `maven:3.9.9-eclipse-temurin-21-alpine`, Stage 2: `eclipse-temurin:21-jre-alpine`)
- **Build Context:** Repository root
- **Base Image:** `eclipse-temurin:21-jre-alpine`
- **Runtime User:** `10001:10001` (`hyrrapp`)
- **Port:** `8080` (or `8081` in cluster)
- **Healthcheck:**
  ```dockerfile
  HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD wget --quiet --tries=1 --spider http://localhost:8080/actuator/health/liveness || exit 1
  ```
- **Entrypoint:**
  ```dockerfile
  ENTRYPOINT ["java", \
    "-XX:+UseContainerSupport", \
    "-XX:MaxRAMPercentage=75.0", \
    "-XX:+ExitOnOutOfMemoryError", \
    "-Djava.security.egd=file:/dev/./urandom", \
    "-jar", "/app/app.jar"]
  ```

---

### B. API Gateway Service (`services/hyrrapp-gateway/Dockerfile`)

- **Location:** `services/hyrrapp-gateway/Dockerfile`
- **Build Strategy:** Hardened runtime image consuming pre-tested artifact via `ARG JAR_FILE`
- **Build Context:** `services/hyrrapp-gateway`
- **Base Image:** `eclipse-temurin:21-jre-alpine`
- **Runtime User:** `10001:10001` (`hyrrapp`)
- **Exposed Port:** `8080` (`${GATEWAY_PORT:8080}`)
- **Healthcheck:**
  ```dockerfile
  HEALTHCHECK --interval=15s --timeout=5s --start-period=30s --retries=3 \
    CMD wget --quiet --tries=1 --spider http://localhost:8080/actuator/health/liveness || exit 1
  ```
- **Configuration Environment Variables:**
  - `GATEWAY_PORT`: HTTP listener port (default `8080`).
  - `CORE_SERVICE_URL`: URL to root monolith/core backend (default `http://localhost:8081`).
  - `NOTIFICATION_SERVICE_URL`: URL to notification service (default `http://localhost:8082`).
  - `BILLING_SERVICE_URL`: URL to billing service (default `http://localhost:8083`).
  - `INTERNAL_SERVICE_KEY`: Cryptographic HMAC shared key for internal routing validation.

---

### C. Notification Service (`services/hyrrapp-notification-service/Dockerfile`)

- **Location:** `services/hyrrapp-notification-service/Dockerfile`
- **Build Strategy:** Hardened runtime image consuming pre-tested artifact via `ARG JAR_FILE`
- **Build Context:** `services/hyrrapp-notification-service`
- **Base Image:** `eclipse-temurin:21-jre-alpine`
- **Runtime User:** `10001:10001` (`hyrrapp`)
- **Exposed Port:** `8082` (`${NOTIFICATION_SERVICE_PORT:8082}`)
- **Healthcheck:**
  ```dockerfile
  HEALTHCHECK --interval=15s --timeout=5s --start-period=30s --retries=3 \
    CMD wget --quiet --tries=1 --spider http://localhost:8082/actuator/health/liveness || exit 1
  ```
- **Configuration Environment Variables:**
  - `NOTIFICATION_SERVICE_PORT`: HTTP listener port (default `8082`).
  - `SPRING_DATASOURCE_URL`: PostgreSQL connection URL (e.g. `jdbc:postgresql://postgres:5432/hyrrapp_notification`).
  - `SPRING_DATASOURCE_USERNAME`: Database user.
  - `SPRING_DATASOURCE_PASSWORD`: Database password.
  - `INTERNAL_SERVICE_KEY`: Shared HMAC key for incoming inter-service calls.

---

### D. Billing & Subscriptions Service (`services/hyrrapp-billing-service/Dockerfile`)

- **Location:** `services/hyrrapp-billing-service/Dockerfile`
- **Build Strategy:** Hardened runtime image consuming pre-tested artifact via `ARG JAR_FILE`
- **Build Context:** `services/hyrrapp-billing-service`
- **Base Image:** `eclipse-temurin:21-jre-alpine`
- **Runtime User:** `10001:10001` (`hyrrapp`)
- **Exposed Port:** `8083` (`${BILLING_SERVICE_PORT:8083}`)
- **Healthcheck:**
  ```dockerfile
  HEALTHCHECK --interval=15s --timeout=5s --start-period=30s --retries=3 \
    CMD wget --quiet --tries=1 --spider http://localhost:8083/actuator/health/liveness || exit 1
  ```
- **Configuration Environment Variables:**
  - `BILLING_SERVICE_PORT`: HTTP listener port (default `8083`).
  - `SPRING_DATASOURCE_URL`: PostgreSQL connection URL (e.g. `jdbc:postgresql://postgres:5432/hyrrapp_billing`).
  - `SPRING_DATASOURCE_USERNAME`: Database user.
  - `SPRING_DATASOURCE_PASSWORD`: Database password.
  - `STRIPE_API_KEY`: External payment processor key.
  - `STRIPE_WEBHOOK_SECRET`: Webhook cryptographic verification secret.
  - `INTERNAL_SERVICE_KEY`: Shared HMAC key for internal verification queries.

---

## 3. Docker Ignore Context Strategy

To eliminate unintended bloat and accidental leakage of sensitive files into image layers, every service possesses a `.dockerignore` file containing:

```
# Git & Version Control
.git/
.gitignore
.gitattributes
.github/

# IDE & Editor files
.idea/
*.iml
.vscode/
.eclipse/
*.swp
*.swo

# Environment & Secrets (NEVER COPY SECRETS INTO IMAGE CONTEXT)
.env
.env.*
*.pem
*.key
*.pkcs12

# Documentation
docs/
*.md

# Source files & tests when building from packaged artifact
src/
target/*
!target/*.jar

# Logs & temp
logs/
*.log
```

---

## 4. Image Naming Convention & OCI Metadata

When published via `.github/workflows/microservices-release.yml`, images are tagged following the OpenContainers specification:

- **Registry:** `ghcr.io/koramyashwanthreddy/<service>`
- **Tags:**
  - Immutable Commit SHA: `:<git-sha>` (e.g. `ghcr.io/koramyashwanthreddy/hyrrapp-gateway:a1b2c3d`)
  - Semantic Version: `:<version>` (e.g. `ghcr.io/koramyashwanthreddy/hyrrapp-gateway:0.0.1-SNAPSHOT`)
  - Floating Latest: `:latest`
- **OCI Labels Attached:**
  - `org.opencontainers.image.title`
  - `org.opencontainers.image.description`
  - `org.opencontainers.image.source`
  - `org.opencontainers.image.revision`
  - `org.opencontainers.image.version`
  - `org.opencontainers.image.vendor`

---

## 5. Local Smoke Testing & Execution Status

- **Static Dockerfile Validation:** PASSED. All syntax, non-root user declarations, multi-stage directives, and healthcheck commands verified.
- **Local Container Daemon Status:** The local Windows host environment currently has no active Docker daemon (`Could not find a valid Docker environment`).
- **CI Container Execution:** Container building, non-root user verification (`docker inspect`), and Trivy container scanning are configured to run automatically in `.github/workflows/microservices-ci.yml` on Ubuntu runners.
