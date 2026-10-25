# HirrApp CI/CD Architecture & Workflow Specification

## 1. Pipeline Topology & Separation of Concerns

The HirrApp delivery pipeline enforces strict separation between untrusted pull-request validation, integration verification, and privileged container release publishing.

```mermaid
flowchart TD
    subgraph Triggers
        PR[Pull Request Opened / Updated]
        Push[Push to main / develop]
        ReleaseTag[Published Release / Release Tag]
    end

    subgraph CI_Pipelines[Automated Validation (Least Privilege: contents: read)]
        PR --> PathFilter{Path Evaluation}
        Push --> PathFilter
        
        PathFilter -->|services/**, pom.xml| MS_CI[microservices-ci.yml]
        PathFilter -->|src/**, pom.xml| Mono_CI[ci-cd.yml]
        PathFilter -->|db/**, schema.sql| PG_CI[postgres-integration-tests.yml]

        MS_CI --> Stage1[1. Validate Reactor & Hadolint]
        Stage1 --> Stage2[2. Matrix Unit Tests & CycloneDX SBOM]
        Stage2 --> Stage3[3. Dry-Run Docker Build & User Verification]
    end

    subgraph CD_Pipeline[Release & Publishing (Privileged: packages: write)]
        ReleaseTag --> MS_Release[microservices-release.yml]
        MS_Release --> BuildRelease[Maven Package & CycloneDX 1.6]
        BuildRelease --> GHCRLogin[Login to ghcr.io]
        GHCRLogin --> PushImage[Push Multi-Tagged OCI Image]
        PushImage --> CaptureDigest[Capture Immutable Digest]
        CaptureDigest --> Attestation[Generate Build Attestation & SBOM]
    end
```

---

## 2. GitHub Actions Workflows

### A. Microservices CI Workflow (`.github/workflows/microservices-ci.yml`)

- **Objective:** Automated regression prevention, test matrix execution, SBOM generation, and Dockerfile linting on code changes affecting extracted services.
- **Triggers:**
  - `push` to branches `main`, `master`, `develop` touching `services/**`, `pom.xml`, `.github/workflows/microservices-ci.yml`
  - `pull_request` to branches `main`, `master`, `develop` touching the same paths
  - `workflow_dispatch` manual trigger
- **Security Permissions:**
  ```yaml
  permissions:
    contents: read
  ```
  *(No access to container registries, no access to production secrets, secure for external/forked pull requests).*
- **Concurrency Control:**
  ```yaml
  concurrency:
    group: ${{ github.workflow }}-${{ github.ref }}
    cancel-in-progress: true
  ```
- **Job Structure:**
  1. `validate-services-config`:
     - Checks out repository and sets up JDK 21 (Temurin) with Maven caching.
     - Runs `./mvnw -f services/pom.xml validate -B`.
     - Lints all service Dockerfiles via `hadolint/hadolint-action@v3.1.0`.
  2. `test-and-package-services` (Matrix: `[hyrrapp-common, hyrrapp-gateway, hyrrapp-notification-service, hyrrapp-billing-service]`):
     - Executes independent module tests with dependency resolution: `./mvnw -f services/pom.xml -pl ${{ matrix.service }} -am clean test -B`.
     - Packages the executable artifact: `./mvnw -f services/pom.xml -pl ${{ matrix.service }} -am package -DskipTests -B`.
     - Generates CycloneDX 1.6 SBOM: `./mvnw -f services/pom.xml -pl ${{ matrix.service }} cyclonedx:makeBom -DskipTests -B`.
     - Runs Trivy filesystem dependency vulnerability scan (`aquasecurity/trivy-action@0.28.0`).
     - Publishes Surefire reports (`surefire-${{ matrix.service }}`) with 14-day retention.
     - Publishes SBOM artifacts (`sbom-${{ matrix.service }}`) with 14-day retention.
  3. `container-build-verify` (Matrix: `[hyrrapp-gateway, hyrrapp-notification-service, hyrrapp-billing-service]`):
     - Builds Docker image locally using `docker/build-push-action@v5` with `push: false`, `load: true`.
     - Verifies runtime user is explicitly non-root: `10001:10001` or `hyrrapp`.
     - Scans image packages with Trivy.

