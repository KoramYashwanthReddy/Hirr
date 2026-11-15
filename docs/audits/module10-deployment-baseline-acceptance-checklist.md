# Module 10 Acceptance Checklist: Containerization, Service Deployment Baseline & Environment Provisioning

| Item # | Acceptance Criterion | Verification Method | Status |
| :--- | :--- | :--- | :--- |
| **AC-01** | Deployment baseline aligns with ADR-0001 (Modular Monolith Baseline, no premature microservice containers) | Inspected `deployment-baseline-catalog.json` and `DeploymentSummaryDto` | **PASSED** |
| **AC-02** | Actual deployable units identified and mapped (`UNIT-HYRRAPP-CORE` and `UNIT-HYRRAPP-FRONTEND`) | Verified in `DeploymentBaselineServiceImpl` and unit tests | **PASSED** |
| **AC-03** | Multi-stage Dockerfile enforces non-root least-privilege user execution (`UID 10001:10001`) | Inspected root `Dockerfile` lines 33–47 | **PASSED** |
| **AC-04** | Container image excludes development artifacts and zero embedded secrets | Verified `.dockerignore` and `.env.example` template | **PASSED** |
| **AC-05** | JVM container ergonomics configured (`-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0`) | Verified in `Dockerfile` ENTRYPOINT | **PASSED** |
| **AC-06** | Backing services provisioned via Docker Compose with localhost binding (`127.0.0.1`) | Inspected `docker-compose.yml` port mappings | **PASSED** |
| **AC-07** | Spring Boot graceful shutdown (`server.shutdown=graceful`) and health probes configured | Verified `/actuator/health/liveness` and `/actuator/health/readiness` | **PASSED** |
| **AC-08** | Deployment REST API protected with `ADMIN` and `SUPER_ADMIN` roles | Verified `SecurityConfig.java` and `DeploymentBaselineController` | **PASSED** |
| **AC-09** | Frontend Deployment Management Center provides 5 tabs and slide-in drawer | Verified `frontend/app/admin/deployment-center/` | **PASSED** |
| **AC-10** | Backend automated tests execute green | `DeploymentBaselineServiceTest` & `DeploymentBaselineControllerTest` | **PASSED** |
| **AC-11** | Frontend automated tests execute green | `frontend/tests/deployment-management-center-dashboard.test.mjs` (5/5 pass) | **PASSED** |

