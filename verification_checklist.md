# Non-Docker monolith verification

This checklist records results verified in this workspace. A package is marked passed only after its Maven run reports zero failures and errors.

| Package | Status | Evidence |
| --- | --- | --- |
| support | Passed | 183 test classes in seven explicit Surefire batches: 1,386 tests, 0 failures, 0 errors, 2 skipped (Docker-dependent PostgreSQL tests). The requested `support..*Test` selector and a regex selector matched no classes. |
| calendar | Passed | 37 test classes; full package run: 334 tests, 0 failures, 0 errors, 0 skipped. Fixed interview assignment and company fixtures, authorized tenant headers, SPA route checks, and OAuth/sync mocks. |
| recruitment | Passed | Full 31-class package run: 487 tests, 0 failures, 0 errors, 0 skipped. Built required deployment artifacts, restored module documentation indexes, and verified entitlement, tenant, telemetry, and performance fixtures. |
| featureflag | Passed | Full 31-class package run: 202 tests, 0 failures, 0 errors, 0 skipped. Verified runtime environment fixture, FK-safe cleanup, SUPER_ADMIN route restriction, and live uncached evaluation behavior. |
| security | Passed | Full 2-class package run: 22 tests, 0 failures, 0 errors, 0 skipped. Authorized recruiter fixtures now include assignment; cross-tenant denial assertions remain intact. |
| superadmin | Passed | Full 6-class package run: 66 tests, 0 failures, 0 errors, 0 skipped. SUPER_ADMIN role checks and the governed admin-creation denial are verified. |
| integration | Passed | Full 76-class package run: 480 tests, 0 failures, 0 errors, 0 skipped. Company-admin readiness request uses a verified tenant header. |
| search | Passed | Full 29-class package run: 211 tests, 0 failures, 0 errors, 0 skipped. Verified work mode, unsave behavior, and negotiable salary display. |
| resumeintelligence | Passed | Full 44-class package run: 342 tests, 0 failures, 0 errors, 0 skipped. Verified staging, section recognition, and DOCX extraction with POI's required Commons Compress version. |
| notification | Passed | Full 8-class package run: 64 tests, 0 failures, 0 errors, 0 skipped. Workflow fixtures use unique users without deleting users referenced by calendar reminders. |
| email | Passed | Full 5-class package run: 43 tests, 0 failures, 0 errors, 0 skipped. |
| dashboard | Passed | Full 2-class package run: 17 tests, 0 failures, 0 errors, 0 skipped. |
| persistence | Passed | Full 10-class package run: 115 tests, 0 failures, 0 errors, 0 skipped. Reconciled manual migration versions through V298_1, corrected destructive SQL detection for protective triggers, restored baseline schema parity, and enforced the non-null interview application mapping. |
| referral | Passed | Full 210-class package run: 1,517 tests, 0 failures, 0 errors, 0 skipped. Search mock matches the service's normalized query pattern. |
| reliability | Passed | Full 1-class package run: 13 tests, 0 failures, 0 errors, 0 skipped. Trusted proxy test enables forwarded headers for the scenario it verifies. |
| Full non-Docker monolith gate | Passed | `target/full-nondocker-gate-2026-12-14.log`: 11,791 tests, 0 failures, 0 errors, 36 skipped; `BUILD SUCCESS`. Docker-dependent `*Postgres*IT`, `*PostgresIntegrationTest`, and `*IT` classes were excluded. |
| V1_53 migration | Ready for Flyway | Created `src/main/resources/db/migration/V1_53__drop_consolidated_auth_and_onboarding_tables.sql` after the passing gate. It drops the exact 17 legacy tables in dependency order without `CASCADE`. PostgreSQL is stopped locally; Flyway will apply it on the next PostgreSQL startup and in CI. |
| Post-migration compile | Passed | `target/v153-test-compile.log`: `.\mvnw.cmd test-compile`, `BUILD SUCCESS`. |
| Post-migration auth/security | Passed | `target/v153-auth-security-tests.log`: 21 selected classes, 185 tests, 0 failures, 0 errors, 0 skipped; `BUILD SUCCESS`. |
| hyrrapp-identity-service | Passed in latest available report | `services/hyrrapp-identity-service/target/surefire-reports`: 11 tests, 0 failures, 0 errors, 0 skipped (report dated 2026-12-11). |
| Migration-defined table inventory | Verified | 600 literal `CREATE TABLE` statements define 588 distinct names in `db/migration`. `V1_53` drops 16 of those plus the optional `iam_user_security_profiles` table, which is not created in this migration set. Final count: 572 active migration-defined tables; 0 of the 17 legacy tables remain active. The auth/IAM/identity/onboarding scope contains 94 active tables (85 `iam_*`, 9 core/runtime). |

