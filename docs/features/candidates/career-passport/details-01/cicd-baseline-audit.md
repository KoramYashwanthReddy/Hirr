# MODULE 50 — CI/CD AND DEPLOYMENT BASELINE AUDIT

## 1. Existing Pipeline Architecture & Tooling

HirrApp utilizes **GitHub Actions** as its primary CI/CD platform, with pipelines defined under `.github/workflows/`:
1. `ci-cd.yml`: Main monolithic CI/CD pipeline covering build, unit tests, fast contract tests, container verification, isolated integration tests, smoke tests, and Playwright browser E2E verification.
2. `microservices-ci.yml`: Path-filtered CI workflow for microservice aggregator submodules under `services/**`.
3. `microservices-release.yml`: Release publishing workflow building container images and CycloneDX SBOMs.
4. `postgres-integration-tests.yml`: Path-filtered database integration workflow executed against an isolated PostgreSQL container running on port 5433.
5. `postgres-verification.yml`: Comprehensive database schema verification and migration test workflow.

---

## 2. Actual Deployment Boundaries

### Architecture Reality
- **Primary Runtime Packaging**: HirrApp packages as a single executable Spring Boot JAR (`target/hyrrapp.jar`) using `finalName: hyrrapp`.
- **Microservices Aggregator**: A Maven aggregator exists under `services/pom.xml` defining candidate services (`hyrrapp-jobs-service`, `hyrrapp-applications-service`, `hyrrapp-billing-service`, `hyrrapp-gateway`, etc.).
- **Coupling Reality**:
  - The monolithic application shares a unified Spring application context, shared JPA entities, and a single database schema.
  - The microservice modules under `services/` share the `hyrrapp-common` dependency and database models.
  - **Conclusion**: HirrApp operates as a **modular monolith** with high domain cohesion, not an independently deployed microservice cluster.

---

## 3. PostgreSQL Port 5432 Safety Gate Audit

Prior to Module 50:
- `ci-cd.yml` contained `ports: - 5432:5432` in the runner service definition and `SPRING_DATASOURCE_URL: jdbc:postgresql://localhost:5432/hyrrapp_test`.
- This violated Non-Negotiable Safety Rule 3.1: **Never connect to, inspect through SQL, modify, migrate, seed, or run tests against PostgreSQL port 5432**.
- **Action Taken in Module 50**:
  - Updated `ci-cd.yml` to bind disposable PostgreSQL containers to port `5433:5432`.
  - Configured `SPRING_DATASOURCE_URL: jdbc:postgresql://localhost:5433/hyrrapp_test`.
  - Added automated guardrail test `Module50CicdPipelineAndDeploymentTest.shouldVerifyWorkflowsDoNotExposeOrTargetHostPort5432` to mathematically scan all workflow YAML files and prevent port 5432 mapping or connection strings.

---

## 4. Smoke Test Tooling Gap and Remediation

- **Gap**: `ci-cd.yml` invoked `node scripts/smoke-test.mjs --target=http://localhost:8080`, but `scripts/` directory was missing from the repository.
- **Remediation**:
  - Implemented `scripts/smoke-test.mjs`: Node.js smoke runner probing liveness (`/actuator/health/liveness`), readiness (`/actuator/health/readiness`), public billing plans (`/api/billing/plans`), security barrier (`/api/profile/me`), static asset delivery (`/`), and error contracts (`/api/v1/jobs/9999999`).
  - Implemented `scripts/smoke-test.ps1`: PowerShell runner for Windows developer workstations.

---

## 5. Security & Secret Management Baseline

- `.env.example` provides explicit placeholders (`SPRING_DATASOURCE_URL`, `JWT_SECRET`, `REDIS_HOST`, `DB_PASSWORD`) without hardcoded secrets.
- `.dockerignore` excludes `.git`, `.env`, and `target/` directories.
- CycloneDX Maven plugin (`cyclonedx-maven-plugin:2.9.1`) generates standardized Software Bill of Materials (SBOM) in JSON/XML formats on every package execution.
- Dockerfile enforces unprivileged runtime execution via non-root user `10001:10001` (`hyrrapp:hyrrapp`).
