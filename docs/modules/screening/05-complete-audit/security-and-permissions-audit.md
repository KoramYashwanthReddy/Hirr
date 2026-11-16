# screening security audit

- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L144 SUPER_ADMIN @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L144 ADMIN @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L158 SUPER_ADMIN @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L158 ADMIN @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L169 SUPER_ADMIN @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L169 ADMIN @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L181 SUPER_ADMIN @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L181 ADMIN @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")

No unmapped literal found in scanned annotations.

Verify global security, tenant/resource ownership and denied behavior.
