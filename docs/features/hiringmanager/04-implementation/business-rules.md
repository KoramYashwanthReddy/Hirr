# hiringmanager business rule evidence

Role source lines:

- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L46 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L46 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L46 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L46 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L46 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'HIRING_MANAGER')")

Enum/status types:

- src/main/java/com/hyrrapp/modules/hiringmanager/enums/ApprovalStageStatus.java
- src/main/java/com/hyrrapp/modules/hiringmanager/enums/RequisitionStatus.java

Transitions require method-level verification.
