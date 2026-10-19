# HirrApp Recommendation Module Audit

**Audit date:** 2026-10-17 (Asia/Calcutta)  
**Repository:** `careertrack-backend`  
**Status:** AUDIT PARTIALLY COMPLETED — source inventory and key flows inspected; exhaustive behavioral verification is limited by the size of the module and the existing dirty worktree.

## 1. Executive summary

This is a large Spring Boot recommendation subsystem, not a single feed endpoint. It includes candidate/job/company discovery, personalized job feeds, matching and ranking, career/skill development, interview preparation, hiring actions, feedback/history, tracking, explainability, experiments, analytics, background tasks, caching, operational controls, and static browser UI. The Java package contains **299 files**, recommendation-related static resources identified under `src/main/resources/static` contain **18 files**, the identified manual SQL migration set has **13 files** (versions V45–V60 with numbering gaps), and tests matched by recommendation naming/path search total **87** across Java and JavaScript. These are path-search counts, not a claim that every indirect integration file in the repository is included.

Important confirmed concern: `RecommendationRankingController` exposes `POST /api/v1/recommendations/ranking/evaluate`, `GET .../config`, and `GET .../strategies` without method-level authentication/role annotations, while its mutation endpoints are restricted. The application-wide security rules were not fully revalidated against the current dirty working tree, so effective exposure is **partially verified**, not asserted as unauthenticated access. Separately, several admin/operations endpoint families and API/UI mismatches need targeted review. No source changes were made beyond this report.

## 2. Scope, method, and limitations

Inspected repository root, `pom.xml`, `README.md`, recommendation Java package inventory, controller mappings and annotations, key feed/ranking/cache code, recommendation SQL migration filenames, frontend recommendation searches, matching tests, and current Git status. Existing `docs/recommendation-engine/` module documents were discovered (modules 01 onward) but not treated as proof of current runtime behavior. The working tree already contains extensive unrelated modified and untracked files, including shared security/configuration and many tests; those changes were preserved. No credentials or environment values are reproduced.

Not fully inspected: every one of the 299 Java files and all 87 tests line-by-line; all frontend pages and all module documents; schema state on a live PostgreSQL instance; live Redis behavior; deployed route exposure; runtime UI/API behavior; production metrics; query plans/load. `package.json` was not present at repository root. No deployment environment was used.

Evidence labels: **VERIFIED** = directly observed in current source/configuration; **PARTIALLY VERIFIED** = evidence is incomplete or depends on uninspected layers; **NOT VERIFIED** = not executed or insufficient evidence; **MISSING** = searched and no implementation found; **DEFECT** = incorrect behavior established by evidence.

## 3. Repository architecture and stack

`README.md` and `pom.xml` identify a Java 21, Spring Boot 4.1.1 Maven application, Spring MVC, Spring Security/JWT, Spring Data JPA, PostgreSQL, Redis, and a modular monolith. Static web assets are served from `src/main/resources/static`; JavaScript tests are stored in `src/test/javascript`. Build metadata is in `pom.xml`; repository-level `package.json` is absent, so the JS test runner/package contract is not established here. Recommendation SQL files are in `src/main/resources/db/manual`; the word `manual` means automatic migration execution must not be assumed.

## 4. Capabilities discovered

| Capability | Evidence / implementation area | Status |
|---|---|---|
| Personalized job feed, saved jobs, similar/alternative jobs | `controller/RecommendationFeedController`, job/similar services, persistence | VERIFIED source path |
| People, company, skills, candidate discovery and talent pools | feed/discovery/talent-pool controllers and services | VERIFIED source path |
| Candidate-job match records and scoring | `CandidateJobMatch`, matching controller/services, V53 SQL | VERIFIED source path |
| Ranking strategies/configuration | ranking controller, unified ranking service, ranking DTOs/enums | VERIFIED source path |
| User preferences, interest profile, behavioral activity | preference/profile/tracking controllers and entities | VERIFIED source path |
| Feedback, dismissals, history and impressions | feedback/history/tracking controllers and entities | VERIFIED source path |
| Career intelligence, skill gaps/objectives | career intelligence and skill gap controllers/services | VERIFIED source path |
| Interview prep and hiring action recommendations | dedicated controllers/services/DTOs | VERIFIED source path |
| Explainability, experiments, quality analytics | subpackages `explainability`, `experiment`, `analytics` | VERIFIED source path |
| Cache, diversity/freshness, scheduled/event refresh, resilience | `cache`, `scheduler`, `event`, `resilience`, `metrics` | VERIFIED source path; runtime behavior NOT VERIFIED |

## 5. File inventory and responsibility map

The exhaustive repository-relative file inventory for recommendation package code, related static resources, recommendation SQL, and matched tests is appended below, grouped by source area. Package-level roles: `controller` maps HTTP requests to services; `service`/`service/impl` implements orchestration and domain logic; `repository` defines persistence queries; `entity` defines JPA persistence; `dto` and its subpackages define API/service contracts; `mapper` transforms entities/domain records to response objects; `criteria` validates/sanitizes/bounds search; `config` and `model` define runtime configuration/data structures; `cache`, `scheduler`, `event`, `experiment`, `analytics`, `explainability`, `health`, `metrics`, `resilience`, `integration`, and `security` provide their respective cross-cutting concerns. The inventory is a name/path inventory; each item's behavior must be read at implementation time and is not implied solely by its name.

