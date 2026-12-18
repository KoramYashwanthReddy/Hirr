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

### Final Jobs monolith Java retirement and Redis verification (2026-12-15)

The monolith Java cutover covers all twelve retired Jobs tables. The six final entity/repository pairs are absent. Syndication state is read/written through `JobPosting.distributionConfig.publications`; latest risk snapshots use `JobPosting.metadata.latestRiskAssessment`. Their history and requisition audit reads/writes use the integrity-protected `EnterpriseAuditIntegrityService` / `app_audit_platform_events`. Active bulk progress, including row errors, uses `StringRedisTemplate` with `hirr:jobs:bulk:{companyId}:{batchReference}:progress` and a 24-hour TTL; terminal summaries enter the platform audit service. Alert dispatch uses atomic user/alert/job reservations with a 24-hour TTL, owner-token-safe release on failure/rollback, and platform delivery audits. The existing local development fallback remains available when Redis is disabled.

Public detail caching uses `hirr:jobs:detail:{jobId}` for 300 seconds with transaction-aware mutation eviction. Search and workspace list cards, including older user/company/recruiter/admin paginated queries, select scalar projections without the consolidated JSONB documents. View increments run asynchronously through Redis deltas; failed database flushes restore the delta and TTL atomically. Quota reservation/idempotency Lua scripts use 900-second and 86,400-second TTLs. The coordinator now handles the public four-/five-/six-argument overloads through the service interface pointcut, and requests without an idempotency key remain distinct operations rather than incorrectly sharing a daily key. Company quota checks acquire the existing database company row lock before counting usage. Added regression coverage includes the actual Spring proxy, duplicate/in-flight requests, rollback, delta recovery, JSONB/backfill compatibility, cross-company bulk lookup, list projections, alert deduplication, failed-delivery retry, and alert ownership.

Executed verification:

- `.\mvnw.cmd test-compile` — **BUILD SUCCESS**. Logs: `target/jobs_final_cutover_compile_verified.log` and `target/jobs_final_cutover_compile_final.log`.
- Targeted Jobs, hiring-manager, user-alert and Redis suites — **216 tests, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS**. Log: `target/jobs_final_cutover_targeted.log`.
- After the final service-interface pointcut change, the quota proxy, entitlement and user-alert regression suites were recompiled and rerun — **28 tests, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS**. This overlaps the 216-test run and adds one new Spring-proxy test; it is not 244 distinct tests. Log: `target/jobs_final_cutover_proxy_verification.log`.
- `python scripts/audit/check_jobs_retirement.py` — **0 exact-token references** to all twelve table names and retired entity/repository class names in `src/main/java` and `src/test/java` (12,138 Java files at the final scan). DTO/service/document names are separate tokens. The scope excludes SQL migrations and extracted services. Evidence: `target/jobs_final_cutover_zero_references.json`.
- `git diff --check` on the affected Jobs, repository and test paths — passed.

The targeted test command was:

```powershell
$env:JAVA_TOOL_OPTIONS='-javaagent:C:\Users\koram\.m2\repository\org\mockito\mockito-core\5.23.0\mockito-core-5.23.0.jar'
.\mvnw.cmd test '-Dmaven.compiler.useIncrementalCompilation=false' '-Dtest=JobsRetirementStoresTest,JobsRedisHotPathTest,JobAlertDispatchCutoverTest,Module29JobAuthenticityAndFraudReportingIntegrationTest,Module30BulkJobImportExportIntegrationTest,Module31JobSharingSeoAndSyndicationIntegrationTest,RequisitionAdvancedApprovalWorkflowAndSubscriptionTest,HiringManagerRequisitionWorkspaceIntegrationTest,JobStarredCollectionsAndAlertsIntegrationTest,JobDomainSchemaAndDataIntegrityIntegrationTest,JobSubscriptionEntitlementIntegrationTest,JobDetailsAndEmployerTransparencyIntegrationTest,JobDetailConsistencyAndLifecycleTest,JobManagementServiceIntegrationTest,AdminJobOperationsIntegrationTest,RecruiterJobWorkspaceIntegrationTest,CompanyAdminJobWorkspaceIntegrationTest,CompanyOwnerJobWorkspaceIntegrationTest,Module32RedisCachingAndConsistencyIntegrationTest' '-DfailIfNoTests=false'
.\mvnw.cmd test '-Dmaven.compiler.useIncrementalCompilation=false' '-Dtest=JobsRedisHotPathTest,JobSubscriptionEntitlementIntegrationTest,JobAlertDispatchCutoverTest' '-DfailIfNoTests=false'
```

