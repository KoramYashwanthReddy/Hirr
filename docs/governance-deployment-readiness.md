# Module 40 — Independent Deployment Readiness & Operational Matrix

## 1. Readiness Classification: VERIFIED

`hyrrapp-governance-service` is classified as **VERIFIED** for independent deployment.

| Dimension | Status | Evidence / Verification Method |
|---|---|---|
| **Independent Build** | **VERIFIED** | Builds standalone jar via `mvn clean package -pl :hyrrapp-governance-service` with zero dependency on the monolith. |
| **Independent Runtime** | **VERIFIED** | Bootstraps standalone Spring Boot on port 8092 (`GovernanceServiceApplication`). |
| **Data Isolation** | **VERIFIED** | Owns `governance_audit_logs`, `governance_feature_flags`, `governance_platform_settings`, and `governance_inbox_events`. Zero cross-schema JPA joins. |
| **Zero Port 5432 Access** | **VERIFIED** | Guaranteed by `GovernanceServiceArchitectureTest.testZeroPort5432Access`. Uses H2 in PostgreSQL mode for all test suites. |
| **API Gateway Integration** | **VERIFIED** | Configured in `hyrrapp-gateway` route registry with reversible feature toggle `cutoverGovernance`. |
| **Observability & Probes** | **VERIFIED** | Exposes `/actuator/health/liveness`, `/actuator/health/readiness`, and `/api/v1/admin/system-health`. |
| **Security & RBAC** | **VERIFIED** | Stateless JWT authentication, role segregation (`SUPER_ADMIN` vs `ADMIN`), candidate denial (403), and internal machine-to-machine key validation. |

---

## 2. Configuration & Ports

- **Service Name:** `hyrrapp-governance-service`
- **Assigned Port:** `8092` (`server.port: ${GOVERNANCE_SERVICE_PORT:8092}`)
- **Gateway Cutover Key:** `hyrrapp.gateway.cutover-governance = true`
- **Internal Service Key:** `X-Internal-Service-Key` Header matching `hyrrapp.services.internal-service-key`
- **Audit Salt Key:** `hyrrapp.governance.audit.integrity-secret`

---

## 3. Deployment & Cutover Checklist

1. **Deploy Microservice:** Run `hyrrapp-governance-service` container / jar bound to port 8092.
2. **Verify Health:** Probe `GET http://localhost:8092/actuator/health` -> HTTP 200 `{"status":"UP"}`.
3. **Gateway Cutover:** Toggle `hyrrapp.gateway.cutoverGovernance = true` in `application.yaml` or via environment variable `HYRRAPP_GATEWAY_CUTOVER_GOVERNANCE=true`.
4. **Zero-Downtime Rollback:** In case of failure or maintenance, set `cutoverGovernance = false` to immediately revert governance and audit routes to the core monolith.