The full non-Docker gate passed before `V1_53` was created. Flyway application to PostgreSQL is pending because the configured local server is stopped. Verify its Flyway history entry and the absence of the 17 tables after the next PostgreSQL startup.

The nine non-`iam_*` tables in the scoped auth/session/OAuth/onboarding count are `users`, `companies`, `company_members`, `auth_refresh_tokens`, `auth_trusted_devices`, `external_identities`, `identity_provider_configurations`, `integration_oauth_transactions`, and `integration_wizard_sessions`. Unrelated billing, support, and interview practice session tables are excluded from this scoped count.

## Jobs consolidation V1_54 checkpoint (2026-12-14)

The earlier 11,791-test passing gate above predates the Jobs V1_54 changes. The current full non-Docker monolith run finished with **11,792 tests, 4 failures, 1 error, 40 skipped; BUILD FAILURE**. All five failing/error tests require DNS resolution of a public URL: `CalendarModule24SecurityPrivacyAndComplianceTest`, `AdapterHttpClientTest`, `Module45EnterpriseIntegrationsIntegrationTest`, `WebhookDestinationValidatorTest`, and `WebhookEndpointServiceTest`. The security validators and assertions were not weakened. The Jobs-service reactor passed **46 tests, 0 failures, 0 errors**. The focused monolith persistence, application, and form-snapshot rerun passed **21 tests, 0 failures, 0 errors**. V1_54 completed against an isolated PostgreSQL 18 scratch schema with 0 migration SQL errors; raw V1 baseline replay had 45 pre-existing errors, so this is not a clean Flyway install verification.

`V1_55__drop_consolidated_jobs_tables.sql` has not been created. The proposed 12 source tables still have active monolith and/or Jobs-service Java readers and writers, and the full non-Docker gate does not meet the required zero-failure condition. The strict Jobs-only migration inventory is 28 active tables after V1_54, excluding `job_application_submission_ledger` because it is an application table. Counting that application ledger would give 29; neither count is the requested post-drop target.

### Jobs V1_55 cutover progress (2026-12-14)

The approved `target/jobs_v154*` PostgreSQL scratch directory and seven related logs were removed after verifying each resolved path was inside this workspace's `target` directory. The five previously failing offline URL test classes passed together: **30 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS**. An injectable hostname resolver supplies deterministic public addresses in tests; the production DNS resolver and all SSRF/private-IP checks remain active. The Jobs-service reactor was rerun: **46 tests, 0 failures, 0 errors, 0 skipped**. `V1_54` now stages `companies.hiring_templates` JSONB alongside the existing additive company columns and preserves both form and requisition workflow template backfills.

The 12 legacy Jobs tables still have live Java readers/writers. The full non-Docker monolith gate has not been rerun after this checkpoint, so the V1_55 drop precondition remains unmet. No V1_55 migration has been created and no retained table columns have been dropped.

After the `hiring_templates` addition, `.\mvnw.cmd test-compile -q` exited 0 and `JobFormSnapshotSyncServiceTest` passed **2 tests, 0 failures, 0 errors**. The amended V1_54 SQL has not been reverified on PostgreSQL since the approved scratch cluster was removed.

A diagnostic pre-cutover full non-Docker run was started, then stopped before completion because the pending Java cutover would invalidate it. Its log is `target/jobs_v155_precutover_full_gate.log`; it is **not** a passing gate and supplies no authorization for V1_55.

### Jobs form cutover checkpoint (2026-12-14)

Company form routes stay on the monolith when the gateway Jobs cutover is enabled. Both `/api/company/{companyId}/forms/**` and `/api/v1/company/{companyId}/forms/**` target core because `POST /forms` can create a reusable company template without a job ID. The gateway route test passed **11 tests, 0 failures, 0 errors**.

