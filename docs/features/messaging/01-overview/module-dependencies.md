# messaging dependency evidence

Controllers:

- src/main/java/com/hyrrapp/modules/messaging/reliability/controller/SuperAdminMessagingReliabilityController.java

Services:

- src/main/java/com/hyrrapp/modules/messaging/reliability/service/ConsumerBackpressureService.java
- src/main/java/com/hyrrapp/modules/messaging/reliability/service/DeadLetterQueueService.java
- src/main/java/com/hyrrapp/modules/messaging/reliability/service/EventReconciliationService.java
- src/main/java/com/hyrrapp/modules/messaging/reliability/service/MessageReplayService.java
- src/main/java/com/hyrrapp/modules/messaging/reliability/service/MessagingReliabilityService.java

Runtime dependencies require configuration/call-path review.
