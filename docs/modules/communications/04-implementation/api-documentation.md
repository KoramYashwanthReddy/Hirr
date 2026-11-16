# communications mapping source index

Mapping source lines 12, not unique endpoint count.

- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L19 — @RequestMapping({"/api/admin/communications", "/api/app/admin/communications"})
- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L25 — @GetMapping("/stats")
- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L31 — @GetMapping("/messages")
- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L40 — @GetMapping("/messages/{id}")
- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L46 — @PostMapping("/messages")
- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L52 — @PostMapping("/announcement")
- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L58 — @PatchMapping("/messages/{id}/read")
- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L66 — @DeleteMapping("/messages/{id}")
- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L72 — @PostMapping("/messages/bulk-read")
- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L78 — @PostMapping("/messages/bulk-delete")
- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L84 — @GetMapping("/settings")
- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L90 — @PutMapping("/settings")

DTO candidates:

- src/main/java/com/hyrrapp/modules/communications/dto/CommunicationsStatsResponse.java
- src/main/java/com/hyrrapp/modules/communications/dto/SendAnnouncementRequest.java
- src/main/java/com/hyrrapp/modules/communications/dto/SendMessageRequest.java
- src/main/java/com/hyrrapp/modules/communications/dto/UpdateNotificationSettingsRequest.java
