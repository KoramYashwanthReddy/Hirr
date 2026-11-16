# HIRING_MANAGER permission evidence in company

- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L32 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L49 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L56 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L150 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L161 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L208 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L216 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L225 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L127 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L249 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L279 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L294 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L305 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L538 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L549 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L574 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L587 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyTenantController.java:L36 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