## 6. Backend flow and principal execution traces

### Job recommendation feed

`GET /api/v1/recommendations/jobs` in `controller/RecommendationFeedController.java` accepts query aliases, location, employment/work arrangement, salary bounds, score threshold, exclusions, sort aliases/direction, and page/size. It sanitizes query and validates ranges/sort/page via `RecommendationSearchFilterValidator`; builds `JobRecommendationRequest`; invokes `JobRecommendationService.getRecommendedJobs(principal, request, pageable)`; wraps `PageResponse<JobRecommendationDto>` in `ApiResponse`. The service/repository/mapping path is represented by `service`, `repository`, `mapper`, `entity`, and shared job-posting modules. Full query predicates, preference application, transaction boundaries, cache keys/invalidation, and DTO field parity were not exhaustively traced; mark those details PARTIALLY VERIFIED pending file-level review.

### Ranking

`RecommendationRankingController` delegates to `UnifiedRecommendationRankingService`. Evaluate accepts caller-provided items and page/size; config reads may include a company ID and call `RecommendationSecurityValidator.assertCompanyTenantAccess`; updates and cache clear require administrative roles; global cache clear has an additional ADMIN/SUPER_ADMIN check. **Finding R-01 (P1 candidate, partially verified):** read/evaluate/strategy mappings lack controller method `@PreAuthorize`; verify global `SecurityConfig` and tenant data handling before assigning a final security severity. Evaluate passes a caller-supplied company ID into `RankingContext`; explicit tenant validation is not visible in that method, so test cross-tenant behavior. Files: `controller/RecommendationRankingController.java`, `security/RecommendationSecurityValidator.java`, `config/SecurityConfig.java`.

### Tracking, feedback, profile, cache

Tracking endpoints in `RecommendationTrackingController` accept single/batch impression and activity requests and expose the authenticated user's activity/signals. Feedback and preference controllers use `UserPrincipal` and service calls. Cache implementation `cache/service/impl/RecommendationCacheServiceImpl.java` obtains shared cache/lock services through `ObjectProvider`, returns misses when cache infrastructure is unavailable, deserializes a versioned envelope, rejects expired entries, supports negative cache hits, and records in-memory counters. Key construction, TTL/config, eviction callers, and each generation service's actual cache adoption require additional cross-reference before asserting freshness guarantees.

## 7. Frontend flows and API contract

Static recommendation JS includes an API helper, explainability component, experiment manager, analytics component, and tracker; static recommendation CSS and admin recommendation configuration UI also exist. The job feed is consumed by application UI outside the recommendation-named directory, so the recommendation-named inventory is not a complete UI integration list. The JS explain component calls `/api/v1/recommendations/explain` and `/explain/candidate-match`; experiment UI calls `/api/v1/recommendations/experiments` family. Endpoint matching was not exhaustively reconciled with every controller; no global claim of contract parity is made.

| UI/API surface | Backend evidence | Contract status |
|---|---|---|
| Job discovery feed | `RecommendationFeedController` `/jobs` | PARTIALLY VERIFIED; full page integration not read |
| Explainability modal | `recommendation-explain.js` calls explain endpoints | PARTIALLY VERIFIED; payload/error parity not checked |
| Experiment manager | `recommendation-experiments.js` uses experiments, evaluation, rollback, transition | PARTIALLY VERIFIED; controller contract not line-by-line compared |
| Admin recommendation settings | `static/app/admin/recommendations/` | NOT VERIFIED end-to-end |
| Analytics/tracking | recommendation analytics/tracker assets and API controllers | PARTIALLY VERIFIED |

## 8. API inventory

Controller base paths confirmed by source search include `/api/v1/recommendations`, `/profile`, `/talent-pools`, `/skills`, `/tracking`, `/ranking`, `/preferences`, `/observability`, `/history`, `/feedback`, `/hiring-actions`, and additional specialized controllers for candidate discovery/matching, career intelligence, interview prep, diversity, config, analytics, cache, event operations, experiments, explainability, integration, and scheduler operations. Exact method/path/HTTP-security matrix should be generated from annotations and `SecurityConfig` in a follow-up API contract pass; method-level security annotations are present on many user routes but inconsistent visibility across controllers requires route-by-route verification. The primary-feed and ranking endpoint examples above are directly observed.

## 9. Database and lifecycle

Core entities directly seen include `RecommendationActivity`, `RecommendationConfig`, `RecommendationFeedback`, `RecommendationHistory`, `RecommendationImpression`, `UserRecommendationPreference`, `UserInterestProfile`, `UserInterestDimension`, `UserLearningObjective`, `UserSavedJob`, `CandidateJobMatch`, and `RecruiterTask`, with further entities in subpackages. Repository interfaces and manual SQL migrations are included in the appended inventory. SQL filenames found: V45, V46, V47, V48, V49, V50, V51, V53, V56, V57, V58, V59, V60. Gaps (e.g. V52, V54–55) are observed in this recommendation-filtered filename set only; not evidence of missing global migrations. The SQL set includes persistence/feedback, config/flags, preferences/history, activity/impressions, interest/intent, career/skills, feedback controls, candidate-job matches, analytics snapshots, experiments, background tasks, search/index optimization, and performance/resilience. Since files are under `db/manual`, migration application order and production schema alignment are NOT VERIFIED. No live DB or destructive migration was run.

