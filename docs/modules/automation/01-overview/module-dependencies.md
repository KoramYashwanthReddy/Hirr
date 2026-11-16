# automation dependency evidence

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

Runtime dependencies require configuration/call-path review.
