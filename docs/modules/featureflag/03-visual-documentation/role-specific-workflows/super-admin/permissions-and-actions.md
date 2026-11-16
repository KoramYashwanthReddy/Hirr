# SUPER_ADMIN permission evidence in featureflag

- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminCompanyOverrideController.java:L27 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminEnvironmentController.java:L28 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAnalyticsController.java:L19 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAuditController.java:L25 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureDependencyController.java:L26 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureEvaluationController.java:L17 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureFlagController.java:L23 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureScheduleController.java:L27 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminRolloutController.java:L26 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminTargetingRuleController.java:L29 @PreAuthorize("hasRole('SUPER_ADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
