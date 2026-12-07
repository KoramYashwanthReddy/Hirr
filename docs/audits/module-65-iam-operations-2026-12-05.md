# Module 65 IAM operations implementation review

Date: 2026-12-05. Status: **in progress**. Phase 13 status: **in progress**.

## Implemented in this pass

- Removed the feature evaluation engine's process-local 30-second decision cache. Its key omitted entitlement and request attributes, so a prior enabled result could be reused for a later context requiring a paid entitlement. Its invalidation was process-local, so a flag change on another instance could leave stale results. Evaluations now consult the authoritative repository each time. The existing `clearCache` and `getCacheSize` methods remain for API compatibility; the latter reports zero.
- Added regression tests for evaluating the same feature and company under different entitlement contexts and for observing a flag disable on the next evaluation.
- The React System Admin flag, rollout, company override, targeting, environment, schedule, and dependency clients now propagate API failures instead of returning empty lists or null statistics as if the operation succeeded. The affected pages show an error with their existing refresh control and do not label failed reads as empty results. These clients parse the existing `ApiResponse.data` envelope once and send correlation IDs.
- Configuration rollback now creates a pending approval change instead of publishing a self-approved version immediately. The existing approval and publication endpoints must complete the rollback; unpublished target versions are rejected. Publication audit messages no longer include the configuration value. The rollback API path and response envelope remain the same, but callers must now handle its pending status.
- Two backup/recovery execution methods and the continuity drill method previously wrote `SUCCEEDED` or `COMPLETED` records with generated sizes, durations, hashes, and passing RPO/RTO results without creating or restoring an artifact. They now return HTTP 503 with a structured error while no executor exists, without writing verified recovery points, completed drills, or compliance outcomes. This is a deliberate safety behavior change for execution requests. Existing policy, plan, inventory, and history reads remain available. Historical success records created by earlier runs have not been independently verified by this pass.
- The [Module 130 continuity source map](module130-implementation-map.md) records the PostgreSQL, Tier 0, and `data/documents` recovery boundaries, including the open orphan-detection requirement.

## Existing implementation inspected

- `modules.featureflag` already has flags, environment configuration, targeting, company overrides, rollouts, dependencies, schedules, history, analytics, and admin controllers. Its scheduled execution uses a database claim update. This pass does not claim that all business modules consume these flags or that flags authorize actions.
- `modules.superadmin.operations` already exposes configuration proposal, submission, approval, rejection, publication, and rollback APIs as well as incident APIs. `common.incident`, `common.continuity`, and `common.recovery` expose additional incident, backup inventory, readiness, drill, and runbook APIs. These are separate existing ownership areas; no new parallel configuration store was introduced.
- Module 64's performance endpoint is instance-local. The Module 61–64 audit reviews record incomplete cross-module coverage. Phase 13 cannot be certified complete from these artifacts.

## Verification performed

- `npm.cmd --prefix frontend run build`: passed.
- `node --test frontend/tests/module48-feature-flags-rollout.test.mjs frontend/tests/module127-incident-response.test.mjs frontend/tests/module130-business-continuity.test.mjs`: 76 passed, 0 failed.
- `.\mvnw.cmd test '-Dmaven.repo.local=.m2' -o '-Dtest=FeatureEvaluationEngineTest,Module110BackupRecoveryTest,Module130BusinessContinuityTest' '-Dlogging.level.root=ERROR'`: 40 passed, 0 failed.
- `.\mvnw.cmd test '-Dmaven.repo.local=.m2' -o '-Dtest=Module35SuperAdminOperationsTest' '-Dlogging.level.root=ERROR'`: 21 passed, 0 failed.
- The feature evaluation integration test run had five Spring context errors from duplicate `SupportChatSessionRepository` beans. This did not exercise those integration assertions and is not counted as a pass.
- `docker info --format '{{.ServerVersion}}'`: failed because the Docker daemon pipe was absent. PostgreSQL/Redis Testcontainers and an isolated restore were not run.

## Outstanding work and verification boundary

No migration or production deployment setting changed. Cross-instance cache revision coordination, integrated IAM configuration lifecycle, verified backup creation and isolated restore, incident-to-audit and alert correlation, comprehensive operations UI, end-to-end tests, and Phase 13 integration verification remain open. Removing the local evaluation cache increases database reads; its latency and capacity impact need measurement under an isolated workload. No restoration, synchronization, or recovery guarantee is claimed.