The monolith and isolated Jobs-service published-form readers now prefer `job_postings.form_schema` version snapshots. Submission validation accepts a version ID from the requested job's snapshot and rejects an ID absent from a populated snapshot. The monolith form validation class passed **15 tests, 0 failures, 0 errors**; the Jobs-service form integration class passed **16 tests, 0 failures, 0 errors**; the Jobs-service reactor passed **46 tests, 0 failures, 0 errors** before the new test case and passed its targeted integration class after it. Legacy form repositories remain as transitional fallbacks and writers, so Batch 1 and the zero-reference gate are **not complete**. No V1_55 migration exists.

### Jobs form ownership check (2026-12-15)

While the Batch 1 JSONB write cutover remains pending, both transitional form engines now verify that a legacy form-version ID belongs to the requested job before validating submitted answers. A foreign job's version fails closed. The monolith `Module36DynamicJobFormEngineValidationTest` passed **16 tests, 0 failures, 0 errors**; the isolated Jobs-service `Module43DynamicJobFormIntegrationTest` passed **17 tests, 0 failures, 0 errors**. This is an ownership fix, not a completed source-table cutover. No retired entity or repository has been deleted. The full monolith gate and the requested combined Jobs-service/gateway gate have not been run after this checkpoint; V1_55 remains absent.

### Jobs form JSONB write cutover (2026-12-15)

The monolith now saves job-scoped form drafts and immutable version snapshots in `job_postings.form_schema`; reusable company templates and their versions save in `companies.hiring_templates`. The isolated Jobs service saves job-scoped forms and versions only in `job_postings.form_schema`; company template routes remain on the monolith. Both form engines use JSONB stores and plain document objects. The eight retired `JobForm` / `JobFormVersion` entity and repository source files were deleted, along with the transitional monolith dual-write sync service. The Jobs-service clean-install schema no longer creates either form table. A source scan of `src/main/java`, `src/test/java`, and `services/hyrrapp-jobs-service` (excluding build output and `db/migration`) found **0** `job_forms`, `job_form_versions`, `JobFormRepository`, or `JobFormVersionRepository` references.

The Jobs-service reactor command `./mvnw.cmd -f services/pom.xml -pl hyrrapp-jobs-service -am test -DfailIfNoTests=false` passed: **91 common-library tests and 48 Jobs-service tests; 0 failures, 0 errors**. Its dynamic form integration suite passed **17 tests**. The focused monolith form/job suites passed **117 tests, 0 failures, 0 errors**; these include job and company JSONB store persistence checks and published snapshot validation. Mockito was preattached as a test JVM agent for deterministic execution in this Windows environment. The full non-Docker monolith gate has not been run for this cutover, and `V1_55` remains absent.

### Screening and requisition workflow Java cutover (2026-12-15)

Screening definitions and their versioned items now use `JobPosting.screeningConfig` through `ScreeningCriteriaJsonStore`. Approval stages use `JobRequisition.approvalChain`, and company workflow templates use `Company.hiringTemplates.requisitionWorkflowTemplates`. The template store can read the V1_54 `requisitionWorkflows` key and writes the requested canonical key while preserving company form data. Snapshot readers accept the snake-case field names from the SQL backfill. All four retired entity classes and their four repository interfaces are deleted; callers use plain snapshot documents and JSONB stores.

Assessment writes preserve criterion IDs and metadata in `criterionSnapshot`; the nullable legacy FK column is left null for new writes, and response readers recover the logical ID from the snapshot. Existing relational FK constraints still require a later contract migration before physical source-table drops. No table or retained column was dropped in this task.

Verification: `./mvnw.cmd test-compile` passed. The command `./mvnw.cmd test "-Dtest=CandidateScreeningAndQualificationEngineTest,Module39AdvancedRecruitmentWorkflowIntegrationTest,RecruitmentCrossServiceIntegrationTest,RequisitionAdvancedApprovalWorkflowAndSubscriptionTest,HiringManagerRequisitionWorkspaceIntegrationTest,Module40EnterpriseProductReadinessIntegrationTest" "-DfailIfNoTests=false"` passed with **81 tests, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS**. Logs: `target/screening_workflow_compile.log` and `target/screening_workflow_tests.log`. Tests used the preattached Mockito agent. The final exact-token scan of `src/main/java`, `src/test/java`, and `services/`, excluding `db/migration` and generated `target` directories, found **0** references to the four retired table names and their entity/repository class names. Existing API DTO names remain intact. `git diff --check` passed for the affected recruitment and hiring manager paths. This is a targeted Java cutover verification; the full monolith gate and PostgreSQL migration execution were not run.
