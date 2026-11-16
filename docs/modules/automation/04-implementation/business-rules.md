# automation business rule evidence

Role source lines:

- src/main/java/com/hyrrapp/modules/automation/controller/AdminAutomationController.java:L33 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/automation/controller/AdminAutomationController.java:L33 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")

Enum/status types:

- src/main/java/com/hyrrapp/modules/automation/enums/ActionType.java
- src/main/java/com/hyrrapp/modules/automation/enums/EmergencyControlType.java
- src/main/java/com/hyrrapp/modules/automation/enums/EventType.java
- src/main/java/com/hyrrapp/modules/automation/enums/ExecutionStatus.java
- src/main/java/com/hyrrapp/modules/automation/enums/OutboxStatus.java
- src/main/java/com/hyrrapp/modules/automation/enums/WorkflowLifecycleStatus.java

Transitions require method-level verification.
