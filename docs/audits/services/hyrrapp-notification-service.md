# hyrrapp-notification-service service audit

**Project:** `hyrrapp-notification-service`  
**Static source:** 363 Java files; **service-local tests:** 41 Java files.  
**Compose profile:** named in docker-compose.microservices.yml; actual route/health still requires deployment verification  
**Runtime status:** **UNVERIFIED**; a Maven project is not proof of production traffic.

## Current service boundary (static hypothesis)

```mermaid
flowchart LR
    Caller[Gateway / authorized service caller] --> API[hyrrapp-notification-service API]
    API --> Policy[Identity, tenant and input policy]
    Policy --> Logic[Owning hyrrapp-notification-service domain rules]
    Logic --> DB[(Configured data store)]
    Logic -. durable event / provider call .-> SideEffect[Downstream work]
    SideEffect --> Recovery[Retry, reconciliation and alert]
    DB --> Response[Stable API response]
```

This is a boundary hypothesis, not a source-derived transaction trace. Verify exact controllers, security configuration, repositories, Compose, gateway routes, Kubernetes manifests and CI. Shared database usage or gateway presence must not be confused with independent ownership.

## Source, config and test evidence

- Source root: `services/hyrrapp-notification-service/src/main/java/` (363 Java files).
- Test root: `services/hyrrapp-notification-service/src/test/` (41 Java test files).
- Relevant manifests:
- `services/hyrrapp-notification-service/pom.xml`
- `services/hyrrapp-notification-service/Dockerfile`
- `services/hyrrapp-notification-service/src/main/resources/application.yaml`
- `services/hyrrapp-notification-service/src/main/resources/application-prod.yaml`
- Local test files:
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/automation/Module33NotificationAutomationEngineAndWorkflowsTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/capacity/Module49CapacityAutoscalingAndCostOptimizationTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/catalog/Module27NotificationFeatureCatalogTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/contract/Module41ContractEvolutionAndDeprecationTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/decision/Module31NotificationRelevancePriorityAndChannelSelectionTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/delivery/Module44EmailProviderAdapterFrameworkTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/enforcement/Module28NotificationEntitlementAndUsageControlTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/explainability/Module32NotificationExplainabilityFeedbackAndQualityTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/featureflag/Module43FeatureFlagAndEmergencyControlsTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/governance/Module50ArchitectureFitnessAndGovernanceTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/integration/Module39EndToEndMicroservicesIntegrationTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/Module07NotificationConfigurationAndSecretsValidationTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/Module08NotificationServiceDiscoveryAndHealthTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/Module11NotificationDomainAndLifecycleTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/Module12NotificationDataIntegrityAndRetentionTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/Module13NotificationConsumerInboxTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/Module14NotificationApiContractAndCompatibilityTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/Module15NotificationSecurityAndConsentTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/Module16SuperAdminNotificationControlCenterTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/Module17NotificationPolicyServiceAndVersioningTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/Module18EmailDesignSystemAndRenderingEngineTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/Module19SuperAdminEmailTemplateStudioTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/Module20AuthenticationRecruitmentAdminEmailWorkflowsTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/Module21EmailDeliveryServiceProviderAndDnsTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/Module22MultiProviderFailoverBounceComplaintSuppressionTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/Module23NotificationInboxPreferencesQuietHoursDigestTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/Module24BackgroundJobSchedulingAndRecoveryTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/Module25RealtimeNotificationSseAndBrowserPushTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/Module26SubscriptionNotificationIntegrationTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/Module36NotificationServiceMigrationTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/NotificationServiceArchitectureTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/NotificationServiceIntegrationTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/observability/Module34CentralizedObservabilityAndTelemetryTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/performance/Module40NotificationPerformanceAndReadinessTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/portability/Module46DataPortabilityAndSchemaEvolutionTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/recovery/Module38DisasterRecoveryAndRestorationTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/recovery/Module48DisasterRecoveryAndRegionalResilienceTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/redis/Module37RedisArchitectureAndReliabilityTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/security/Module47SoftwareSupplyChainSecurityTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/subscription/Module29SubscriptionEventProcessingAndReconciliationTest.java`
- `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/tenantconfig/Module45TenantConfigurationTest.java`

## Improved enterprise service flow

**Target work:** Own notification inbox/delivery and provider outcomes; consent, idempotency, retries, suppression, DLQ and operator replay.

```mermaid
flowchart LR
    User[Public client or trusted caller] --> Edge[Gateway route + correlation]
    Edge --> Auth[Authenticated service identity]
    Auth --> Scope[Resource, role and tenant authorization]
    Scope --> Contract[Validated, versioned request]
    Contract --> Domain[Idempotent hyrrapp-notification-service operation]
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

**Target focus:** Own notification inbox/delivery and provider outcomes; consent, idempotency, retries, suppression, DLQ and operator replay.

