# HUSP Module 54 — Known Gaps and Blockers

## 1. Infrastructure Constraints & Gaps

1. **Database Connection Pooler (PgBouncer) Absence**:
   - The application relies on embedded HikariCP pools directly connecting to PostgreSQL.
   - As documented in `capacity-baseline-and-bottleneck-analysis.md`, this imposes a hard ceiling of 10 application pods (or 3–4 pods in shared environments).
   - *Future Work*: Infrastructure teams must provision an external PgBouncer connection pooler before scaling beyond 10 pods.
2. **Dynamic Autoscaling Infrastructure**:
   - The repository provides horizontal scaling readiness and telemetry signals, but does not deploy a Kubernetes Horizontal Pod Autoscaler (HPA) or cloud infrastructure templates.
   - CloudOps is responsible for wiring Prometheus metrics (`/actuator/prometheus`) into HPA configurations.
3. **Multi-Region Cross-Cluster Replication (CCR)**:
   - Search cluster capacity is modeled for single-region deployments. Active-Active multi-region replication requires cloud infrastructure cross-cluster networking and geo-DNS routing.

---

## 2. Roadmap Alignment & Non-Interference

The remaining 6 modules in the 60-module canonical HUSP roadmap will address complementary production capabilities:
- **Module 55**: Search Reliability, SLOs, and Incident Management.
- **Module 56**: Production Readiness Review and Operational Acceptance.
- **Module 57**: Search Documentation, Runbooks, and Developer Guides.
- **Module 58**: Search Chaos Engineering and Failure Injection.
- **Module 59**: Search Capacity Planning and Cost Optimization.
- **Module 60**: HUSP Final Production Sign-Off and Platform Stabilization.

None of these future modules were started or compromised during Module 54 implementation.

