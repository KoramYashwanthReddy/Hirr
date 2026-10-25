# MODULE 30 — REMEDIATION BACKLOG

**Module:** 30 of 50 — Company & Workspace Service Extraction  
**Review Type:** Post-Extraction Engineering Remediation & Optimization  

---

## 1. Prioritized Remediation Items

| ID | Priority | Category | Component | Remediation Description | Target Module |
|:---|:---:|:---|:---|:---|:---:|
| **REM-30-01** | **P1** | Performance | `hyrrapp-company-service` | **Distributed Redis Caching for Company Metadata:** Introduce Redis read-through caching for company and workspace validation endpoints (`/internal/v1/company/.../validate`) with 5-minute TTL to minimize database load from Job Service calls. | Module 31 |
| **REM-30-02** | **P1** | Eventing | `hyrrapp-company-service` | **Transactional Outbox Event Publisher:** Implement transactional outbox relay in Company Service to publish `CompanyCreated` and `WorkspaceCreated` events to Kafka topic `company.events.v1`. | Module 31 |
| **REM-30-03** | **P2** | Governance | `hyrrapp-company-service` | **Automated Invitation Expiration Reaper:** Add scheduled background task (`@Scheduled`) to periodically transition expired `PENDING` invitations to `EXPIRED` status. | Module 33 |
| **REM-30-04** | **P2** | Security | `hyrrapp-company-service` | **Audit Event Retention & Partitioning:** Implement automated table partitioning by month for `company_audit_events` to optimize query performance over large audit histories. | Module 33 |
| **REM-30-05** | **P3** | Frontend | Company Owner UI | **Feature Folder Four-File Validation Harness:** Add automated CI linter verifying that Company Owner feature folders strictly contain only the four mandated files (`feature.html`, `feature.css`, `feature.js`, `feature.api.js`). | Module 33 |
| **REM-30-06** | **P3** | Telemetry | `hyrrapp-company-service` | **Custom Micrometer Meters for Tenant Operations:** Add custom metrics for `tenant.company.created`, `tenant.workspace.created`, and `tenant.invitation.accepted` tagged by plan tier. | Module 33 |
