# MODULE 50 — ARTIFACT AND CONTAINER GUIDE

## 1. Artifact Packaging & Naming Invariants
- **Maven Output Artifact**: `target/hyrrapp.jar`
- **Configuration**:
  ```xml
  <finalName>hyrrapp</finalName>
  <plugins>
      <plugin>
          <groupId>org.springframework.boot</groupId>
          <artifactId>spring-boot-maven-plugin</artifactId>
      </plugin>
  </plugins>
  ```
- **Provenance & SBOM**:
  - `cyclonedx-maven-plugin:2.9.1` automatically produces a standardized Software Bill of Materials:
    - XML format: `target/bom.xml`
    - JSON format: `target/bom.json`
  - Compliant with CycloneDX specification 1.6 including serial numbers and component hash digests.

---

## 2. Multi-Stage Hardened Dockerfile Specification

The production Dockerfile located at [Dockerfile](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/Dockerfile) enforces enterprise container security:

### Stage 1: Build & Package Stage
```dockerfile
FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder
WORKDIR /build
COPY pom.xml .
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn clean package -DskipTests -B
```

### Stage 2: Hardened Production Runtime Stage
```dockerfile
FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

# Unprivileged user & group
RUN addgroup -g 10001 -S hyrrapp && \
    adduser -u 10001 -S hyrrapp -G hyrrapp && \
    mkdir -p /app/data/documents /app/data/company-branding /app/data/invoices /app/logs && \
    chown -R hyrrapp:hyrrapp /app

COPY --from=builder --chown=hyrrapp:hyrrapp /build/target/hyrrapp.jar /app/app.jar

USER 10001:10001
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget --quiet --tries=1 --spider http://localhost:8080/actuator/health/liveness || exit 1

ENTRYPOINT ["java", \
  "-XX:+UseContainerSupport", \
  "-XX:MaxRAMPercentage=75.0", \
  "-XX:+ExitOnOutOfMemoryError", \
  "-Djava.security.egd=file:/dev/./urandom", \
  "-jar", "/app/app.jar"]
```

---

## 3. Container Verification Commands
To safely build and inspect the container locally without running against port 5432:
```bash
# 1. Build image
docker build -t hyrrapp:local .

# 2. Inspect non-root user
docker inspect --format '{{.Config.User}}' hyrrapp:local
# Expected: 10001:10001

# 3. Inspect healthcheck
docker inspect --format '{{.Config.Healthcheck.Test}}' hyrrapp:local
# Expected: [CMD-SHELL wget --quiet --tries=1 --spider http://localhost:8080/actuator/health/liveness || exit 1]
```
