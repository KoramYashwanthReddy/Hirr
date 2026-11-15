# HirrApp Module 112 — Container Orchestration, Service Networking & Environment Promotion
## Technical Implementation Map & Architecture Governance

---

### 1. Mandatory Repository Audit & Implementation Matrix

| Area | Existing State | Evidence | Verified Gap | Required Action |
| :--- | :--- | :--- | :--- | :--- |
| **Container Image** | Multi-stage Dockerfile exists (`maven:3.9.9` -> `eclipse-temurin:21-jre-alpine`). | `Dockerfile` | Missing in-app container service registry and image digest validation. | Integrate `support_container_services` tracking image tags and SHA-256 digests (`INV-ORCH-01`). |
| **Runtime Configuration** | Profiles `dev`, `staging`, `prod` externalized via YAML. | `src/main/resources/application*.yaml` | Startup configuration validation not exposed to SRE operator console. | Provide runtime configuration auditing and environment profile validation (`INV-ORCH-05`). |
| **Networking** | Docker Compose network `hyrrapp-net` and K8s `08-network-policy.yaml`. | `docker-compose.yml`, `deploy/k8s/` | Lacks in-app policy ledger to audit ingress/egress rules and port exposure. | Implement `support_network_policies` tracking private boundaries and allowed ports (`INV-ORCH-03`). |
| **Health Checks** | Spring Boot Actuator `/actuator/health/liveness` and `/actuator/health/readiness`. | `application.yaml`, `Dockerfile` | Liveness and readiness probes not unified into container lifecycle governance. | Model decoupled liveness and readiness probe configurations (`INV-ORCH-04`). |
| **Environment Separation** | Environments defined across local development, staging, and production. | `application-prod.yaml`, `application-staging.yaml` | No formal promotion workflow tracking transitions between stages. | Implement `support_environment_promotions` ledger for controlled promotion (`INV-ORCH-06`). |
| **CI/CD Integration** | GitHub Actions pipeline executes container build & security check. | `.github/workflows/ci-cd.yml` | Container build & promotion not connected to Module 111 release artifacts. | Link container orchestration services and promotions to Module 111 build artifacts (`INV-ORCH-01`). |
| **Image Security** | Non-root user (`10001:10001`), python secret scanner (`scan_secrets.py`). | `Dockerfile`, `scripts/audit/scan_secrets.py` | Need formal least-privilege non-root execution verification and scanner integration. | Enforce non-root execution (`INV-ORCH-02`) and Auditor Zero-Mutation Guard (`INV-ORCH-07`). |
| **Deployment Promotion** | Manual branch merges and GitHub Actions triggers. | `.github/workflows/ci-cd.yml` | Lacks two-person approval gate for production promotions. | Enforce two-person separation of duties on production promotions (`INV-ORCH-06`). |
| **Rollback** | Documented manual rollback and Module 111 rollback endpoint. | Module 111 service & controller | Container-level rollback reference not automatically retained per environment. | Store previous image reference in `support_environment_promotions` (`INV-ORCH-08`). |

---

### 2. Architecture Classification & Infrastructure Reality

#### A. Modular Monolith Architecture
HirrApp is classified as a **Modular Monolith**:
- Single Spring Boot application on Java 21 LTS compiling to `target/hyrrapp.jar`.
- Embedded static frontend assets (`frontend/`) packaged directly inside `target/classes/static`.
- The application executes as a single runtime container instance (or replicated identical instances behind a load balancer/ingress controller).
- **No Microservices Split**: We strictly preserve this monolithic architecture and avoid inventing fake detached microservices or unnecessary service meshes.

#### B. Local Environment & Container Tooling Reality
- **Host System**: Windows environment without native `docker` or `kubectl` binaries in PATH.
- **Production Container Build**: Formally specified in multi-stage `Dockerfile` and automated via `.github/workflows/ci-cd.yml` running on Ubuntu GitHub Actions runners.
- **In-App Control Plane**: Module 112 provides the operational and programmatic control plane inside HirrApp for managing container service topologies, network isolation policies, environment promotion workflows, and rollback readiness.

---

### 3. Invariants & Security Boundaries

1. `INV-ORCH-01` (**Immutable Container Image Provenance**): The exact same image digest validated in staging is promoted to production without rebuilding.
2. `INV-ORCH-02` (**Least-Privilege Non-Root Execution**): UID/GID `10001:10001` enforced; no privileged containers.
3. `INV-ORCH-03` (**Strict Network Isolation & Private Boundaries**): Database (port 5432/5433) and Redis (port 6379) restricted to private networks.
4. `INV-ORCH-04` (**Decoupled Liveness & Readiness Probes**): Liveness monitors process health; readiness gates incoming traffic.
5. `INV-ORCH-05` (**Environment-Separated Externalized Configuration**): Zero baked-in credentials.
6. `INV-ORCH-06` (**Multi-Person Production Promotion Gate**): Two-person separation of duties enforced for production promotions.
7. `INV-ORCH-07` (**Auditor Zero-Mutation Guard**): Read-only access for compliance auditors; mutation attempts strictly denied.
8. `INV-ORCH-08` (**Graceful Termination & Bounded Rollback**): 30s graceful shutdown drain; rapid rollback to last verified image.

