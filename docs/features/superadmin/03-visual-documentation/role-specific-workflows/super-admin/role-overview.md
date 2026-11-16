# SUPER_ADMIN — superadmin

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiIntegrationsController.java:L18 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L47 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L71 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L85 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L99 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L106 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L120 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L147 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalPlatformGovernanceController.java:L32 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ControlledPlanPublishingController.java:L18 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L25 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminController.java:L32 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminController.java:L49 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminController.java:L63 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminController.java:L70 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminController.java:L81 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminController.java:L556 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminMigrationRecoveryController.java:L32 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminModerationController.java:L19 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminObservabilityAndResilienceController.java:L28 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminOutboxController.java:L34 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminRetentionAnalyticsController.java:L27 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminRevenueAnalyticsController.java:L25 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminSagaController.java:L26 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminSubscriptionOperationsController.java:L27 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
