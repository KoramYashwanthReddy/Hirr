# automation security audit

- src/main/java/com/hyrrapp/modules/automation/controller/AdminAutomationController.java:L33 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/automation/controller/AdminAutomationController.java:L33 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")

No unmapped literal found in scanned annotations.

Verify global security, tenant/resource ownership and denied behavior.