## 10. Algorithm, personalization, security and integrations

Ranking enums/DTOs indicate multiple strategies, normalized scoring, sort behavior, and score semantics; candidate-job matching, skill gap, behavioral intent, interest profiles, and recency/freshness are represented in code/docs/tests. Exact formulas, missing-signal handling, calibration, fairness impact, and deterministic guarantees are NOT VERIFIED without reading strategy and scorer implementations. Security relies on Spring Security, method-level annotations, authenticated principal propagation, and tenant validator services; correctness depends on global filter-chain matchers and per-service ownership checks, which are affected by current uncommitted edits and remain PARTIALLY VERIFIED. Integrations include jobs, users/auth principal, company, follow/network discovery, applications (e.g. applied-job exclusions), learning/interview/hiring workflows, shared Redis cache/lock/invalidation, and event/scheduling infrastructure; exact event delivery guarantees were not proven.

## 11. Defect and gap register

| ID | Severity | Finding / evidence | Impact and confidence | Action / regression |
|---|---|---|---|---|
| R-01 | P1 candidate; severity PARTIALLY VERIFIED | Ranking evaluate/config-read/strategies methods have no visible method-level authorization in `RecommendationRankingController.java`; evaluate also accepts optional `companyId` without an inline tenant assertion. Global filter chain may compensate. | Possible exposure of operational ranking/config data or cross-tenant context; medium confidence until security matcher and service are checked. | Test anonymous/authenticated and cross-tenant calls against the actual filter chain; enforce endpoint and tenant policy if absent. |
| R-02 | P2 | Recommendation SQL is under `src/main/resources/db/manual`; application/CI execution is not established by this audit. | New installs or upgrades may omit required tables/indexes; medium confidence, operationally important. | Verify migration runner/deployment runbook and schema version; add reproducible schema validation in CI. |
| R-03 | P2 | Frontend/backend contract parity for explainability, experiments, admin config, tracking was not established. | UI can fail despite both sides existing; confidence low (verification gap, not confirmed defect). | Build route/payload contract tests and run browser/API integration checks. |
| R-04 | P2 | Full cache adoption, invalidation, and tenant-key isolation not yet traced. | Stale or cross-tenant results are possible only if keying/invalidation is incorrect; speculative until verified. | Audit every cache call/key and test tenant separation and mutation invalidation. |

R-02–R-04 are verification gaps, not confirmed defects. There were no confirmed P0/P1 implementation defects from the bounded inspection; R-01 is a security concern pending global rules.

## 12. Tests and verification

Repository search found **87** test files matching recommendation naming/path filters across Java and JS, including controller/service, persistence, cache, security/tenant isolation, scheduler/events, ranking, diversity/freshness, end-to-end and frontend tests (full paths appended). Executed `node --test` against the recommendation-named JavaScript test files: **79 passed, 0 failed, 0 skipped**. Attempted targeted Maven tests (`RecommendationFeedControllerTest`, `RecommendationSecurityAndTenantIsolationTest`, `UnifiedRecommendationRankingServiceTest`), but the repository wrapper failed before Maven started with `Cannot index into a null array` / `Cannot start maven from wrapper`; therefore **Java tests executed: 0**. A first broad Node invocation using a directory path also failed because Node 24 did not resolve the directory; the subsequent explicit-file run succeeded. Test claims in existing module docs were not re-executed. The missing root `package.json` leaves the intended JS package scripts/dependencies contract unclear, although the tests execute directly with the installed Node runtime.

## 13. Prioritized implementation plan

| Task | Priority | Goal / files | Acceptance and verification |
|---|---|---|---|
| A1 | P1 | Resolve R-01 across `RecommendationRankingController`, `RecommendationSecurityValidator`, `SecurityConfig`, ranking service | Anonymous access denied where intended; company-scoped roles cannot read/evaluate/configure other tenants; role matrix tests pass. |
| B1 | P2 | Produce full endpoint/request/response contract matrix for all recommendation controllers and JS callers | Every UI call maps to a route and compatible fields/status/errors; automated contract checks cover endpoints. |
| D1 | P2 | Establish migration execution and schema parity for all recommendation SQL | Clean DB reaches expected schema; repeatable migration validation in CI/deployment docs. |
| D2 | P2 | Trace cache key dimensions and invalidation callers across feed/scoring/prefs/feedback/jobs | Tenant/user isolation, TTL/freshness, and mutation invalidation have tests. |
| F1 | P2 | Execute and classify existing Java and JS recommendation tests; fill missing integration/security cases | Record exact commands, pass/fail/skip and environment; tests cover end-to-end feed, feedback, refresh, failure fallback. |
| G1 | P3 | Profile recommendation query plans and workload before further performance changes | Baseline latency/query counts and load report; optimize only measured bottlenecks. |

## 14. Acceptance and end-to-end checklist

