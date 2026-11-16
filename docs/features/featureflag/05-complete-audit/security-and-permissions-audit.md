# featureflag security audit

- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminCompanyOverrideController.java:L27 SUPER_ADMIN @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminEnvironmentController.java:L28 SUPER_ADMIN @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAnalyticsController.java:L19 SUPER_ADMIN @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAuditController.java:L25 SUPER_ADMIN @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureDependencyController.java:L26 SUPER_ADMIN @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureEvaluationController.java:L17 SUPER_ADMIN @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureFlagController.java:L23 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureFlagController.java:L23 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureScheduleController.java:L27 SUPER_ADMIN @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminRolloutController.java:L26 SUPER_ADMIN @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminTargetingRuleController.java:L29 SUPER_ADMIN @PreAuthorize("hasRole('SUPER_ADMIN')")

No unmapped literal found in scanned annotations.

Verify global security, tenant/resource ownership and denied behavior.
