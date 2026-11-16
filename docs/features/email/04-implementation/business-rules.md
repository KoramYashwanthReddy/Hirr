# email business rule evidence

Role source lines:

- src/main/java/com/hyrrapp/modules/email/controller/EmailTemplateAdminController.java:L24 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/email/controller/EmailTemplateAdminController.java:L24 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/email/controller/EmailTemplateAdminController.java:L24 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/email/controller/EmailTemplateAdminController.java:L24 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")

Enum/status types:

- src/main/java/com/hyrrapp/modules/email/entity/EmailStatus.java
- src/main/java/com/hyrrapp/modules/email/entity/EmailType.java

Transitions require method-level verification.
