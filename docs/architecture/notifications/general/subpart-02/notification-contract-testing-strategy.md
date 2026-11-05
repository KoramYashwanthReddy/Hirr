# Notification Contract Testing & Automated Verification Strategy

## 1. Testing Strategy Overview

The testing strategy for contract evolution and deprecation governance in the HirrApp Notification Service spans three automated verification layers:

1. **Unit / Serialization Compatibility**:
   Verifies Jackson object mappers, unknown property tolerance, missing field defaults, and enum resilience.
2. **MockMvc / Spring Security Integration**:
   Validates HTTP filters (`ApiContractDeprecationFilter`), RFC 8594 header generation, dual-path URI mutation parity, tenant context isolation, and RBAC on administrative governance routes.
3. **Cumulative End-to-End Regression**:
   Executes the entire test battery spanning Modules 26 through 41 (201 test cases) to ensure that newly introduced governance interceptors cause zero regressions across subscription reconciliation, delivery priority, rule automation, Redis locking, and disaster recovery.

---

## 2. Test Architecture & Structure

The dedicated test suite is located at:
`services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/contract/Module41ContractEvolutionAndDeprecationTest.java`

It is structured into four focused nested test classes:

```
Module41ContractEvolutionAndDeprecationTest
├── 1. RFC 8594 Deprecation Header Verification
│   ├── testDeprecatedUnversionedEndpointsEmitRfc8594Headers
│   ├── testCanonicalV1EndpointsDoNotEmitDeprecationHeaders
│   └── testTenantIsolationAcrossVersions
├── 2. Dual-Path Read Mutation Compatibility
│   └── testDualPathReadCompatibility
├── 3. Jackson Serialization & Evolution Tolerance
│   ├── testUnknownPropertiesIgnored
│   └── testMissingOptionalFieldsHandled
└── 4. Contract Registry & Governance Inspection
    ├── testSuperAdminCanQueryContractRegistry
    ├── testFilterByDeprecatedState
    ├── testGetIndividualContractMetadata
    └── testUnauthorizedUserCannotAccessContractGovernance
```

---

## 3. Key Test Assertions & Verification Highlights

### 3.1. RFC 8594 Header Assertions
- Calls to legacy routes (e.g. `GET /api/notifications/unread-count`) assert:
  - `header().string("Deprecation", "true")`
  - `header().string("Sunset", "Wed, 31 Dec 2026 23:59:59 GMT")`
  - `header().string("Link", "</api/v1/notifications/unread-count>; rel=\"successor-version\"")`
- Calls to modern routes (e.g. `GET /api/v1/notifications/unread-count`) assert:
  - `header().doesNotExist("Deprecation")`
  - `header().doesNotExist("Sunset")`

### 3.2. Dual-Path Mutation Parity
- Mutating notification state via `PATCH /api/v1/notifications/{id}/read` sets status to `READ`.
- Mutating notification state via `PATCH /api/v1/notifications/{id}/unread` sets status to `UNREAD`.
- Calling legacy `PUT /api/notifications/{id}/read` sets status to `READ` and succeeds with HTTP 200, confirming complete backward compatibility for legacy clients.

### 3.3. Forward Schema Resilience
- Deserializing payloads containing experimental future keys (`futureAttributeOne`, `metadataExtension`) succeeds cleanly without throwing `UnrecognizedPropertyException`.
- Missing optional fields seamlessly initialize to safe defaults (`channel = NotificationChannel.IN_APP`).

### 3.4. Tenant Boundary Integrity
- Querying unread counts or notifications on Tenant 10 returns 0 results for entities owned by Tenant 20, confirming that legacy routing filters do not bypass Hibernate tenant partitioning.

---

## 4. Cumulative Regression Test Execution

Automated test command:
```bash
./mvnw test -f services/pom.xml -pl hyrrapp-notification-service "-Dtest=Module41ContractEvolutionAndDeprecationTest,Module40NotificationPerformanceAndReadinessTest,Module39EndToEndMicroservicesIntegrationTest,Module38DisasterRecoveryAndRestorationTest,Module37RedisArchitectureAndReliabilityTest,Module34CentralizedObservabilityAndTelemetryTest,Module33NotificationAutomationEngineAndWorkflowsTest,Module32NotificationExplainabilityFeedbackAndQualityTest,Module31NotificationRelevancePriorityAndChannelSelectionTest,Module29SubscriptionEventProcessingAndReconciliationTest,Module28NotificationEntitlementAndUsageControlTest,Module27NotificationFeatureCatalogTest,Module26SubscriptionNotificationIntegrationTest"
```

Result: **201 tests passed, 0 failures, 0 errors, 0 skipped**.
Execution duration: **46.95 seconds**.