- [ ] Inventory and dependencies reviewed for every listed package and indirect frontend caller.
- [ ] `GET /jobs` principal → validation → preference/exclusion filters → query/scoring → mapping → page envelope → UI render verified.
- [ ] Save/unsave, apply exclusion, feedback/dismiss/restore, impression/activity tracking, and profile refresh lifecycle verified.
- [ ] Candidate discovery/matching and company/talent-pool authorization verified across tenants.
- [ ] Each recommendation API has an auth/role/ownership decision recorded and tested.
- [ ] Manual SQL application order, constraints/indexes, rollback, and live schema parity checked.
- [ ] Cache key isolation, TTL, invalidation and Redis outage fallback verified.
- [ ] UI loading/empty/error states and API schema parity verified.
- [ ] Java and JavaScript test suites executed with exact results recorded.
- [ ] Scheduler/event idempotency, retries, leases, and stale refresh behavior verified.

## 15. Final status and next steps

**AUDIT PARTIALLY COMPLETED.** The subsystem shape, major feature families, principal API flows, migration set, test inventory, and an authorization concern are documented with evidence. The 79 recommendation-named JavaScript tests passed. Java verification remains blocked by the Maven wrapper startup failure. This is not an exhaustive file-by-file behavioral audit. Continue with a method-by-method security/API pass, scorer/query/cache trace, UI payload parity review, migration-runner validation, and Java tests once Maven can be started. No claim is made that the module is production-ready or fixed.

## Appendix A — complete scoped file inventory

Generated from current repository paths on 2026-10-17. Paths are repository-relative. Test list is path matched, not a statement that each test executes or passes.

### Backend Java (299 files)

