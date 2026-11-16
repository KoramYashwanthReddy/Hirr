# SUPER_ADMIN permission evidence in automation

- src/main/java/com/hyrrapp/modules/automation/controller/AdminAutomationController.java:L33 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
