# messaging backend source inventory

- src/main/java/com/hyrrapp/modules/messaging/reliability/controller/SuperAdminMessagingReliabilityController.java

Services:

- src/main/java/com/hyrrapp/modules/messaging/reliability/service/ConsumerBackpressureService.java
- src/main/java/com/hyrrapp/modules/messaging/reliability/service/DeadLetterQueueService.java
- src/main/java/com/hyrrapp/modules/messaging/reliability/service/EventReconciliationService.java
- src/main/java/com/hyrrapp/modules/messaging/reliability/service/MessageReplayService.java
- src/main/java/com/hyrrapp/modules/messaging/reliability/service/MessagingReliabilityService.java

Repositories:

- src/main/java/com/hyrrapp/modules/messaging/reliability/repository/DeadLetterMessageRepository.java
- src/main/java/com/hyrrapp/modules/messaging/reliability/repository/EventReconciliationItemRepository.java
- src/main/java/com/hyrrapp/modules/messaging/reliability/repository/EventReconciliationRunRepository.java

Entity=3, DTO=8. Behavior is not inferred from names.
