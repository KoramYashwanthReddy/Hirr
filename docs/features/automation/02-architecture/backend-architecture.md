# automation backend architecture

Controllers:

- src/main/java/com/hyrrapp/modules/automation/controller/AdminAutomationController.java
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java

Services:

- src/main/java/com/hyrrapp/modules/automation/service/AutomationAdminService.java
- src/main/java/com/hyrrapp/modules/automation/service/AutomationDeliveryClaimService.java
- src/main/java/com/hyrrapp/modules/automation/service/OutboxConsumerDeduplicationService.java
- src/main/java/com/hyrrapp/modules/automation/service/TransactionalOutboxService.java
- src/main/java/com/hyrrapp/modules/automation/service/WorkflowDryRunService.java
- src/main/java/com/hyrrapp/modules/automation/service/WorkflowEmergencyControlService.java
- src/main/java/com/hyrrapp/modules/automation/service/WorkflowService.java

Repositories:

- src/main/java/com/hyrrapp/modules/automation/repository/AutomationExecutionRepository.java
- src/main/java/com/hyrrapp/modules/automation/repository/AutomationRuleRepository.java
- src/main/java/com/hyrrapp/modules/automation/repository/ConsumerInboxRepository.java
- src/main/java/com/hyrrapp/modules/automation/repository/OutboxEventRepository.java
- src/main/java/com/hyrrapp/modules/automation/repository/WorkflowEmergencyAuditRepository.java
- src/main/java/com/hyrrapp/modules/automation/repository/WorkflowKillSwitchRepository.java

Names do not prove call relationships.
