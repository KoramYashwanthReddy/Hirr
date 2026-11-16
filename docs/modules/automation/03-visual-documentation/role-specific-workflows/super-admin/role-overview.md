# SUPER_ADMIN — automation

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/automation/controller/AdminAutomationController.java:L33 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
