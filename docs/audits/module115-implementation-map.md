# HirrApp Module 115 — Deployment Safety, Rollback Procedures & Release Governance
## Technical Implementation Map & Architecture Governance

---

### 1. Mandatory Repository Audit & Implementation Matrix

| Area | Existing State | Evidence | Verified Gap | Required Action |
| :--- | :--- | :--- | :--- | :--- |
| **CI/CD Pipelines** | Module 111 pipeline tracks builds and staging/production deployments. | `com.hyrrapp.common.delivery.*`, `support_delivery_pipelines` | Lacks formal release governance binding SemVer, pre-deployment gates, and rollback ledgers. | Create `support_release_definitions` and `support_release_deployments` (`INV-REL-01`). |
| **Container & Orchestration** | Module 112 models container clusters, network policies, and promotions. | `com.hyrrapp.common.orchestration.*` | Promotions occur without an independent release governance state machine. | Enforce formal release state transitions and artifact digest validation (`INV-REL-02`). |
| **Contract Testing** | Module 113 verifies API and event contract backward compatibility. | `com.hyrrapp.common.contract.*` | Contract compatibility result not gated automatically into release readiness. | Integrate contract compatibility check into pre-deployment readiness gate (`INV-REL-03`). |
| **Data Migration & Schema** | Module 114 provides migration and reconciliation tracking. | `com.hyrrapp.common.migration.*` | Database expand-and-contract compatibility not evaluated prior to rollback. | Enforce database schema compatibility verification before authorizing application rollback (`INV-REL-06`). |
| **Production Approvals** | Basic single-step approval exists in delivery pipeline. | `SupportDeliveryPipelineServiceImpl.java` | Lacks formal two-person separation of duties for production release authorization. | Implement two-person production approval gate (`INV-REL-04`). |
| **Health Verification** | Spring Boot Actuator `/actuator/health` and health probe logic exist. | Actuator endpoints, `application.yaml` | Post-deployment smoke tests and version verification not formalized in release history. | Implement post-deployment health check & smoke test verification (`INV-REL-05`). |
| **Rollback Coordination** | Documented manual rollback procedures and script references. | Architecture documentation | No durable rollback execution tracking or rollback eligibility engine. | Implement `support_release_rollbacks` and rollback eligibility engine (`INV-REL-06`). |
| **Audit & Security** | RBAC in `SupportSecurityEvaluator.java`. | `SupportSecurityEvaluator.java` | Auditors could mutate releases; release events lack immutable audit persistence. | Enforce Auditor Zero-Mutation Guard (`INV-REL-07`) and immutable audit trail (`INV-REL-08`). |
| **SRE Operations Console** | Consoles for delivery, orchestration, contracts, and migration. | `frontend/app/*` | SREs lack a unified release governance dashboard for deployments and emergency rollbacks. | Build SRE Release Governance Console in `frontend/app/support-release/`. |

---

### 2. Architecture Classification & Infrastructure Reality

#### A. Modular Monolith Architecture
HirrApp is classified as a **Modular Monolith**:
- Single Spring Boot application on Java 21 LTS compiling to `target/hyrrapp.jar`.
- Embedded static frontend assets (`frontend/`) packaged directly inside `target/classes/static`.
- The application executes as a single runtime container instance (or replicated identical instances behind a reverse proxy / ingress).
- **Decoupled Application & Database Rollback**: Application rollback (restoring a previous verified application artifact) is strictly decoupled from database recovery. Application rollbacks are only permitted when the current database schema remains backward-compatible with the restored binary (expand-and-contract principle).

#### B. Release Lifecycle State Machine
```
[DRAFT] -> [VALIDATING] -> [READY_FOR_APPROVAL] -> [APPROVED] -> [DEPLOYING]
                                                                      |
                   +--------------------------------------------------+
                   v                                                  v
          [VERIFIED_HEALTHY]                                      [FAILED]
                   |                                                  |
           [SUCCEEDED]                                     [ROLLBACK_REQUIRED]
                                                                      |
                                                                      v
                                                         [ROLLBACK_IN_PROGRESS]
                                                                      |
                                                                      v
                                                               [ROLLED_BACK]
```

---

### 3. Invariants & Security Boundaries

1. `INV-REL-01` (**Authoritative Release Definition & Version Provenance**): Every release must have an authoritative record binding SemVer, commit SHA, and artifact digest.
2. `INV-REL-02` (**Immutable Build Digest & Artifact Integrity**): Artifact deployed to staging/production must match the exact cryptographic digest (SHA-256) of the build.
3. `INV-REL-03` (**Pre-Deployment Readiness & Gate Evaluation**): Pre-deployment gates evaluate unit/integration tests, contract compatibility, and database expand-and-contract rules.
4. `INV-REL-04` (**Two-Person Production Authorization Gate**): Production releases require distinct initiator and approver; single-person bypass is strictly forbidden.
5. `INV-REL-05` (**Post-Deployment Health Verification & Smoke Testing**): Deployments must execute health checks and smoke tests before being marked healthy.
6. `INV-REL-06` (**Safe Application Rollback with Database Compatibility Check**): Application rollbacks verify database schema compatibility before restoring previous binary.
7. `INV-REL-07` (**Auditor Zero-Mutation Guard**): Auditor roles are strictly read-only; all mutation, approval, deployment, or rollback actions are denied.
8. `INV-REL-08` (**Comprehensive Release Audit Trail & Execution History**): All release decisions, deployment attempts, and rollback actions are retained in immutable audit logs.

---

### 4. Implementation Deliverables

1. Database schema migration: `V295_29__deployment_safety_rollback_release_governance.sql`.
2. Domain entities & JPA repositories in `com.hyrrapp.common.release.entity` and `repository`:
   - `SupportReleaseDefinitionEntity` / `SupportReleaseDefinitionRepository`
   - `SupportReleaseDeploymentEntity` / `SupportReleaseDeploymentRepository`
   - `SupportReleaseRollbackEntity` / `SupportReleaseRollbackRepository`
   - `SupportReleaseAuditEventEntity` / `SupportReleaseAuditEventRepository`
3. Core service layer & DTOs in `com.hyrrapp.common.release.dto` and `service`:
   - `SupportReleaseGovernanceService` / `SupportReleaseGovernanceServiceImpl`
   - Pre-deployment readiness evaluation, deployment orchestration, health probes, rollback eligibility assessment, and audit logging.
4. Security evaluator additions & URL patterns:
   - Evaluator methods in `SupportSecurityEvaluator.java`.
   - Security matcher in `SecurityConfig.java`.
5. REST Controller:
   - `SupportReleaseGovernanceController.java` (`/api/v1/support/release-governance/**`).
6. SRE Frontend Console:
   - `frontend/app/support-release/` (`index.html`, `release.html`, `release.css`, `release.api.js`, `release.js`).
7. Acceptance & Unit Test Suites:
   - Node acceptance suite (`frontend/tests/module115-release.test.mjs` - 35 criteria AC-01 to AC-35 across 7 suites).
   - JUnit 5 test suite (`src/test/java/com/hyrrapp/common/release/Module115ReleaseGovernanceTest.java` - 10 tests).

