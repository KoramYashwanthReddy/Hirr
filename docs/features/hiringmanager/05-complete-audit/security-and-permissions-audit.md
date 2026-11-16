# hiringmanager security audit

- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L46 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L46 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L46 COMPANY_OWNER @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L46 COMPANY_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L46 HIRING_MANAGER @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'HIRING_MANAGER')")

No unmapped literal found in scanned annotations.

Verify global security, tenant/resource ownership and denied behavior.
