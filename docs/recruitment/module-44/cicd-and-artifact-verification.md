# HirrApp Module 44: CI/CD Pipeline & Artifact Verification

## 1. CI/CD Pipeline Architecture & Workflows

HirrApp maintains two complementary GitHub Actions CI/CD workflows:

### 1.1 Monolithic CI/CD Pipeline (`.github/workflows/ci-cd.yml`)
- **Triggers:** Push & Pull Requests to `main`, `master`, `develop`.
- **Stages:**
  1. **Build & Unit Test:** Sets up JDK 21 and Node.js 20; compiles main & test sources; runs fast unit & architecture test suite; runs frontend JavaScript contract tests (`node --test src/test/javascript/*.test.mjs`).
  2. **Package & Artifact Verification:** Executes `mvn package -DskipTests`; verifies presence and integrity of `target/hyrrapp.jar`.
  3. **CycloneDX SBOM Generation:** Produces `application.cdx.json` with BOM version 1.6.
  4. **Container Build & Linting:** Lints Dockerfile with Hadolint; builds hardened multi-stage image.

### 1.2 Microservices CI Pipeline (`.github/workflows/microservices-ci.yml`)
- **Triggers:** Changes to `services/**` or `.github/workflows/microservices-ci.yml`.
- **Stages:**
  1. **Reactor Validation:** Validates `services/pom.xml` reactor ordering.
  2. **Service Matrix Build & Packaging:** Runs parallel test and packaging jobs across candidate services (`hyrrapp-common`, `hyrrapp-gateway`, `hyrrapp-notification-service`, `hyrrapp-billing-service`, `hyrrapp-jobs-service`, `hyrrapp-applications-service`).
  3. **Vulnerability Scanning:** Runs Trivy vulnerability scanner on dependencies (`aquasecurity/trivy-action@0.28.0`).

---

## 2. Hardened Multi-Stage Container Definition (`Dockerfile`)

```dockerfile
# Stage 1: Build Stage (Eclipse Temurin 21 + Maven 3.9)
FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder
WORKDIR /build
COPY pom.xml .
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn clean package -DskipTests -B

# Stage 2: Hardened Production Runtime Stage
FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

# Dedicated non-root application user & group (UID/GID 10001)
RUN addgroup -g 10001 -S hyrrapp && \
    adduser -u 10001 -S hyrrapp -G hyrrapp && \
    mkdir -p /app/data/documents /app/data/company-branding /app/data/invoices /app/logs && \
    chown -R hyrrapp:hyrrapp /app

COPY --from=builder --chown=hyrrapp:hyrrapp /build/target/hyrrapp.jar /app/app.jar
USER 10001:10001
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget --quiet --tries=1 --spider http://localhost:8080/actuator/health/liveness || exit 1

ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-XX:+ExitOnOutOfMemoryError", "-Djava.security.egd=file:/dev/./urandom", "-jar", "/app/app.jar"]
```

---

## 3. Artifact Traceability & SBOM Verification

- Every Maven build executes `cyclonedx-maven-plugin:2.9.1`.
- The plugin inspects all 135 runtime and test dependencies and generates a cryptographically serial-numbered CycloneDX SBOM v1.6 attached to the build output.
- The SBOM file is located at `target/classes/META-INF/sbom/application.cdx.json` and bundled inside `hyrrapp.jar` for supply-chain security auditing.