- `src/main/java/com/hyrrapp/modules/recommendation\service\UserInterestProfilingService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\UnifiedRecommendationRankingService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\TalentPoolRecommendationService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\SkillGapRecommendationService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\SimilarJobRecommendationService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\SimilarCandidateService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\RecommendationTrackingService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\RecommendationPreferenceService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\RecommendationPersistenceService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\RecommendationInterestSignalProvider.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\RecommendationHistoryService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\RecommendationFeedbackService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\RecommendationDiversityFreshnessService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\RecommendationDataRetentionService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\RecommendationConfigService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\RecommendationActivitySignalService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\ranking\WorkflowProductivityRankingStrategy.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\ranking\UnifiedCrossFamilyRankingStrategy.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\ranking\TalentAcquisitionRankingStrategy.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\ranking\RecommendationRankingStrategy.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\ranking\ProfessionalGraphRankingStrategy.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\ranking\OpportunityMatchingRankingStrategy.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\ranking\CareerDevelopmentRankingStrategy.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\PeopleRecommendationService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\JobRecommendationService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\InterviewPrepRecommendationService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\UserInterestProfilingServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\UnifiedRecommendationRankingServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\TalentPoolRecommendationServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\SkillGapRecommendationServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\SimilarJobRecommendationServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\SimilarCandidateServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\RecommendationTrackingServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\RecommendationPreferenceServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\RecommendationPersistenceServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\RecommendationHistoryServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\RecommendationFeedbackServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\RecommendationDiversityFreshnessServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\RecommendationDataRetentionServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\RecommendationConfigServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\RecommendationActivitySignalServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\PeopleRecommendationServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\JobRecommendationServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\InterviewPrepRecommendationServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\HiringActionRecommendationServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\CompanyRecommendationServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\CareerIntelligenceServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\CandidateJobMatchingServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\impl\CandidateDiscoveryServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\HiringActionRecommendationService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\CompanyRecommendationService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\CareerIntelligenceService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\CandidateJobMatchingService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\service\CandidateDiscoveryService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\security\RecommendationSecurityValidator.java`
- `src/main/java/com/hyrrapp/modules/recommendation\scheduler\service\RecommendationBackgroundTaskService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\scheduler\service\impl\RecommendationBackgroundTaskServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\scheduler\repository\RecommendationBackgroundTaskRepository.java`
- `src/main/java/com/hyrrapp/modules/recommendation\scheduler\RecommendationBackgroundScheduler.java`
- `src/main/java/com/hyrrapp/modules/recommendation\scheduler\enums\RecommendationTaskType.java`
- `src/main/java/com/hyrrapp/modules/recommendation\scheduler\enums\RecommendationTaskStatus.java`
- `src/main/java/com/hyrrapp/modules/recommendation\scheduler\enums\RecommendationTaskFailureCategory.java`
- `src/main/java/com/hyrrapp/modules/recommendation\scheduler\entity\RecommendationBackgroundTask.java`
- `src/main/java/com/hyrrapp/modules/recommendation\scheduler\dto\RecommendationTaskDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\scheduler\dto\RecommendationSchedulerMetricsDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\scheduler\dto\EnqueueRecommendationTaskRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\scheduler\controller\RecommendationSchedulerOperationsController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\scheduler\config\RecommendationSchedulingProperties.java`
- `src/main/java/com/hyrrapp/modules/recommendation\scheduler\config\RecommendationExecutorConfig.java`
- `src/main/java/com/hyrrapp/modules/recommendation\resilience\RecommendationResilienceService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\resilience\RecommendationCircuitBreaker.java`
- `src/main/java/com/hyrrapp/modules/recommendation\repository\UserSavedJobRepository.java`
- `src/main/java/com/hyrrapp/modules/recommendation\repository\UserRecommendationPreferenceRepository.java`
- `src/main/java/com/hyrrapp/modules/recommendation\repository\UserLearningObjectiveRepository.java`
- `src/main/java/com/hyrrapp/modules/recommendation\repository\UserInterestProfileRepository.java`
- `src/main/java/com/hyrrapp/modules/recommendation\repository\UserInterestDimensionRepository.java`
- `src/main/java/com/hyrrapp/modules/recommendation\repository\RecruiterTaskRepository.java`
- `src/main/java/com/hyrrapp/modules/recommendation\repository\RecommendationImpressionRepository.java`
- `src/main/java/com/hyrrapp/modules/recommendation\repository\RecommendationHistoryRepository.java`
- `src/main/java/com/hyrrapp/modules/recommendation\repository\RecommendationFeedbackRepository.java`
- `src/main/java/com/hyrrapp/modules/recommendation\repository\RecommendationConfigRepository.java`
- `src/main/java/com/hyrrapp/modules/recommendation\repository\RecommendationActivityRepository.java`
- `src/main/java/com/hyrrapp/modules/recommendation\repository\CandidateJobMatchRepository.java`
- `src/main/java/com/hyrrapp/modules/recommendation\model\MatchExplanation.java`
- `src/main/java/com/hyrrapp/modules/recommendation\metrics\RecommendationOperationalMetrics.java`
- `src/main/java/com/hyrrapp/modules/recommendation\metrics\dto\RecommendationOperationalSummaryDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\mapper\RecommendationMapper.java`
- `src/main/java/com/hyrrapp/modules/recommendation\integration\service\RecommendationIntegrationService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\integration\service\impl\RecommendationIntegrationServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\integration\event\RecommendationEventListener.java`
- `src/main/java/com/hyrrapp/modules/recommendation\integration\dto\UnifiedRecommendationOverviewDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\integration\dto\UnifiedRecommendationItemDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\integration\dto\UnifiedRecommendationFeedResponse.java`
- `src/main/java/com/hyrrapp/modules/recommendation\integration\dto\UnifiedRecommendationFeedRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\integration\dto\RecommendationApiEndpointInfoDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\integration\dto\RecommendationApiCatalogDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\integration\dto\PipelineStageDistributionDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\integration\dto\InterviewerRecommendationOverviewDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\integration\dto\HiringManagerRecommendationOverviewDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\integration\dto\HiringBottleneckDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\integration\dto\CompanyJobComparisonDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\integration\dto\CompanyHiringIntelligenceDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\integration\controller\RecommendationIntegrationController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\health\RecommendationHealthIndicator.java`
- `src/main/java/com/hyrrapp/modules/recommendation\explainability\service\RecommendationExplainabilityService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\explainability\service\impl\RecommendationExplainabilityServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\explainability\model\FactorStatus.java`
- `src/main/java/com/hyrrapp/modules/recommendation\explainability\model\ExplanationFactorCategory.java`
- `src/main/java/com/hyrrapp/modules/recommendation\explainability\dto\RecommendationExplanationDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\explainability\dto\MatchReasonRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\explainability\dto\MatchReasonDetailDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\explainability\dto\ExplanationFactorDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\explainability\controller\RecommendationExplainabilityController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\service\RecommendationExperimentService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\service\impl\RecommendationExperimentServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\repository\RecommendationExperimentRepository.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\repository\ExperimentVariantRepository.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\repository\ExperimentExposureRepository.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\repository\ExperimentAuditLogRepository.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\repository\ExperimentAssignmentRepository.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\model\ExperimentStatus.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\model\ExperimentResultStatus.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\model\ExperimentMetricType.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\model\ExperimentLifecycleAction.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\model\ExperimentalUnitType.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\entity\RecommendationExperiment.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\entity\ExperimentVariant.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\entity\ExperimentExposure.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\entity\ExperimentAuditLog.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\entity\ExperimentAssignment.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\dto\VariantPerformanceDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\dto\ExperimentVariantDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\dto\ExperimentUpdateRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\dto\ExperimentTransitionRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\dto\ExperimentRollbackRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\dto\ExperimentGuardrailReportDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\dto\ExperimentExposureRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\dto\ExperimentEvaluationDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\dto\ExperimentDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\dto\ExperimentCreateRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\dto\ExperimentAssignmentDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\experiment\controller\RecommendationExperimentController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\event\service\RecommendationEventUpdateService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\event\service\impl\RecommendationEventUpdateServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\event\RecommendationFeedbackEvent.java`
- `src/main/java/com/hyrrapp/modules/recommendation\event\dto\TriggerRecommendationRefreshRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\event\dto\RecommendationEventProcessingResult.java`
- `src/main/java/com/hyrrapp/modules/recommendation\event\dto\RecommendationEventMetricsDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\event\controller\RecommendationEventOperationsController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\enums\SuppressionReason.java`
- `src/main/java/com/hyrrapp/modules/recommendation\enums\SkillVerificationStatus.java`
- `src/main/java/com/hyrrapp/modules/recommendation\enums\SkillPriority.java`
- `src/main/java/com/hyrrapp/modules/recommendation\enums\SkillMatchStatus.java`
- `src/main/java/com/hyrrapp/modules/recommendation\enums\SkillGapStatus.java`
- `src/main/java/com/hyrrapp/modules/recommendation\enums\ScoreSemantics.java`
- `src/main/java/com/hyrrapp/modules/recommendation\enums\RecommendationSortField.java`
- `src/main/java/com/hyrrapp/modules/recommendation\enums\RecommendationCategory.java`
- `src/main/java/com/hyrrapp/modules/recommendation\enums\RecommendationActivityType.java`
- `src/main/java/com/hyrrapp/modules/recommendation\enums\RankingStrategyType.java`
- `src/main/java/com/hyrrapp/modules/recommendation\enums\RankingFamily.java`
- `src/main/java/com/hyrrapp/modules/recommendation\enums\ProficiencyLevel.java`
- `src/main/java/com/hyrrapp/modules/recommendation\enums\LearningObjectiveStatus.java`
- `src/main/java/com/hyrrapp/modules/recommendation\enums\InterviewPrepCategory.java`
- `src/main/java/com/hyrrapp/modules/recommendation\enums\InterestDimension.java`
- `src/main/java/com/hyrrapp/modules/recommendation\enums\HiringActionStatus.java`
- `src/main/java/com/hyrrapp/modules/recommendation\enums\HiringActionPriority.java`
- `src/main/java/com/hyrrapp/modules/recommendation\enums\HiringActionCategory.java`
- `src/main/java/com/hyrrapp/modules/recommendation\enums\FeedbackType.java`
- `src/main/java/com/hyrrapp/modules/recommendation\enums\ExplanationType.java`
- `src/main/java/com/hyrrapp/modules/recommendation\enums\CareerLevel.java`
- `src/main/java/com/hyrrapp/modules/recommendation\enums\BehavioralIntent.java`
- `src/main/java/com/hyrrapp/modules/recommendation\entity\UserSavedJob.java`
- `src/main/java/com/hyrrapp/modules/recommendation\entity\UserRecommendationPreference.java`
- `src/main/java/com/hyrrapp/modules/recommendation\entity\UserLearningObjective.java`
- `src/main/java/com/hyrrapp/modules/recommendation\entity\UserInterestProfile.java`
- `src/main/java/com/hyrrapp/modules/recommendation\entity\UserInterestDimension.java`
- `src/main/java/com/hyrrapp/modules/recommendation\entity\RecruiterTask.java`
- `src/main/java/com/hyrrapp/modules/recommendation\entity\RecommendationImpression.java`
- `src/main/java/com/hyrrapp/modules/recommendation\entity\RecommendationHistory.java`
- `src/main/java/com/hyrrapp/modules/recommendation\entity\RecommendationFeedback.java`
- `src/main/java/com/hyrrapp/modules/recommendation\entity\RecommendationConfig.java`
- `src/main/java/com/hyrrapp/modules/recommendation\entity\RecommendationActivity.java`
- `src/main/java/com/hyrrapp/modules/recommendation\entity\CandidateJobMatch.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\UserSkillDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\UserLearningObjectiveDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\TalentPoolSummaryDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\TalentPoolCandidateDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\SkillGapRecommendationDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\SimilarJobDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\SimilarCandidateDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\response\UserInterestProfileDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\response\SkillMatchResultDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\response\SkillGapDetailDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\response\SkillGapAnalysisResponseDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\response\RecommendationSignalSummaryDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\response\RecommendationHistoryDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\response\RecommendationDismissalStatusDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\response\RecommendationActivityDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\response\ProfileRebuildResponseDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\response\LearningProgressSummaryDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\response\JobCompatibilityResponseDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\response\CareerReadinessDimensionDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\response\CareerIntelligenceSummaryDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\response\CandidateDiscoveryContextDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\response\BehavioralIntentSummaryDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\request\UserSkillUpdateRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\request\UserSkillCreateRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\request\UserLearningObjectiveRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\request\UpdatePrepChecklistRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\request\TalentPoolFilterRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\request\RecommendationPreferencesDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\request\RecommendationFeedbackRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\request\RecommendationDismissalRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\request\PeopleRecommendationRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\request\JobRecommendationRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\request\InterviewPrepFilterRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\request\ImpressionRecordRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\request\HiringActionFilterRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\request\CreateRecruiterTaskRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\request\CompanyRecommendationRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\request\CandidateRecommendationRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\request\CandidateDismissalRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\request\CandidateDiscoveryFilterRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\request\BatchImpressionRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\request\BatchActivityRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\request\ActivityRecordRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\ranking\RankingStrategyInfoDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\ranking\RankingEvaluationRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\ranking\RankingContext.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\ranking\RankingConfigDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\ranking\RankedResult.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\ranking\RankableItem.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\PeopleRecommendationDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\JobRecommendationDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\InterviewPrepRecommendationDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\InterviewPrepOverviewDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\InterviewPreparationDossierDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\HiringActionRecommendationDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\HiringActionOverviewDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\diversity\SuppressedItemDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\diversity\DiversityFilterResponse.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\diversity\DiversityFilterRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\diversity\DiversityConfigDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\diversity\DeduplicationMetricsDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\DimensionScoreDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\config\UpdateRecommendationConfigRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\config\RecommendationFeatureFlagDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\config\RecommendationConfigResponse.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\CompanyRecommendationDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\CareerGrowthRecommendationDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\CandidateRecommendationDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\dto\BaseRecommendationDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\criteria\RecommendationSearchFilterValidator.java`
- `src/main/java/com/hyrrapp/modules/recommendation\criteria\RecommendationQueryCriteria.java`
- `src/main/java/com/hyrrapp/modules/recommendation\controller\UserInterestProfileController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\controller\TalentPoolRecommendationController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\controller\SkillGapRecommendationController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\controller\RecommendationTrackingController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\controller\RecommendationRankingController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\controller\RecommendationPreferenceController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\controller\RecommendationObservabilityController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\controller\RecommendationHistoryController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\controller\RecommendationFeedController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\controller\RecommendationFeedbackController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\controller\RecommendationDiversityController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\controller\RecommendationConfigController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\controller\InterviewPrepRecommendationController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\controller\HiringActionRecommendationController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\controller\CareerIntelligenceController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\controller\CandidateJobMatchingController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\controller\CandidateDiscoveryController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\config\RecommendationFeatureFlagKeys.java`
- `src/main/java/com/hyrrapp/modules/recommendation\config\RecommendationConfigProperties.java`
- `src/main/java/com/hyrrapp/modules/recommendation\cache\service\RecommendationCacheService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\cache\service\RecommendationCacheKeyBuilder.java`
- `src/main/java/com/hyrrapp/modules/recommendation\cache\service\impl\RecommendationCacheServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\cache\model\RecommendationCacheEnvelope.java`
- `src/main/java/com/hyrrapp/modules/recommendation\cache\dto\TargetedCacheEvictionResult.java`
- `src/main/java/com/hyrrapp/modules/recommendation\cache\dto\TargetedCacheEvictionRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation\cache\dto\RecommendationCacheMetricsDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\cache\controller\RecommendationCacheOperationsController.java`
- `src/main/java/com/hyrrapp/modules/recommendation\cache\config\RecommendationCacheProperties.java`
- `src/main/java/com/hyrrapp/modules/recommendation\analytics\service\RecommendationQualityAnalyticsService.java`
- `src/main/java/com/hyrrapp/modules/recommendation\analytics\service\impl\RecommendationQualityAnalyticsServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation\analytics\repository\RecommendationMetricSnapshotRepository.java`
- `src/main/java/com/hyrrapp/modules/recommendation\analytics\model\SampleStatus.java`
- `src/main/java/com/hyrrapp/modules/recommendation\analytics\model\RelevanceGrade.java`
- `src/main/java/com/hyrrapp/modules/recommendation\analytics\model\MetricTimeWindow.java`
- `src/main/java/com/hyrrapp/modules/recommendation\analytics\entity\RecommendationMetricSnapshot.java`
- `src/main/java/com/hyrrapp/modules/recommendation\analytics\dto\RecommendationMetricsSummaryDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\analytics\dto\RecommendationAnalyticsFilterDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\analytics\dto\RankingVersionComparisonDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\analytics\dto\QualityEvaluationMetricsDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\analytics\dto\PerformanceReliabilityMetricsDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\analytics\dto\OutcomeMetricsDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\analytics\dto\MetricDefinitionDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\analytics\dto\EngagementMetricsDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\analytics\dto\CompanyRecommendationMetricsDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation\analytics\controller\RecommendationAnalyticsController.java`

