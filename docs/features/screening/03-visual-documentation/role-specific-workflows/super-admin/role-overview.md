# SUPER_ADMIN — screening

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L144 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L158 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L169 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L181 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
