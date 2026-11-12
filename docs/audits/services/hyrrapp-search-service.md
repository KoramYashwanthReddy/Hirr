# hyrrapp-search-service service audit

**Project:** `hyrrapp-search-service`  
**Static source:** 628 Java files; **service-local tests:** 137 Java files.  
**Compose profile:** named in docker-compose.microservices.yml; actual route/health still requires deployment verification  
**Runtime status:** **UNVERIFIED**; a Maven project is not proof of production traffic.

## Current service boundary (static hypothesis)

```mermaid
flowchart LR
    Caller[Gateway / authorized service caller] --> API[hyrrapp-search-service API]
    API --> Policy[Identity, tenant and input policy]
    Policy --> Logic[Owning hyrrapp-search-service domain rules]
    Logic --> DB[(Configured data store)]
    Logic -. durable event / provider call .-> SideEffect[Downstream work]
    SideEffect --> Recovery[Retry, reconciliation and alert]
    DB --> Response[Stable API response]
```

This is a boundary hypothesis, not a source-derived transaction trace. Verify exact controllers, security configuration, repositories, Compose, gateway routes, Kubernetes manifests and CI. Shared database usage or gateway presence must not be confused with independent ownership.

## Source, config and test evidence

- Source root: `services/hyrrapp-search-service/src/main/java/` (628 Java files).
- Test root: `services/hyrrapp-search-service/src/test/` (137 Java test files).
- Relevant manifests:
- `services/hyrrapp-search-service/pom.xml`
- `services/hyrrapp-search-service/Dockerfile`
- `services/hyrrapp-search-service/src/main/resources/application.yaml`
- Local test files:
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/AdvancedDynamicFilterTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/analytics/SearchAnalyticsAndFeedbackTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/api/UnifiedSearchApiIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/api/UnifiedSearchRequestValidatorTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/architecture/SearchServiceArchitectureTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/autocomplete/SearchAutocompleteApiIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/autocomplete/SearchAutocompleteEngineTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/backfill/BackfillCheckpointTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/backfill/BackfillEligibilityTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/backfill/HistoricalBatchIndexerTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/backfill/HistoricalDataExtractorTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/backfill/SearchBackfillOrchestratorTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/booleanquery/AdvancedBooleanSearchAndQueryOperatorsTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/cache/DualTierSearchCacheManagerTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/cache/SearchCacheEnvelopeTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/cache/SearchCacheIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/cache/SearchCacheKeyBuilderTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/CandidateComparisonEvaluationEngineTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/CandidateEligibilityEngineTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/capacity/SearchCapacityAndHorizontalScalingTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/config/SearchEnvironmentConfigurationValidationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/config/SearchExceptionHandlerTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ContextAwareSearchInterpretationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/contract/SearchContractCompatibilityTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/CrossProfileMatchingEngineTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/deployment/SearchDeploymentAndReleaseValidationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/document/SearchDocumentEnvelopeTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/document/SearchDocumentIdTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/document/SearchDocumentMapperTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/document/SearchEntityRegistryTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/engine/SearchRelevanceAndQueryUnitTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/governance/config/SearchConfigurationAndRelevanceGovernanceTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/governance/SearchPlatformAdminApiIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/handover/FinalProjectHandoverIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/history/SearchHistoryApiIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/history/SearchHistoryServiceTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/index/candidate/CandidateDocumentMappingTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/index/candidate/CandidateIndexDefinitionTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/index/candidate/CandidateIndexMappingValidatorTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/index/candidate/CandidateIndexProvisionerTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/index/company/CompanyDocumentMappingTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/index/company/CompanyIndexDefinitionTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/index/company/CompanyIndexMappingValidatorTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/index/company/CompanyIndexProvisionerTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/index/document/DocumentIndexDefinitionTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/index/document/DocumentIndexMappingValidatorTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/index/document/DocumentIndexProvisionerTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/index/document/RecruitmentDocumentMappingTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/index/job/JobDocumentMappingTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/index/job/JobIndexDefinitionTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/index/job/JobIndexMappingValidatorTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/index/job/JobIndexProvisionerTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/index/multitenant/CanonicalIndexRegistryTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/index/multitenant/IndexFamilyTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/index/multitenant/IndexLifecycleStateTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/index/multitenant/SearchIndexLifecycleManagerTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/index/multitenant/TenantContextValidatorTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ingestion/SearchIngestionKafkaIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ingestion/SearchIngestionKafkaListenerTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ingestion/SearchIngestionWorkerTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/integration/SearchEndToEndIntegrationAndCrossRoleTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/interpretation/SearchQueryInterpretationApiIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/interpretation/SearchQueryInterpreterTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/MatchExplanationScoringEngineTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/migration/SearchIndexMigrationAndReindexingTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/Module39SearchIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/naturallanguage/DeterministicNaturalLanguageParserTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/navigation/SearchPaginationSortingFacetsApiIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/navigation/SearchPaginationSortingFacetsTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/normalization/SearchQueryNormalizationApiIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/normalization/SearchQueryNormalizerTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/observability/OpenSearchHealthIndicatorTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/observability/SearchHealthIndicatorsTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/observability/SearchObservabilityIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/observability/SearchOperationMetricsTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/orchestration/UniversalSearchOrchestrationApiIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/orchestration/UniversalSearchOrchestrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/performance/SearchBaselinePerformanceTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/performance/SearchConcurrencyAndCapacityTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/performance/SearchResilienceAndFailureInjectionTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/personalization/PersonalizedSearchPreferencesEngineTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/planning/SearchQueryPlannerTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/planning/SearchQueryPlanningApiIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/privacy/SearchDataDeletionServiceTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/privacy/SearchPrivacySanitizerTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/privacy/SearchSecurityAndPrivacyIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/quality/AutocompleteAndSuggestionQualityTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/quality/RetrievalCorrectnessAndFilteringQualityTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/quality/RoleAndTenantQualityVerificationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/quality/SearchQualityEvaluationDataset.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/quality/SearchRankingQualityAndRegressionTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/querybuilder/AdvancedSearchQueryBuilderTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/benchmark/CandidateRankingRegressionTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/benchmark/CompanyAndDocumentRankingRegressionTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/benchmark/ConfigurationRankingRegressionTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/benchmark/CrossDomainRankingRegressionTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/benchmark/EvaluationDatasetTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/benchmark/JobRankingRegressionTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/benchmark/RankingMetricsTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/benchmark/SearchRelevanceBenchmarkAdminApiIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/benchmark/SearchRelevanceBenchmarkEngineTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/candidate/CandidateRelevanceRankingApiIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/candidate/CandidateRelevanceRankingStrategyTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/company/CompanyAndDocumentRankingApiIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/company/CompanyRelevanceRankingStrategyTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/config/SearchRankingAdminApiIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/config/SearchRankingConfigurationServiceTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/crossdomain/CrossDomainDeduplicatorTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/crossdomain/CrossDomainDiversifierTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/crossdomain/CrossDomainFeatureFlagTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/crossdomain/CrossDomainRankingAndDiversificationApiIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/crossdomain/CrossDomainResultProcessorTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/document/DocumentRelevanceRankingStrategyTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/job/JobRelevanceRankingApiIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/job/JobRelevanceRankingStrategyTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/SearchRankingPropertiesTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/SearchRelevanceRankingApiIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/SearchRelevanceRankingEngineFeatureFlagTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ranking/SearchRelevanceRankingEngineTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/readiness/EnterpriseSearchAcceptanceAndReadinessTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/reconciliation/SearchEventReplayServiceTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/reconciliation/SearchReconciliationOrchestratorTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/recovery/SearchDisasterRecoveryAndContinuityTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/reliability/SearchFailureHandlingAndRetryTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/retrieval/OpenSearchHitResultMapperAndEngineTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/retrieval/OpenSearchMultiFieldQueryBuilderTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/retrieval/OpenSearchRetrievalApiIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/security/audit/SearchSecurityAuditAndComplianceTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/security/CrossRoleSearchAuthorizationIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/security/SearchAuthorizationIntegrationTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/security/SearchAuthorizationServiceTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/SkillMatchingEngineTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/slo/SearchReliabilityAndIncidentManagementTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/validation/CanonicalSchemaValidatorTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/validation/PrivacyAndAllowlistValidatorTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/validation/SearchDataValidationOrchestratorTest.java`
- `services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/validation/TenantIsolationValidatorTest.java`

## Improved enterprise service flow

**Target work:** Own index/query lifecycle; authorization before scoring, freshness, backfill, schema migration and projection recovery.

```mermaid
flowchart LR
    User[Public client or trusted caller] --> Edge[Gateway route + correlation]
    Edge --> Auth[Authenticated service identity]
    Auth --> Scope[Resource, role and tenant authorization]
    Scope --> Contract[Validated, versioned request]
    Contract --> Domain[Idempotent hyrrapp-search-service operation]
    Domain --> Store[(Authoritative store + migration history)]
    Domain --> Outbox[Durable event intent]
    Outbox --> Consumer[Retry-safe consumer / provider adapter]
    Store --> Telemetry[Trace, metrics, audit and SLO]
    Consumer --> Telemetry
    Telemetry --> Operator[Alert, runbook, replay / rollback]
```

## Required service gates

- Route, auth, schema/data owner and on-call owner are recorded; gateway/ingress/proxy/compose/Kubernetes agree.
- Test authorized, anonymous, wrong-role, cross-tenant, malformed, concurrent, duplicate, timeout, downstream-outage and replay paths.
- Apply least-privilege database identity; define tenant predicates, migration compatibility, retention and restore owner.
- Bound outbound calls and workers; make side effects idempotent; monitor queue lag, error rate, latency and dependency health.
- Publish immutable artifact digest/SBOM/provenance; enforce image/dependency vulnerability policy; rehearse deployment and rollback.

**Target focus:** Own index/query lifecycle; authorization before scoring, freshness, backfill, schema migration and projection recovery.