### Recommendation static assets (18 files)

- `src/main/resources/static\css\recommendations.css`
- `src/main/resources/static\css\recommendations-experiments.css`
- `src/main/resources/static\css\recommendations-analytics.css`
- `src/main/resources/static\js\components\recommendations\recommendation-explain.js`
- `src/main/resources/static\js\components\recommendations\recommendation-experiments.js`
- `src/main/resources/static\js\components\recommendations\recommendation-api.js`
- `src/main/resources/static\js\components\recommendations\recommendation-analytics.js`
- `src/main/resources/static\js\components\recommendation-tracker.js`
- `src/main/resources/static\app\user\settings\forms\recommendation-preferences\recommendation-preferences.js`
- `src/main/resources/static\app\user\settings\forms\recommendation-preferences\recommendation-preferences.html`
- `src/main/resources/static\app\user\settings\forms\recommendation-preferences\recommendation-preferences.css`
- `src/main/resources/static\app\user\profile\recommendation-modal\recommendation-modal.js`
- `src/main/resources/static\app\user\profile\recommendation-modal\recommendation-modal.html`
- `src/main/resources/static\app\user\profile\recommendation-modal\recommendation-modal.css`
- `src/main/resources/static\app\user\profile\recommendation-modal\recommendation-modal.api.js`
- `src/main/resources/static\app\admin\recommendations\recommendation-config.js`
- `src/main/resources/static\app\admin\recommendations\recommendation-config.css`
- `src/main/resources/static\app\admin\recommendations\index.html`

