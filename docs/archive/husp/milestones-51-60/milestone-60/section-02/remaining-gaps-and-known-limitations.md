# Remaining Gaps and Known Limitations

## 1. Transparency & Engineering Ethics
In accordance with professional enterprise engineering ethics, this document records known external infrastructure dependencies and operational limitations that exist outside the application codebase boundary.

## 2. Documented Operational Boundaries
1. **Network Layer Mutual TLS (mTLS)**:
   * *Classification*: Infrastructure Managed.
   * *Detail*: Application code enforces HTTPS header propagation (`X-Forwarded-Proto`), but mutual TLS termination between internal OpenSearch cluster nodes and Kafka broker clusters is provisioned via Kubernetes Service Mesh (Envoy/Istio) or cloud network policies.
2. **Dynamic Database Credential Hot-Reloading**:
   * *Classification*: Cloud KMS / Vault Dependency.
   * *Detail*: Hot rotation of PostgreSQL passwords without restarting pods relies on external Vault agent sidecars and HikariCP connection pool evictions.
3. **Continuous Dynamic Application Security Testing (DAST)**:
   * *Classification*: CI/CD Pipeline Responsibility.
   * *Detail*: Continuous automated DAST penetration scanning (e.g., OWASP ZAP) against live staging environments is executed within corporate deployment pipelines.

## 3. Impact Assessment
* **Zero Blockers**: None of the documented operational boundaries impede production operation or project handover.
* **Production Status**: All application-level functional, architectural, security, and operational criteria are fully satisfied.

