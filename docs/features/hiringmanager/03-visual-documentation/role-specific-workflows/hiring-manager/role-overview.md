# HIRING_MANAGER — hiringmanager

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L46 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'HIRING_MANAGER')")