### Recommendation manual SQL (13 files)

- `src/main/resources/db/manual\V60_1__recommendation_performance_scalability_and_resilience.sql`
- `src/main/resources/db/manual\V59_1__recommendation_search_filter_and_index_optimization.sql`
- `src/main/resources/db/manual\V58_1__recommendation_background_tasks_and_scheduling.sql`
- `src/main/resources/db/manual\V57_1__recommendation_experiments_and_ab_testing.sql`
- `src/main/resources/db/manual\V56_1__recommendation_quality_and_analytics_snapshots.sql`
- `src/main/resources/db/manual\V53_1__candidate_job_matches.sql`
- `src/main/resources/db/manual\V51_1__recommendation_feedback_dismissals_and_controls.sql`
- `src/main/resources/db/manual\V50_1__recommendation_career_intelligence_and_skills.sql`
- `src/main/resources/db/manual\V49_1__recommendation_interest_profiling_and_behavioral_intent.sql`
- `src/main/resources/db/manual\V48_1__recommendation_activities_and_impression_tracking.sql`
- `src/main/resources/db/manual\V47_1__recommendation_preferences_and_history.sql`
- `src/main/resources/db/manual\V46_1__recommendation_configuration_and_flags.sql`
- `src/main/resources/db/manual\V45_1__recommendation_persistence_and_feedback.sql`

