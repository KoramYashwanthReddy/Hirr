# user business rule evidence

Role source lines:

- src/main/java/com/hyrrapp/modules/user/controller/AdminProfileGovernanceController.java:L21 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/AdminProfileGovernanceController.java:L21 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/AdminUserController.java:L84 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/AdminUserController.java:L179 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/AdminUserController.java:L241 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L112 @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'HIRING_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L112 @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'HIRING_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L112 @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'HIRING_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L112 @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'HIRING_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L112 @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'HIRING_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L112 @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'HIRING_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L130 @PreAuthorize("hasAnyRole('COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L130 @PreAuthorize("hasAnyRole('COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L130 @PreAuthorize("hasAnyRole('COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L130 @PreAuthorize("hasAnyRole('COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L142 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L142 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfilePrivacyController.java:L45 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/ProfilePrivacyController.java:L45 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/UserJobController.java:L153 @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/UserJobController.java:L153 @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/UserJobController.java:L153 @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/UserJobController.java:L153 @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/UserJobController.java:L153 @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/user/controller/UserJobController.java:L153 @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")

Enum/status types:

- src/main/java/com/hyrrapp/modules/user/entity/ConsentStatus.java
- src/main/java/com/hyrrapp/modules/user/entity/ConsentType.java
- src/main/java/com/hyrrapp/modules/user/entity/CorrectionRequestStatus.java
- src/main/java/com/hyrrapp/modules/user/entity/DataExportStatus.java
- src/main/java/com/hyrrapp/modules/user/entity/DeletionRequestStatus.java
- src/main/java/com/hyrrapp/modules/user/entity/OnboardingStatus.java
- src/main/java/com/hyrrapp/modules/user/entity/UserProfileRecommendationState.java
- src/main/java/com/hyrrapp/modules/user/entity/UserStatus.java

Transitions require method-level verification.
