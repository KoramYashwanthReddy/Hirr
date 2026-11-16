# SUPER_ADMIN permission evidence in screening

- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L144 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L158 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L169 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L181 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
