# HIRING_MANAGER permission evidence in hiringmanager

- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L46 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'HIRING_MANAGER')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
