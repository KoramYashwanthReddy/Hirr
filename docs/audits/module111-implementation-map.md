# HirrApp Module 111 — Automated CI/CD Pipelines & Independent Service Deployment
## Technical Implementation Map & Architecture Governance

---

### 1. Mandatory Repository Audit & Implementation Matrix

| Area | Existing Implementation | Evidence | Verified Gap | Planned Change |
| :--- | :--- | :--- | :--- | :--- |
| **Build Automation** | Maven Wrapper (`mvnw`), pom.xml, CycloneDX plugin | `pom.xml`, `.github/workflows/ci-cd.yml` | Lacks auditable in-app delivery pipeline entity and tracking ledger | Implement `support_delivery_pipelines` and `SupportDeliveryPipelineService` (`INV-CICD-01`) |
| **Backend Tests** | JUnit 5 with Mockito, Maven Surefire plugin | `src/test/java/` | Quality gates not tracked as first-class deployment preconditions in delivery workflows | Enforce mandatory test execution gate aborting artifact packaging on failure |
| **Frontend Tests** | Node.js built-in test runner (`node --test`) | `frontend/tests/*.test.mjs` | Frontend tests executed separately from deployment promotions | Integrate full-suite frontend acceptance verification in delivery pipeline |
| **Artifact Creation** | Executable Spring Boot JAR packaging | `target/hyrrapp-0.0.1-SNAPSHOT.jar` | Lacks cryptographic SHA-256 artifact registry and immutable provenance tracking | Implement `support_build_artifacts` table storing SHA-256 digests and commit metadata (`INV-CICD-02`) |
| **Security Checks** | Python secret scanner, CycloneDX SBOM generation | `scripts/audit/scan_secrets.py`, `pom.xml` | Security check results not formally bound to release promotion eligibility | Implement automated supply chain verification and SBOM attachment (`INV-CICD-08`) |
| **Deployment** | GitHub Actions CI/CD workflow, Docker Compose | `.github/workflows/ci-cd.yml` | Lacks in-app deployment execution coordinator and concurrency locks | Implement `support_deployment_executions` with atomic environment locking (`INV-CICD-06`) |
| **Release Tracking** | Static release tags and Git commits | Git history | No administrative SRE release console or live deployment ledger | Build `frontend/app/support-delivery/` with real-time status and artifact traceability |
| **Rollback** | Manual Docker container / jar re-launch | Documentation | Lacks automated rollback engine restoring previous validated artifact on health failure | Implement atomic rollback mechanism restoring previous known-good release (`INV-CICD-05`) |
| **Independent Deployment** | Modular monolith packaging with embedded static UI | `pom.xml`, `frontend/` | Java modules cannot be deployed as detached microservices without distributed overhead | Document exact deployment boundary: Modular Monolith single deployable JAR + static UI bundle |

---

### 2. Architecture Classification & Deployment Inventory

#### A. Architecture Classification
HirrApp is classified as a **Modular Monolith**:
- Single Maven project producing an executable Spring Boot fat JAR (`hyrrapp-0.0.1-SNAPSHOT.jar`).
- Static frontend assets located in `frontend/` are compiled and copied into `target/classes/static` during Maven packaging.
- Logical domains are structured as cohesive modules within `com.hyrrapp.modules.*` and `com.hyrrapp.common.*`.
- **Independent Deployment Boundary**: The application packages and deploys as a unified runtime unit. Module-level pipelines support path-filtered test suites for rapid developer feedback, but environment promotions deploy the versioned, validated monolith artifact with backward-compatible database schema migrations.

#### B. Deployment Inventory & Environments
1. **Sandbox / Development**:
   - Purpose: Ephemeral verification, local testing, isolated recovery drills.
   - Approval: Automated; zero approval required.
2. **Staging**:
   - Purpose: Pre-production integration, full regression verification, smoke testing.
   - Approval: Single engineer authorization.
3. **Production**:
   - Purpose: Live enterprise customer traffic.
   - Approval: Strict **Two-Person Rule** (`INV-CICD-03`): Initiator cannot self-approve production deployment.

---

### 3. Core Architectural Invariants (`INV-CICD-01` to `INV-CICD-08`)

1. **INV-CICD-01 (Mandatory Quality Gates)**: A failure in unit tests, integration tests, or security scans unconditionally aborts packaging and deployment; bypassing quality gates for release publication is strictly prohibited.
2. **INV-CICD-02 (Immutable Artifact Provenance)**: Release artifacts must possess cryptographic SHA-256 digests and immutable version tags traceable to their originating git commit SHA and build metadata.
3. **INV-CICD-03 (Multi-Person Production Approval)**: Deployments targeting Production mandate two-person separation of duties: the deployment initiator cannot approve their own production release; unapproved releases are blocked.
4. **INV-CICD-04 (Post-Deployment Health Verification)**: Deployments remain in `VERIFYING` status until automated health probes and API smoke checks succeed; failed checks trigger an immediate automated rollback alert.
5. **INV-CICD-05 (Controlled Atomic Rollback)**: Rollback operations restore the previous verified artifact reference without destructive database schema changes, maintaining continuous audit logging.
6. **INV-CICD-06 (Concurrency & Environment Lock Governance)**: Simultaneous deployment operations targeting the same environment are strictly prohibited via atomic environment locks to prevent split-brain releases.
7. **INV-CICD-07 (Auditor Zero-Mutation Guard)**: Auditor roles (`ROLE_SUPPORT_AUDITOR`, `ROLE_SUPPORT_QUALITY_AUDITOR`) retain read-only visibility into pipeline status, artifacts, and deployment logs; deployment triggers and approvals are denied.
8. **INV-CICD-08 (Supply Chain Security & Non-Exposure of Secrets)**: Build logs, artifacts, and frontend consoles must never print or expose credentials, tokens, or private keys; CycloneDX SBOM and dependency hygiene are enforced.

---

### 4. Database Schema Design (Flyway Migration V295_25)

- `support_delivery_pipelines`: Configures pipeline names, branches, target environments, and gate thresholds.
- `support_build_artifacts`: Manages immutable build artifacts with SHA-256 checksums, commit SHAs, and SBOM references.
- `support_deployment_executions`: Tracks deployment lifecycles (`QUEUED`, `IN_PROGRESS`, `VERIFYING`, `SUCCESSFUL`, `FAILED`, `ROLLED_BACK`).
- `support_deployment_verifications`: Records health probe results, database checks, smoke test outcomes, and latency telemetry.

