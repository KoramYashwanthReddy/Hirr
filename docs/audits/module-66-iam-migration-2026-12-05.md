# Module 66 IAM migration implementation review

Date: 2026-12-05. Status: **in progress**. No migration or cutover was executed.

## Implemented in this pass

- Added a protected, read-only `GET /api/v1/iam/migration/inventory` endpoint. It reads role distributions from `users` and `company_members`, lifecycle distributions from `iam_canonical_roles` and `iam_legacy_role_mappings`, and counts from `iam_role_assignments` and `iam_direct_permission_grants`. It also reports the compiled `Role` and `CompanyRole` vocabulary sizes and the existing five-catalog permission compatibility projection. Unknown persisted role codes become explicit blockers.
- Added a live migration preflight panel to the existing System Admin IAM inventory page. It displays the source counts, canonical counts, mapping state, `NO_GO` decision, and blockers returned by the backend. It reports loading and API errors and offers a refresh action. It does not display mock records or allow migration execution.
- Added an H2-backed test using synthetic source records to verify live counts and unknown-role detection. This test does not verify PostgreSQL migration SQL or production data.

Source inspection found 33 constants in `Role` and 5 in `CompanyRole`. These are vocabulary counts, not counts of users, memberships, approved mappings, or migrated assignments.

## Existing authority and coverage boundaries

- `RoleRegistryService` projects platform and company enum definitions. `RoleRegistryCommandService` persists proposed legacy role mappings under governed mutation authority. An enum/name match is explicitly unverified and cannot grant access.
- `PermissionCompatibilityService` inventories support, integration, referral, billing, and verification permissions, but exposes read-only, unapproved candidate mappings.
- `common.migration` owns support data migration workflows, including simulated record processing; it is not an IAM assignment migration executor. Module 66 does not reuse it to write security assignments.
- Existing `users.role`, `company_members.role`, `iam_role_assignments`, and `iam_direct_permission_grants` remain separate authorities or records. No source-to-destination identity or assignment reconciliation has been verified.

## Verification boundary and remaining work

`npm.cmd --prefix frontend run build` passed. `.\mvnw.cmd test '-Dmaven.repo.local=.m2' -o '-Dtest=IamMigrationPreflightServiceTest' '-Dlogging.level.root=ERROR'` passed one test. A follow-up run with `-Dtest=IamMigrationPreflightServiceTest,RoleRegistryMappingTest,PermissionCompatibilityServiceTest` passed five tests. `node --test frontend/tests/admin-roles-react-experience.test.mjs` passed five tests and failed two pre-existing expectations: `iam-admin.api.ts` exceeds 150 lines and the test disallows existing React company-role pages. The changed migration panel was not the subject of either failure. `docker info --format '{{.ServerVersion}}'` failed because the Docker daemon pipe is absent, so an isolated PostgreSQL migration test was not run.

Repository source provides role and permission definitions. The new endpoint provides counts only when connected to a live database; this pass did not connect to the user's database and therefore does not claim actual deployment counts, mapping coverage, or migrated records. No SQL migration, batch processor, approval activation, compatibility cutover, rollback, or production setting changed. Approved mapping semantics, tenant-safe migration planning, restartable execution, discrepancy handling, isolated PostgreSQL testing, and a full management UI remain open. These gaps keep the migration decision at `NO_GO`.
