# Fraud governance backend

## Implementation inventory

The core package contains **39 Java source files**. This inventory is generated from the current source tree and should be refreshed when ownership changes.

### Controllers

- `FraudRuleGovernanceController.java`

### Service and use-case types

- `FraudRuleGovernanceService.java`

### Persistence types

- `FraudDetectionMonitoringEventEntity.java`
- `FraudDetectionMonitoringEventRepository.java`
- `FraudRuleActivationEntity.java`
- `FraudRuleActivationRepository.java`
- `FraudRuleApprovalEntity.java`
- `FraudRuleApprovalRepository.java`
- `FraudRuleDefinitionEntity.java`
- `FraudRuleDefinitionRepository.java`
- `FraudRuleValidationRunEntity.java`
- `FraudRuleValidationRunRepository.java`
- `FraudRuleVersionEntity.java`
- `FraudRuleVersionRepository.java`
- `FraudThresholdCalibrationEntity.java`
- `FraudThresholdCalibrationRepository.java`

## Tests

2 test source files were found under the matching core test package.

Keep domain rules in services/use cases, request validation in DTOs, and authorization/tenant predicates at the service and data access boundary. Avoid cross-domain repository writes that bypass the owning domain.

## Source of truth

Review src/main/java/com/hyrrapp/modules/fraudgovernance/ alongside src/test/java/, the active application configuration, and the applicable database migration. This inventory does not guarantee that every listed class is active at runtime.

## Request-to-data flow

```mermaid
sequenceDiagram
    actor Caller
    participant Entry as FraudRuleGovernanceController
    participant Guard as Validation and authorization
    participant UseCase as FraudRuleGovernanceServiceImpl
    participant Store as FraudDetectionMonitoringEventRepository
    participant DB as Database/read model
    participant Hook as Optional integration boundary

    Caller->>Entry: Send feature command or query
    Entry->>Guard: Validate input, identity, role, tenant, and state
    Guard-->>Entry: Allow or reject
    Entry->>UseCase: Invoke domain operation
    UseCase->>Store: Load state and enforce ownership/version rules
    Store->>DB: Read or persist the operation
    DB-->>Store: Persisted result
    Store-->>UseCase: Domain state
    opt Hook is configured for this workflow
      UseCase->>Hook: Publish/call with correlation and idempotency context
      Hook-->>UseCase: Accepted, rejected, or retryable result
    end
    UseCase-->>Entry: Result or domain error
    Entry-->>Caller: Stable response DTO/status
```

**Source path:** `src/main/java/com/hyrrapp/modules/fraudgovernance/`. Primary classes: `FraudRuleGovernanceController`, `FraudRuleGovernanceServiceImpl`, `FraudDetectionMonitoringEventRepository`, and `FraudDetectionMonitoringEvent`.

### Handoffs

  - No direct outbound HTTP, event-publisher, or provider adapter match was found in this package; check neighboring domains for indirect calls.

Confirm the concrete method, transaction boundary, repository predicate, and event/provider behavior before changing implementation. Read and write paths can have different controllers and authorization policies.

