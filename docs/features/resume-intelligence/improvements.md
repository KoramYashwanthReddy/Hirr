# Resume intelligence improvements

## Audit baseline

The capability has 389 core Java source files, 9 directly named controller classes, and 44 matching core test source files. These counts do not measure correctness or coverage. Review the [repository audit](../../audits/codebase-audit.md) for cross-cutting findings.

## Improvement backlog

| Priority | Improvement | How to achieve it | Evidence of completion |
|---|---|---|---|
| P1 | Prove authorization and tenant isolation for every data operation. | Add focused tests for anonymous, wrong-role, cross-tenant, and authorized cases; centralize tenant predicates where safe. | Tests assert denied requests do not read or mutate another tenant's data. |
| P1 | Make retry behavior explicit for state-changing workflows. | Add idempotency keys or expected-state/version checks and persist deduplication atomically with the change. | Repeated requests produce one business effect and a stable response. |
| P2 | Improve observability without exposing user data or secrets. | Add correlation IDs, bounded metrics, structured events, and redaction at the boundary. | Failure can be diagnosed from telemetry with sensitive values absent. |
| P2 | Keep API, UI, and persistence contracts aligned. | Document the endpoint and migration, update the shared UI client, and add compatibility tests. | Contract tests pass for the current and supported client behavior. |
| P3 | Establish performance budgets for high-volume queries. | Measure representative query plans and load, then add indexes/cache only for demonstrated bottlenecks. | A repeatable benchmark meets the agreed latency and capacity target. |

## Worked example

For a representative write operation, test valid input, invalid input, missing permission, cross-tenant access, duplicate retry, and downstream failure; assert both the response and persisted state.

## Delivery sequence

1. Confirm current behavior from the controller, service, repository, UI caller, and migration.
2. Write acceptance criteria and failure cases before changing implementation.
3. Make the smallest change in the owning domain and update the shared contract.
4. Run focused tests, the relevant service build, and tenant/security checks.
5. Record command, commit, and result; close the improvement only when evidence is reproducible.
