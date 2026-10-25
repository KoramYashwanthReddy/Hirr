# HirrApp WS1.11 — Authorization Coverage Closure

**Date:** 2026-10-23  
**Disposition:** Targeted coverage added; recruiter authorization gate remains **PARTIAL**. **Module 06 remains NO-GO.**

## Exact gaps reconciled from WS1.10

The WS1.10 route matrix and current controller/test source were checked before changes. The still-open coverage items were:

| Gap | Current evidence and WS1.11 disposition |
|---|---|
| Company job delete and adjacent status/share mutations lacked individual cross-tenant HTTP assertions. | Added an HTTP regression for `DELETE /api/company/{companyId}/jobs/{jobId}` covering authorized deletion and a cross-company job ID under the recruiter's own company path. Other status/share/publish/pause/close/archive combinations remain untested. |
| Recruiter application history route had no dedicated recruiter-path HTTP assertion. | Added authorized-tenant and foreign-tenant recruiter calls. The service deliberately applies candidate ownership, so both recruiter calls return 404. Existing candidate history coverage remains on `/api/applications/{id}/status-history`. No business policy was changed. |
| Recruiter application bulk/export routes were named as a concern. | No bulk/export mappings exist in `RecruiterJobApplicationController`; the audited recruiter application mappings are list, detail, status, stage, and history. No endpoint was invented. Other adjacent modules need a separate route inventory before this can be treated as a universal absence claim. |
| Multi-company active-context selection and dashboard sidebar had no route-specific regression. | Still open; current focused test covers the dashboard aggregate and job list for one active company only. |
| Pipeline optional stage job ownership, form versions/template substitution, recommendation mutations/tasks/talent pools, and provider-side interview side effects lacked complete HTTP role/action coverage. | Existing source policies and suites were reviewed; these permutations remain open and are listed below. |

No new authorization vulnerability was confirmed. The history test confirmed the existing candidate-ownership boundary; recruiter history visibility remains a route-contract limitation because the recruiter URL advertises a recruiter role while the service only returns records to the owning candidate.

## Coverage added

`RecruiterRouteAuthorizationIntegrationTest.companyJobDeleteChecksBothMembershipAndPersistedJobOwnership` sends real authenticated MockMvc requests through Spring Security/JWT. A recruiter with company A membership cannot delete company B's job through company A's path and the protected row remains. The same recruiter can delete company A's own job and the row is absent afterward.

`RecruiterApplicationAuthorizationIntegrationTest` now exercises `GET /api/recruiter/applications/{id}/history` for a recruiter affiliated with the application's company and for a recruiter from another company. Both return 404, matching the service's persisted candidate ownership check and avoiding disclosure of whether another candidate's application/history exists.

No application source changed. No status/business rule was weakened. Existing test fixtures build independent JWTs per actor; Spring Security is applied through the web application context, and the integration tests are transaction-isolated.

## Routes and combinations covered by the focused selection

- `DELETE /api/company/{companyId}/jobs/{jobId}`: company member + owned job succeeds; same member + foreign-owned job returns 404 and preserves the foreign job.
- `GET /api/recruiter/applications/{id}/history`: own-company and foreign-company recruiter actors both receive 404 under the existing candidate-only history service policy.
- Existing WS1.10 route regressions: company-scoped recruiter job/dashboard, candidate application visibility, duplicate-company-name isolation, dynamic form membership, task foreign-reference denial, anonymous/non-recruiter rejection.
- Existing recruiter application ownership, interview controller/workflow, company feature-access and relevant pipeline/form suites were included in the focused command below.

The WS1.10 six-test focused suite is now seven tests. The recruiter application authorization suite remains nine tests; the two history assertions were added to existing permitted/denied actor test methods.

## Verification

Focused command:

```powershell
& .\mvnw.cmd '-Dmaven.repo.local=C:\Users\koram\AppData\Local\Temp\hirrapp-maven-repository' '-Dtest=RecruiterRouteAuthorizationIntegrationTest,RecruiterApplicationAuthorizationIntegrationTest,RecruiterInterviewWorkflowIntegrationTest,InterviewControllerIntegrationTest,RecruitmentPipelineIntegrationTest,JobManagementAndDynamicFormEngineIntegrationTest,CompanyFeatureGatingIntegrationTest' test
```

**Result:** Maven exit 0. Surefire reported 48 executed tests across selected classes, 0 failures, 0 errors, 0 skipped. Two named classes (`RecruitmentPipelineIntegrationTest` and `JobManagementAndDynamicFormEngineIntegrationTest`) were discovered but reported zero runnable JUnit tests; they do not contribute to the executed count. The two edited HTTP integration classes account for 16 tests, 0 failures/errors/skips. The earlier run with an incorrect expected 200 on recruiter history failed one assertion (actual 404); expectation was corrected to the existing ownership contract and the rerun passed.

Broad safe H2 command:

```powershell
& .\mvnw.cmd '-Dmaven.repo.local=C:\Users\koram\AppData\Local\Temp\hirrapp-maven-repository' '-Dtest=*,!PostgresModule19BulkActionIntegrationTest,!PostgresModule20SlaIntegrationTest,!PostgresModule21DuplicateDetectionIntegrationTest,!PostgresModule21IntegrationTest,!WebhookRecoveryPostgresIntegrationTest,!WebhookDeliveryPostgresIntegrationTest' test
```

**Result:** **4,619 tests, 0 failures, 0 errors, 1 skipped, Maven exit 0**, across 541 Surefire suites. Six direct-PostgreSQL classes above were excluded. The configured datasource was the in-memory H2 test database; this is not PostgreSQL verification. PostgreSQL was not contacted.

## Remaining untested routes and role/action combinations

- Recruiter sidebar stats as a separate request; multi-company accounts and active-company switching.
- Company job create/update/status/publish/pause/close/archive/share, plus each allowed company role and denied role on those mutations. The delete route now has one owner and one cross-owner case.
- Application status/stage aliases and history route semantics for all supported actors; cross-tenant history is now denied, but recruiter history is intentionally unavailable under candidate ownership as currently implemented.
- Pipeline stage `jobId` mismatch through HTTP, board/stage operations, assignment and evaluation mutations across recruiter, hiring manager, owner/admin and foreign-company cases.
- Interview role/action permutations, state-transition denials, and external calendar/provider side effects. Existing suites cover workflows, not provider-side effects in this run.
- Recommendation action dismiss/start and task create/complete/delete across two tenant actors; talent pool list/detail/candidate discovery HTTP tenant cases.
- Dynamic form version list/detail, private-template substitution, and each mutation's allowed/denied company-role combinations.
- Bulk/export: no such mapping exists on the audited recruiter application controller. Coverage for similarly named operations in other modules requires a distinct inventory; not assumed absent across the whole application.

These limits prevent a universal route authorization claim. Source review is not equivalent to exercising every role/resource/action combination over HTTP.

## Readiness and limitations

- Recruiter authorization coverage gate: **PARTIAL**, not PASS. The new tests close two named route coverage holes, but multiple WS1.10 role/action gaps remain.
- Confirmed WS1.11 vulnerabilities: none. Application source changes: none.
- H2 results do not establish PostgreSQL behavior. Six database-specific classes were excluded from the broad safe command.
- No external system, production database, deployment, or Module 06 work was performed. **Module 06 remains NO-GO.**