---

### B. Microservices Release Pipeline (`.github/workflows/microservices-release.yml`)

- **Objective:** Secure, immutable release packaging, container publishing to GitHub Container Registry (`ghcr.io`), image digest capture, and SBOM attestation.
- **Triggers:**
  - `release: types: [published]`
  - `workflow_dispatch` (with parameters: `target_service`, `image_tag`, `push_images`)
- **Security Permissions:**
  ```yaml
  permissions:
    contents: read
    packages: write
    id-token: write
    attestations: write
  ```
- **Job Details:**
  - Authenticates to `ghcr.io` using the workflow's scoped `GITHUB_TOKEN`.
  - Builds and tags the image with three distinct immutability references:
    1. Git Commit SHA: `ghcr.io/<owner>/<service>:<sha>`
    2. Version Tag: `ghcr.io/<owner>/<service>:<version>`
    3. Floating Latest: `ghcr.io/<owner>/<service>:latest`
  - Attaches OpenContainers OCI standard metadata (`org.opencontainers.image.*`).
  - Captures and records the exact immutable SHA-256 digest (`${{ steps.docker_build.outputs.digest }}`).
  - Generates build summary report in `$GITHUB_STEP_SUMMARY`.
  - Retains release SBOM files (`bom.json`, `bom.xml`) for 90 days.

---

### C. Monolith CI/CD & Integration Pipelines

1. **Root Monolith CI (`.github/workflows/ci-cd.yml`):**
   - Hardened with explicit top-level `permissions: contents: read`.
   - Compiles monolith Java 21 sources and executes fast unit, architecture, and Node.js frontend contract tests.
   - Runs integration and smoke verification against ephemeral PostgreSQL (`postgres:16-alpine`) and Redis (`redis:7-alpine`) services.
   - Executes real-browser Playwright E2E tests before shutting down cleanly.

2. **Isolated PostgreSQL Integration Tests (`.github/workflows/postgres-integration-tests.yml`):**
   - Triggers strictly on database migration or ledger changes.
   - Spins up ephemeral PostgreSQL on **port 5433** (`POSTGRES_DB: hyrrapp_ci_isolated_test`).
   - Enforces zero skipped tests (all 43 tests must execute and pass).

---

## 3. Path-Filter Behavior & Change Propagation

| Modified Path | Triggered Workflows | Impacted Services |
|---|---|---|
| `services/hyrrapp-common/**` | `microservices-ci.yml` | **All** (`common`, `gateway`, `notification`, `billing`) |
| `services/hyrrapp-gateway/**` | `microservices-ci.yml` | `gateway` matrix job |
| `services/hyrrapp-notification-service/**` | `microservices-ci.yml` | `notification-service` matrix job |
| `services/hyrrapp-billing-service/**` | `microservices-ci.yml` | `billing-service` matrix job |
| `services/pom.xml` | `microservices-ci.yml` | **All** extracted services |
| `pom.xml` (root) | `ci-cd.yml`, `microservices-ci.yml` | Monolith + Extracted Services |
| `src/main/resources/db/**` | `postgres-integration-tests.yml` | Isolated PostgreSQL integration tests |

---

## 4. Required External Settings & Secrets

For production publishing, the following external settings must be enabled by a repository administrator:

1. **GitHub Packages (GHCR) Permissions:**
   - Under *Repository Settings > Actions > General > Workflow permissions*, verify **Read and write permissions** is selected, or let workflow permissions define `packages: write`.
2. **Package Visibility:**
   - Change published container packages under *GitHub Organization/User > Packages* from Private to Public (or configure deploy keys for target Kubernetes cluster).
3. **Environment Secrets (Optional for CI, required for staging/prod deploy):**
   - `JWT_SECRET`: 256-bit secret for token validation.
   - `INTERNAL_SERVICE_KEY`: 256-bit HMAC key for inter-service authentication.
   - `STRIPE_API_KEY`: External billing gateway key.
   - `SENDGRID_API_KEY`: External notification delivery key.
