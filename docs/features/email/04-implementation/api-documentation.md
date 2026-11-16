# email mapping source index

Mapping source lines 7, not unique endpoint count.

- src/main/java/com/hyrrapp/modules/email/controller/EmailController.java:L23 — @RequestMapping("/api/emails")
- src/main/java/com/hyrrapp/modules/email/controller/EmailController.java:L38 — @GetMapping
- src/main/java/com/hyrrapp/modules/email/controller/EmailController.java:L50 — @GetMapping("/status/{status}")
- src/main/java/com/hyrrapp/modules/email/controller/EmailController.java:L63 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/email/controller/EmailController.java:L72 — @PostMapping("/{id}/retry")
- src/main/java/com/hyrrapp/modules/email/controller/EmailTemplateAdminController.java:L17 — @RequestMapping({"/api/admin/email-templates", "/api/app/admin/email-templates"})
- src/main/java/com/hyrrapp/modules/email/controller/EmailTemplateAdminController.java:L23 — @GetMapping("/preview")

DTO candidates:

- src/main/java/com/hyrrapp/modules/email/dto/EmailResponse.java
- src/main/java/com/hyrrapp/modules/email/dto/SendEmailRequest.java
