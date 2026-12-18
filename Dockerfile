# ==============================================================================
# HirrApp Production Multi-Stage Dockerfile (Java 21 LTS)
# Module 39: CI/CD, Containerization, and Production Deployment
# ==============================================================================

# ------------------------------------------------------------------------------
# Stage 1: Build & Package Stage
# ------------------------------------------------------------------------------
FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder

WORKDIR /build

# 1. Cache Maven dependencies layer
COPY pom.xml .
RUN mvn dependency:go-offline -B

# 2. Compile and package application (skipping tests; tests executed in CI pipeline)
COPY src ./src
COPY shared/mfa ./shared/mfa
COPY frontend ./frontend
RUN mvn clean package -DskipTests -B

# ------------------------------------------------------------------------------
# Stage 2: Hardened Production Runtime Stage
# ------------------------------------------------------------------------------
FROM eclipse-temurin:21-jre-alpine AS runtime

LABEL maintainer="HirrApp Platform Engineering" \
      service="hyrrapp-backend" \
      runtime="openjdk-21"

WORKDIR /app

# 1. Create dedicated non-root application user & group with explicit UID/GID
RUN addgroup -g 10001 -S hyrrapp && \
    adduser -u 10001 -S hyrrapp -G hyrrapp && \
    mkdir -p /app/data/documents \
             /app/data/company-branding \
             /app/data/invoices \
             /app/logs && \
    chown -R hyrrapp:hyrrapp /app

# 2. Copy compiled executable artifact from builder stage
COPY --from=builder --chown=hyrrapp:hyrrapp /build/target/hyrrapp.jar /app/app.jar

# 3. Enforce least-privilege non-root execution
USER 10001:10001

# 4. Expose default HTTP application port
EXPOSE 8080

# 5. Define container liveness healthcheck
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget --quiet --tries=1 --spider http://localhost:8080/actuator/health/liveness || exit 1

# 6. Configure JVM container ergonomics and signal-forwarding entrypoint
ENTRYPOINT ["java", \
  "-XX:+UseContainerSupport", \
  "-XX:MaxRAMPercentage=75.0", \
  "-XX:+ExitOnOutOfMemoryError", \
  "-Djava.security.egd=file:/dev/./urandom", \
  "-jar", "/app/app.jar"]