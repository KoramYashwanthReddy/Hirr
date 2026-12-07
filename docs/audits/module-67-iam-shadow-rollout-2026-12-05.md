# Module 67 IAM shadow and rollout implementation review

Date: 2026-12-05. Status: **in progress**. No production rollout, canonical cutover, or IAM assignment migration was executed.

## Existing implementation inspected

- `CanonicalPolicyEnforcementPoint` already runs canonical evaluation in `LEGACY_WITH_SHADOW` while preserving the legacy authoritative decision. `DecisionParityService` persists shadow evaluations and comparisons, classifies outcome and obligation differences, and records discrepancies. The comparison API and System Admin panel already display live records.
- `EnforcementDiscrepancyService` already deduplicates, audits, assigns, verifies, and reopens discrepancies. It blocks intentional waiver of mandatory security violations.
- Module 65 provides feature flags and rollout targeting. Module 66 provides a live, read-only IAM migration preflight; its mapping and execution gates remain `NO_GO`.

## Changes in this pass

- Parity overview, shadow evaluation lists, and comparison lists now query by company when `tenantId` is supplied. Coverage totals and unresolved blockers use the same company scope. The previous overview combined global coverage with a post-filtered list, which could disclose cross-tenant aggregate information and hide company records behind the global recent-100 limit.
- Discrepancy lists now apply both domain and company predicates when both filters are supplied. Company-scoped enforcement mode previews now use that company's comparison evidence and blockers, preventing another company's evidence from qualifying a pilot. Pilot and enforced modes also reject any incomplete or unsupported comparison even when aggregate comparability is at least 80%.
- The admin panel requires entered remediation evidence before enabling **Mark Verified**. It no longer sends a fabricated default claim of security regression testing.
- Field-masking and step-up authentication difference flags now compare legacy and canonical obligations; a shared obligation no longer appears as a discrepancy.
- Added `V1_48` indexes for company-scoped comparison retrieval and unresolved discrepancy counts. Focused unit tests cover company-scoped parity, discrepancy filtering, and rejection of evidence-free verification.

## Coverage and remaining gates

No live traffic, database, or representative migration dataset was queried in this pass. No decision matching rate, discrepancy trend, domain migration percentage, or rollout result is claimed. The existing shadow path covers requests that reach the canonical enforcement point in `LEGACY_WITH_SHADOW`; it does not establish coverage for every business-domain authorization path. The existing comparison record does not yet contain complete role-assignment, effective-permission, membership, mapping, policy reason, and timing dimensions requested by Module 67.

The current rollout, discrepancy, and migration surfaces are partial relative to the requested end-to-end workflows. Scheduled staged activation, pilot-company management, full rollback reconciliation, migration execution, Module 61/62 trend integration, cross-domain adapter coverage, isolated PostgreSQL/Redis evidence, and the complete management UI remain open. Canonical enforcement remains gated by available evidence, and the Module 66 migration preflight remains `NO_GO`.

## Verification

`npm.cmd --prefix frontend run build` passed. `node --test frontend/tests/module40-distributed-enforcement.test.mjs` passed three tests. `.\mvnw.cmd test '-Dmaven.repo.local=.m2' -o '-Dtest=ShadowParityAndDiscrepancyGovernanceTest,PepAdapterModeAndObligationSecurityTest' '-Dlogging.level.root=ERROR'` passed 14 tests on the final source state. An earlier Maven attempt failed at test compilation because repository methods were added after its main-source compilation began; the successful rerun replaced that result. `git diff --check` passed.

`npm.cmd --prefix frontend test` reported two pre-existing admin-role structure assertion failures in its early output and then stalled; it was interrupted without a final suite count. `docker info --format '{{.ServerVersion}}'` failed because the Docker daemon pipe is unavailable. The `V1_48` index migration has therefore not been exercised against PostgreSQL here. Existing shadow and discrepancy entities and tables were reused.
