# Known Gaps, Limitations, and Operational Risks

## 1. Context & Scope
In accordance with professional application security engineering principles, this document transparently records known architectural limitations, environment dependencies, and operational risks that lie outside the application code boundary or require infrastructure-level management.

## 2. Identified Operational Boundaries
1. **Infrastructure Transport Encryption (TLS/mTLS)**:
   * *Status*: Managed at Docker Compose / Kubernetes Ingress / Envoy mesh layer.
   * *Detail*: The application layer enforces HTTPS header propagation (`X-Forwarded-Proto`), but termination of mutual TLS between OpenSearch nodes and Kafka brokers is provisioned via infrastructure configuration rather than in-process Java code.
2. **Third-Party Secret Rotation**:
   * *Status*: External KMS / Vault dependency.
   * *Detail*: Secret rotation requires restarting pods or notifying Spring Cloud Vault/Kubernetes secret watchers. Zero-downtime hot reloading of database passwords depends on HikariCP connection pool evictions.
3. **Penetration Testing (DAST)**:
   * *Status*: Enterprise CI/CD Pipeline responsibility.
   * *Detail*: Continuous SAST and unit/integration security tests run locally; dynamic application security testing (DAST / OWASP ZAP) against live staging environments is scheduled in enterprise continuous delivery workflows.
4. **Third-Party OpenSearch Plugins**:
   * *Status*: Verified minimal footprint.
   * *Detail*: Only standard analysis and ICU plugins are utilized. Unverified community plugins are strictly disallowed by policy.

## 3. Blockers Assessment
* **Zero Blockers**: No critical vulnerabilities, architecture defects, or test failures impede the completion of Module 58 or normal platform operations.

