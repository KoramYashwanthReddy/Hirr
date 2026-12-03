# Audit register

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

The repository-wide identity, roles, permissions, authorization, tenant isolation, entitlement, frontend workspace, service, verification, and roadmap assessment is in [enterprise-iam/README.md](enterprise-iam/README.md). The portable single-file handoff is [enterprise-iam/HIAM-ENTERPRISE-IAM-AUDIT.md](enterprise-iam/HIAM-ENTERPRISE-IAM-AUDIT.md). It is a static discovery audit dated 2026-12-01 and must not be read as production certification or as evidence that proposed IAM components already exist.
