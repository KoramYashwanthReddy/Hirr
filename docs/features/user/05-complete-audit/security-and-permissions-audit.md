# user security audit

- src/main/java/com/hyrrapp/modules/user/controller/AdminProfileGovernanceController.java:L21 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/AdminProfileGovernanceController.java:L21 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/AdminUserController.java:L84 SUPER_ADMIN @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/AdminUserController.java:L179 SUPER_ADMIN @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/AdminUserController.java:L241 SUPER_ADMIN @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L112 RECRUITER @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'HIRING_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L112 COMPANY_ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'HIRING_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L112 COMPANY_OWNER @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'HIRING_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L112 HIRING_MANAGER @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'HIRING_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L112 ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'HIRING_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L112 SUPER_ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'HIRING_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L130 COMPANY_OWNER @PreAuthorize("hasAnyRole('COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L130 COMPANY_ADMIN @PreAuthorize("hasAnyRole('COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L130 ADMIN @PreAuthorize("hasAnyRole('COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L130 SUPER_ADMIN @PreAuthorize("hasAnyRole('COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L142 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L142 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfilePrivacyController.java:L45 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfilePrivacyController.java:L45 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/UserJobController.java:L153 RECRUITER @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/UserJobController.java:L153 HIRING_MANAGER @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/UserJobController.java:L153 COMPANY_OWNER @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/UserJobController.java:L153 COMPANY_ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/UserJobController.java:L153 ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/UserJobController.java:L153 SUPER_ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")

No unmapped literal found in scanned annotations.

Verify global security, tenant/resource ownership and denied behavior.