Verification boundaries: Spring persistence tests used H2; Redis operations were checked through mocks and development fallback, not a live Redis server. The full monolith suite, PostgreSQL migration execution and physical table drops were not run. The earlier broad diagnostic run (`target/jobs_final_cutover_tests.log`) was stopped when implementation changed and is not a passing gate. The Jobs service retains its service-owned `job_audit_events`, as explicitly permitted; no cross-service audit ingestion endpoint or direct cross-service SQL write was introduced.

Migration coordination: concurrent unrelated work now provides `V1_55__disposable_email_detection_and_suspicious_account_screening.sql`. It was not changed by this cutover. Do not add another V1_55 migration: the Jobs contract migration must use an available version and handle the retained foreign keys and historical-data preservation before physical drops. This checkpoint establishes Java retirement and targeted behavior verification, not authorization or evidence of database deletion.

### Jobs contract migration and final verification gates (2026-12-15)

Created `src/main/resources/db/migration/V1_56__drop_consolidated_jobs_tables.sql`. V1_55 was the highest existing V1_XX migration when this task began, so V1_56 is the immediate next version. The migration drops exactly the twelve retired Jobs tables, in child-before-parent order, without CASCADE. It removes only the two known legacy FK relationships from `application_screening_item_assessments.criterion_item_id` and `job_applications.form_version_id` to the retired source tables; their identifier/snapshot columns remain. No columns are dropped from `job_postings`, `job_requisitions`, `companies`, `job_applications`, or any retained Jobs table. Unexpected dependencies fail the transaction.

Verified PostgreSQL contract: `python scripts/audit/verify_jobs_drop_migration.py --postgres-bin "C:/Program Files/PostgreSQL/18/bin"` passed against a disposable PostgreSQL 18.4 cluster on a random loopback port. It verified all 12 tables absent, all retained fixture columns and sentinel rows unchanged, both historical identifier values preserved, repeat safety, and rollback when an unexpected FK blocks a drop. The verification cluster was stopped. Evidence: `target/jobs_v156_postgres_verification.json`, `target/jobs_v156_postgres_verified.log`, and the stopped scratch cluster's command/server logs. This is an isolated representative contract fixture, not a complete baseline-to-head Flyway replay or an application to a developer/shared/production database. Preserve/export historical audit data and stop old writers before deployment.

Final migration-defined Jobs inventory: **17 retained monolith tables** — `job_alerts`, `job_application_submission_ledger`, `job_applications`, `job_categories`, `job_collection_items`, `job_collections`, `job_feedbacks`, `job_fraud_reports`, `job_offer_actions`, `job_offers`, `job_posting_quotas`, `job_postings`, `job_promotions`, `job_quota_usage_ledger`, `job_requisitions`, `job_stars`, and `recruiter_response_commitments`. This requested migration-prefix count includes the two application-domain tables (`job_applications` and `job_application_submission_ledger`); their ownership is unchanged. It is not a count of all tables owned exclusively by the Jobs domain. The isolated `hyrrapp-jobs-service` additionally retains its `job_audit_events` and `job_search_outbox_events`, with no cross-service audit write introduced. Inventory evidence: `target/jobs_v156_inventory.json` and the PostgreSQL report.

Verification:

- Java retirement scanner: `python scripts/audit/check_jobs_retirement.py` — **0 references** in `src/main/java` and `src/test/java` to the twelve retired table names and deleted entity/repository class names. Evidence: `target/jobs_v156_zero_references.json`.
- Requested reactor command: `.\mvnw.cmd -f services/pom.xml -pl hyrrapp-jobs-service,hyrrapp-gateway -am test -DfailIfNoTests=false` — **BUILD SUCCESS; 219 tests total: common 91, gateway 80, Jobs service 48; Failures: 0, Errors: 0, Skipped: 0**. Evidence: `target/jobs_v156_reactor_verified.log`.
- Performance fixture regression: `.\mvnw.cmd test "-Dtest=Module43PerformanceAndQueryOptimizationTest" -DfailIfNoTests=false` — **7 tests, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS**. Evidence: `target/jobs_v156_performance.log`.
- Requested full non-Docker command: `.\mvnw.cmd test "-Dtest=!*Postgres*IT,!*PostgresIntegrationTest,!*IT" -DfailIfNoTests=false` — **RUNNING; final result pending**. Evidence: `target/jobs_v156_monolith_verified.log`.

Maven runs preattached the cached Mockito 5.23.0 agent using JAVA_TOOL_OPTIONS, as in the preceding verification checkpoint. The gateway certification fixtures were updated to supply issuer/audience, required user-token claims, a 15-minute lifetime, and the current four-argument rate-limiter mock; production JWT validation and rate limiting were not weakened. The performance fixture now mocks the scalar list projection and asynchronous counter boundary and expects the detail-cache namespace. The first two reactor attempts exposed those stale gateway fixtures; only the final successful reactor log above is the gate. The earlier diagnostic monolith run (`target/jobs_v156_monolith_full.log`) was stopped after the stale performance fixture was identified and is not a passing gate.

### Support, Trust & Incident orphan-table Phase 1 (2026-12-16)

Audited the requested 49 candidate tables against all core Flyway migrations through V1_62 and scanned `src/main/java`, `src/test/java`, and `services/` Java sources. The 49 exact table names have **0 Java source references**. No migration-defined view, trigger, or function references any candidate. FK review identified four candidate parents that must remain because they are referenced by retained Java-mapped tables or by a retained table in that dependency chain: `support_business_schedules` (SLA clocks/deadlines), `support_holiday_calendars` (retained business schedules), `support_permissions` (support role permissions), and `support_ticket_subcategories` (support tickets).

Created `src/main/resources/db/migration/V1_63__drop_unmapped_support_orphan_tables.sql` with **45** `DROP TABLE IF EXISTS` statements in child-before-parent order. No `CASCADE` is used and no retained table columns are changed. The migration-defined Support/Trust/Incident prefix bucket moves from **374 to 329** active table names; the overall migration-defined inventory moves from **1,239 to 1,194**. This is the repository-defined result if Flyway applies V1_63; it is not a live PostgreSQL catalog check or physical drop.

Verification:

- Exact-token scan of all 49 candidate names across `src/main/java`, `src/test/java`, and `services/` (excluding SQL migration/manual trees) — **0 references**.
- Migration DDL scan through V1_62 — no candidate references from defined views, triggers, or functions; retained-table inbound FK edges were reviewed and protected parent tables were excluded.
- `V1_63` static check — **45 unique drop statements**, no `CASCADE` on any drop, no `DROP COLUMN`; the four protected parents are absent from the drop list.
- `.\mvnw.cmd test-compile` — **BUILD SUCCESS**.
- `.\mvnw.cmd test "-Dtest=com.hyrrapp.modules.support.**.*Test,com.hyrrapp.modules.customersuccess.**.*Test" -DfailIfNoTests=false` — **1,408 tests, 0 failures, 0 errors, 2 skipped; BUILD SUCCESS**. The persistence context used an isolated H2 test database; PostgreSQL was not modified or queried.

The checks are source-level. PostgreSQL will enforce any installed dependency not represented in the reviewed migrations when the non-CASCADE migration is eventually applied.
