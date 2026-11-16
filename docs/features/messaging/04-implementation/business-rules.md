# messaging business rule evidence

Role source lines:

- src/main/java/com/hyrrapp/modules/messaging/reliability/controller/SuperAdminMessagingReliabilityController.java:L34 @PreAuthorize("hasRole('SUPER_ADMIN')")

Enum/status types:

- src/main/java/com/hyrrapp/modules/messaging/reliability/enums/DeadLetterStatus.java
- src/main/java/com/hyrrapp/modules/messaging/reliability/enums/InconsistencyType.java
- src/main/java/com/hyrrapp/modules/messaging/reliability/enums/ReconciliationStatus.java
- src/main/java/com/hyrrapp/modules/messaging/reliability/enums/RepairStatus.java

Transitions require method-level verification.
