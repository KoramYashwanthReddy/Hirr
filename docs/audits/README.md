# Audit register

See the [enterprise readiness audit](enterprise-readiness-audit.md) for remediation evidence and remaining blockers.

Audit date: 2026-11-16 (client local date). Scope: checked-out repository source, build/configuration, SQL artifacts, frontend routes/files, test inventories, and Git status. `.env` values were not read.

## Findings

| ID | Severity | Finding | Evidence | Status |
|---|---|---|---|---|
| AUDIT-0001 | P1_HIGH | Database change execution is not established consistently: configured SQL initializer/schema and 367 manual scripts coexist; root build lacks Flyway/Liquibase. | `pom.xml`; `src/main/resources/application.yaml`; `src/main/resources/db/manual/` | PARTIALLY_IMPLEMENTED |
| AUDIT-0002 | P1_HIGH | Repository contains 43 modules, 648 controllers and 779 entity files; complete call-path and role coverage cannot be established by filename inventory alone. | `src/main/java/com/hyrrapp/modules/` static inventory | IMPLEMENTED_UNVERIFIED |
| AUDIT-0003 | P1_HIGH | `ddl-auto` defaults to `update` in the checked-in main configuration, which can mutate schemas at application startup. Production override must be verified. | `src/main/resources/application.yaml` | IMPLEMENTED_VERIFIED (config value) |
| AUDIT-0004 | P2_MEDIUM | Role names used in controller annotations include values not present in `auth.entity.Role` (for example `CANDIDATE`, `FINANCE_ADMIN`, `PLATFORM_ADMIN`, `REVIEWER`, `SUPPORT_SUPERVISOR`, `SUPERADMIN`). Authority provisioning/mapping could not be reconciled statically. | `auth/entity/Role.java`; module controller annotations | IMPLEMENTED_UNVERIFIED |
| AUDIT-0005 | P2_MEDIUM | Frontend has hybrid React and static page implementations; full route parity, authorization UX, and error/loading states were not exhaustively traced. | `frontend/package.json`; `frontend/src/app/routes.tsx`; `frontend/app/`; `frontend/auth/` | IMPLEMENTED_UNVERIFIED |
| AUDIT-0006 | INFO | Source and docs were already modified at audit start. Changes outside `docs/` are preserved. | `git status --short` at start | Observed |
| AUDIT-0007 | P1_HIGH | Frontend suite currently has 1,748 failing assertions, including missing expected assets and migration/catalog expectations. | `npm.cmd test`, 2026-11-16; 3,844 total, 2,096 passed | Reproduced; root causes not fully established |

## Security review summary

Security configuration enables stateless sessions, method security and several custom filters. All requests not matched earlier end at `.anyRequest().authenticated()`. This is positive baseline evidence, not proof of resource ownership or tenant isolation for each endpoint. CSRF is disabled and must be reviewed against credential transport and browser behavior. CSP includes broad `https:` sources plus `unsafe-inline` and `unsafe-eval`, so policy effectiveness is limited. No penetration test was run.

## Verification limits

This pass used static repository inspection. It did not start application services, connect to databases, validate production configuration, exercise a browser, or execute backend/frontend tests. Automated counts are not behavioral verification. Detailed entity relationships, unique route count, role-by-action matrix, external provider behavior, and tenant/resource authorization require targeted review.

## Replacement/deletion report

The prior contents of `docs/` were removed after repository and application inventory. Only `.md` and `.puml` files were created in the replacement. Exact deletion and final count results are reported in the task completion summary and can be regenerated from the final tree.

See [security](security.md), [data and migrations](data-and-migrations.md), and [verification record](verification.md).

## Enterprise IAM audit

The repository-wide identity, roles, permissions, authorization, tenant isolation, entitlement, frontend workspace, service, verification, and roadmap assessment was previously referenced at `enterprise-iam/README.md` (`HIAM-ENTERPRISE-IAM-AUDIT.md`, dated 2026-12-01; those files are not present in the current checkout). See the [2026-12-04 production readiness report](enterprise-production-readiness-2026-12-04.md) and the Module 58–70 IAM integration reviews below for the preserved IAM audit evidence in this repository.

## Enterprise production readiness and delivery plan

The [2026-12-04 production readiness report](enterprise-production-readiness-2026-12-04.md) contains the 46-domain and 15-reactor-module scorecards, persona workflows, security and data findings, spreadsheet-ready remediation backlog, proposed features, reduction candidates, launch gates, and timeline assumptions. It is a static source audit, not a production certification.

The [Module 58 IAM and support integration review](module-58-iam-support-integration-2026-12-04.md) records the customer-success owner boundary change, source-confirmed cross-module gaps, and focused verification status.

The [Module 59 financial IAM integration review](module-59-iam-financial-integration-2026-12-04.md) records the canonical billing principal boundary change, focused verification status, and remaining financial integration gaps.

The [Module 60 operational IAM integration review](module-60-iam-operational-integration-2026-12-05.md) records WebSocket and API key authorization changes and open integration work.

The [Module 61 audit integration review](module-61-iam-audit-integration-2026-12-05.md) records audit route, ledger integrity, append-only migration, and UI changes with verification limits. The [Module 134 implementation map](module134-implementation-map.md) tracks the existing audit subsystem's invariant evidence and gaps.
The [Module 62 authorization analytics implementation review](module-62-authorization-analytics-2026-12-05.md) records the audit-backed activity endpoint and UI, the scoped query index, verification results, and remaining monitoring gaps.

The [Module 63 distributed IAM cache implementation review](module-63-distributed-iam-cache-2026-12-05.md) records decision-cache revision hardening, tenant/version isolation, operational UI, and verification limits.
The [Module 64 IAM performance implementation review](module-64-iam-performance-2026-12-05.md) records instance-local authorization telemetry, the admin diagnostics view, HTTP P95 correction, and remaining performance and availability gaps.
The [Module 65 IAM operations implementation review](module-65-iam-operations-2026-12-05.md) records feature evaluation consistency fixes, administrator error handling, existing operations APIs, and Phase 13 gaps.

The [Module 66 IAM migration implementation review](module-66-iam-migration-2026-12-05.md) records the live, read-only migration preflight, existing mapping authorities, and migration blockers.

The [Module 67 IAM shadow and rollout implementation review](module-67-iam-shadow-rollout-2026-12-05.md) records tenant-scoped shadow diagnostics, company-scoped rollout evidence, and remaining migration and rollout gates.

The [Module 69 IAM verification record](module-69-iam-verification-2026-12-05.md) records executed frontend counts, Java compilation and infrastructure blockers, test fixture and CI corrections, and remaining end-to-end verification work.

The [Module 70 IAM readiness assessment](module-70-iam-readiness-2026-12-05.md) records the fail-closed assessment and UI changes, initial legacy retirement classification, executed checks, and remaining production gates.
