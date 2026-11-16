# screening business rule evidence

Role source lines:

- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L144 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L144 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L158 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L158 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L169 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L169 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L181 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L181 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")

Enum/status types:

- src/main/java/com/hyrrapp/modules/screening/model/DomainIntelligenceSourceType.java
- src/main/java/com/hyrrapp/modules/screening/model/ScreeningStatus.java
- src/main/java/com/hyrrapp/modules/screening/model/ScreeningSubjectType.java

Transitions require method-level verification.