### Recommendation tests (87 files)

- `src/test\javascript\recommendation-search-pagination.test.mjs`
- `src/test\javascript\recommendation-scheduling.test.mjs`
- `src/test\javascript\recommendation-integration.test.mjs`
- `src/test\javascript\recommendation-explainability.test.mjs`
- `src/test\javascript\recommendation-experiments.test.mjs`
- `src/test\javascript\recommendation-events.test.mjs`
- `src/test\javascript\recommendation-diversity-freshness.test.mjs`
- `src/test\javascript\recommendation-caching.test.mjs`
- `src/test\javascript\recommendation-analytics.test.mjs`
- `src/test\javascript\network-discovery-recommendations.test.mjs`
- `src/test\javascript\interview-prep-recommendations.test.mjs`
- `src/test\javascript\hiring-action-recommendations.test.mjs`
- `src/test\javascript\company-recommendation-dashboard.test.mjs`
- `src/test\javascript\career-growth-recommendations.test.mjs`
- `src/test\java\com\hyrrapp\modules\recommendation\UserRecommendationPreferenceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\UserInterestProfilingServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\UserInterestProfileControllerTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\UnifiedRecommendationRankingServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\TalentPoolRecommendationServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\TalentPoolRecommendationControllerTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\SkillGapRecommendationServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\SkillGapRecommendationControllerTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\SimilarJobRecommendationServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\SimilarCandidateServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\service\RecommendationDiversityFreshnessServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\security\RecommendationSecurityHardeningModule37Test.java`
- `src/test\java\com\hyrrapp\modules\recommendation\security\RecommendationSecurityAndTenantIsolationTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\scheduler\service\RecommendationBackgroundTaskServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\scheduler\controller\RecommendationSchedulerOperationsControllerTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\repository\RecommendationRepositoryIntegrationTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\RecommendationTrackingServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\RecommendationTrackingControllerTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\RecommendationSecurityValidatorTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\RecommendationRankingControllerTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\RecommendationPreferenceServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\RecommendationPreferenceControllerTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\RecommendationPersistenceServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\RecommendationPersistenceEntityTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\RecommendationMapperTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\RecommendationHistoryTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\RecommendationHistoryServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\RecommendationFeedControllerTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\RecommendationFeedbackServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\RecommendationFeedbackControllerTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\RecommendationDtoSerializationTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\RecommendationDataRetentionServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\RecommendationCriteriaValidationTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\RecommendationConfigServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\RecommendationCategoryTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\RecommendationActivityTypeTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\RecommendationActivitySignalServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\PersonalizedJobRecommendationEngineTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\performance\RecommendationPerformanceAndResilienceModule38Test.java`
- `src/test\java\com\hyrrapp\modules\recommendation\PeopleRecommendationServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\observability\RecommendationObservabilityModule39Test.java`
- `src/test\java\com\hyrrapp\modules\recommendation\JobRecommendationServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\InterviewPrepRecommendationServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\InterviewPrepRecommendationControllerTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\integration\service\RecommendationIntegrationServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\integration\RecommendationLifecycleE2EIntegrationTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\integration\controller\RecommendationIntegrationControllerTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\HiringActionRecommendationServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\HiringActionRecommendationControllerTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\FeedbackTypeTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\explainability\service\RecommendationExplainabilityServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\explainability\controller\RecommendationExplainabilityControllerTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\experiment\service\RecommendationExperimentServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\experiment\controller\RecommendationExperimentControllerTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\event\service\RecommendationEventUpdateServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\event\controller\RecommendationEventOperationsControllerTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\e2e\RecommendationModule40EndToEndVerificationTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\criteria\RecommendationSearchFilterValidatorTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\controller\RecommendationSearchPaginationIntegrationTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\controller\RecommendationDiversityControllerTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\CompanyRecommendationServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\CareerIntelligenceServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\CareerIntelligenceControllerTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\CandidateJobMatchingServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\CandidateJobMatchingControllerTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\CandidateDiscoveryServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\CandidateDiscoveryControllerTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\cache\service\RecommendationCacheServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\cache\service\RecommendationCacheKeyBuilderTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\cache\controller\RecommendationCacheOperationsControllerTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\BehavioralIntentAndDimensionTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\analytics\service\RecommendationQualityAnalyticsServiceTest.java`
- `src/test\java\com\hyrrapp\modules\recommendation\analytics\controller\RecommendationAnalyticsControllerTest.java`
