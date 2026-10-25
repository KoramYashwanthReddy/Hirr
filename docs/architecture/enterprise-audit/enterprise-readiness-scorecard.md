# Enterprise Readiness Scorecard

**Assessment date:** 2026-10-22. Scores are provisional repository assessments (0–5), not certification. A passing unit test does not verify production operation.

| Category | Score | Evidence and limitation |
|---|---:|---|
| Architecture | 2 | One Spring Boot runtime with domain packages; modular seams exist, but boundaries/ownership are incompletely mapped. |
| Independent deployment | 1 | One root artifact/container; no independent backend service deployments. |
| Data ownership | 1 | Shared JPA/PostgreSQL schema; 66 manually named SQL scripts; no domain writer map. |
| API/event contracts | 2 | DTOs/routes and event models exist; complete contract/version compatibility not verified. |
| Security | 2 | JWT, roles, tenant code and filters exist; full Java suite passes, including recommendation tenant security. Runtime policy and production configuration still need independent review. |
| Distributed reliability | 2 | Outbox/inbox, retries and recovery code exist; no broker or failure/replay drill verified. |
| Database engineering | 2 | PostgreSQL/JPA and tests exist; automated migration governance, restore, and concurrent production behavior not verified. |
| Redis/caching | 2 | Cache, lock and invalidation code exists; outage/staleness behavior not executed. |
| Business functionality | 3 | Broad workflow code; full Java suite passes on H2 with Redis disabled. External-provider and production dependency paths remain unverified. |
| Frontend integration | 2 | Static role-based clients use backend routes; full browser E2E was not run. |
| Testing | 4 | 4,631 tests executed; 0 failures, 0 errors, 3 skipped in the full Maven run. H2 test profile and Redis disabled; PostgreSQL/Redis/live integration not established. |
| Performance | 1 | No workload, benchmark, capacity or SLO evidence. |
| Observability | 2 | Health/metrics/correlation and logging code exists; dashboards, alerts and trace continuity not demonstrated. |
| CI/CD | 2 | Workflow declaration present; actual remote run and release gates not verified. |
| Deployment | 2 | Dockerfile/Compose definitions exist; Docker unavailable, so image/startup/secret injection not exercised. |
| Disaster recovery | 1 | No backup/restore or recovery time evidence. |
| Governance | 2 | Extensive architecture/runbook documentation; working-tree baseline ambiguous and operational owners/approvals not evidenced. |

## 40-module roadmap result

The latest source-validated roadmap review rates 0 modules PASS, 36 PARTIAL, 2 FAIL and 2 BLOCKED. The failures are independent multi-module service builds and database-per-service ownership. Endpoint resolution, in-process messaging/outbox, and saga orchestration exist but lack cross-process/production verification. The blocked items require unavailable deployment/production-like verification. See the [module verification matrix](platform-verification-matrix.md).

## Overall decision

**Maturity:** Level A — modular monolithic application. **Go-live recommendation:** NOT FULLY VERIFIABLE. The Java test suite passes, while deployment, security configuration, database recovery and production operations evidence is incomplete. A score does not substitute for acceptance criteria or production testing.
