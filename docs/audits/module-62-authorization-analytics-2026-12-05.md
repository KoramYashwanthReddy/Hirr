# Module 62 authorization analytics implementation review

Date: 2026-12-05. Status: **in progress**.

## Implemented

- `GET /api/v1/iam/analytics/authorization-activity` reads the existing Module 61 `app_audit_platform_events` ledger. It aggregates recorded `AUTHORIZATION` events by outcome, UTC day, and source component for a bounded date range. The response includes the latest matching record time and a coverage state. It does not infer the number of authorization requests that were never recorded.
- Platform governance readers may query across companies. Company owners and administrators must pass a company ID and satisfy `TenantAuthorizationService.requireTenantRole` for that company. HTTP route protection and service checks both apply.
- The existing access risk workspace shows the recorded activity with date controls, summary counts, daily bars, source breakdown, and loading, empty, error, and retry states. The page explicitly labels these as audit events with incomplete decision telemetry.
- `V1_47__index_authorization_audit_activity.sql` adds a partial company/date index for `AUTHORIZATION` events. The compatibility baseline in `db/schema.sql` includes the same index.

## Boundaries and remaining work

Module 61 decision recording remains incomplete, so these counts cannot be presented as complete authorization decision totals or used as calibrated risk scores. Existing Module 48 access risk policies, scans, findings, histories, and maker-checker remediation remain separate and were reused without changing their risk thresholds. Module 62 still lacks the requested decision coverage, anomaly detection, risk scoring and trends, alert and investigation workflows, scheduled aggregation, reports and exports, company governance UI, and broad cross-domain integrations. No access assignments are changed by this analytics endpoint.

## Verification

`.\mvnw.cmd test '-Dtest=AuthorizationActivityServiceTest' '-Dlogging.level.root=ERROR'` passed: 4 tests, no failures or skips. `.\mvnw.cmd test '-Dtest=AccessRiskServiceTest' '-Dlogging.level.root=ERROR'` passed: 4 tests. `node --test frontend/tests/module48-access-risk.test.mjs frontend/tests/module134-audit-integrity-compliance-reporting.test.mjs` passed: 38 checks. `npm.cmd --prefix frontend run build` passed after the final UI edit. `git diff --check` passed. PostgreSQL migration and live-query verification require a running database; they were not run. No browser end-to-end or full regression suite was run.
