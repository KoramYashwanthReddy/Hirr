# fraudgovernance business rule evidence

Role source lines:

- src/main/java/com/hyrrapp/modules/fraudgovernance/controller/FraudRuleGovernanceController.java:L23 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/fraudgovernance/controller/FraudRuleGovernanceController.java:L23 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/fraudgovernance/controller/FraudRuleGovernanceController.java:L23 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN')")

Enum/status types:

- src/main/java/com/hyrrapp/modules/fraudgovernance/model/ActivationType.java
- src/main/java/com/hyrrapp/modules/fraudgovernance/model/MonitoringEventType.java
- src/main/java/com/hyrrapp/modules/fraudgovernance/model/RuleStatus.java
- src/main/java/com/hyrrapp/modules/fraudgovernance/model/ValidationStatus.java
- src/main/java/com/hyrrapp/modules/fraudgovernance/model/ValidationType.java

Transitions require method-level verification.
