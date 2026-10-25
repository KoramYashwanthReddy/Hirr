# MODULE 50 — PIPELINE ARCHITECTURE

## 1. CI/CD Workflow Pipeline Topology

HirrApp implements a 3-stage delivery pipeline orchestrated via GitHub Actions in [.github/workflows/ci-cd.yml](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/.github/workflows/ci-cd.yml):

```mermaid
graph TD
    A[Push / PR Trigger] --> B[Stage 1: Build & Fast Unit/Contract Tests]
    B --> C[Stage 2: Container Image Build & Security Linting]
    B --> D[Stage 3: Integration, Smoke & Browser E2E Tests]
    C --> E[Packaged Artifacts & SBOM Generation]
    D --> E
    E --> F[Staging Deployment / Release Gate]
```

---

## 2. Detailed Stage Breakdown

### Stage 1: Build, Compilation, Unit & Contract Tests
- **Runner**: `ubuntu-latest`
- **Toolchains**: JDK 21 (Temurin), Node.js 20
- **Actions**:
  1. `actions/checkout@v4`
  2. Maven test compilation: `mvn test-compile -B`
  3. Fast Java Unit & Architecture Tests:
     ```bash
     mvn test -Dtest="EnterpriseContractPricingEngineTest,Module37DistributedResilienceTest,Module38PerformanceAndScalabilityTest,Module39DeploymentReadinessTest,Module49DistributedObservabilityAndResilienceTest,SharedObservabilityAndCorrelationTest,Module04ApiAndEventContractGuardrailTest,EnterpriseApiAndEventContractTest,Module50CicdPipelineAndDeploymentTest" -B
     ```
  4. Frontend Contract Tests: `node --test src/test/javascript/*.test.mjs`
  5. Package Spring Boot Executable JAR: `mvn package -DskipTests -B`
  6. Artifact Verification: Verify `target/hyrrapp.jar` exists and generate artifact upload (`actions/upload-artifact@v4`).

### Stage 2: Container Image Build & Security Validation
- **Dependencies**: Depends on `build-and-unit-test`.
- **Actions**:
  1. Set up Docker Buildx (`docker/setup-buildx-action@v3`).
  2. Multi-stage build with Docker Buildx (`docker/build-push-action@v5`).
  3. Security Verification:
     - Verify unprivileged non-root user: `docker inspect --format '{{.Config.User}}' hyrrapp:${{ github.sha }}` is `10001:10001` or `hyrrapp:hyrrapp`.
     - Health check inspection: Verify `/actuator/health/liveness` is defined.

### Stage 3: Integration, Browser E2E & Smoke Verification
- **Dependencies**: Depends on `build-and-unit-test`.
- **Services Attached**:
  - `postgres`: image `postgres:16-alpine`, ports mapped to `5433:5432` (strictly avoiding 5432!).
  - `redis`: image `redis:7-alpine`, port `6379:6379`.
- **Actions**:
  1. Download packaged artifact: `target/hyrrapp.jar`.
  2. Start Spring Boot process:
     ```bash
     nohup java -jar target/hyrrapp.jar --spring.profiles.active=test > spring-boot-test.log 2>&1 &
     ```
  3. Wait for Application Readiness via `/actuator/health/liveness` probe.
  4. Automated Post-Deployment Smoke Tests:
     ```bash
     node scripts/smoke-test.mjs --target=http://localhost:8080
     ```
  5. Browser E2E Playwright Tests: `node src/test/javascript/browser-e2e.mjs`.
  6. Graceful shutdown of Spring Boot server (SIGTERM `kill -15`).
  7. Upload Surefire test reports and Playwright screenshot artifacts.

---

## 3. Concurrency and Least-Privilege Permissions
- **Concurrency**:
  ```yaml
  concurrency:
    group: ${{ github.workflow }}-${{ github.ref }}
    cancel-in-progress: true
  ```
- **Permissions**:
  ```yaml
  permissions:
    contents: read
  ```
- Deployment and package publishing jobs explicitly require elevated write permissions only in the `microservices-release.yml` workflow, guarded by protected release triggers.
