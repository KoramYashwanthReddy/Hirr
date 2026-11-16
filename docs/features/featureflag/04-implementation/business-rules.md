# featureflag business rule evidence

Role source lines:

- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminCompanyOverrideController.java:L27 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminEnvironmentController.java:L28 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAnalyticsController.java:L19 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAuditController.java:L25 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureDependencyController.java:L26 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureEvaluationController.java:L17 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureFlagController.java:L23 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureFlagController.java:L23 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureScheduleController.java:L27 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminRolloutController.java:L26 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminTargetingRuleController.java:L29 @PreAuthorize("hasRole('SUPER_ADMIN')")

Enum/status types:

- src/main/java/com/hyrrapp/modules/featureflag/dto/AuditResourceType.java
- src/main/java/com/hyrrapp/modules/featureflag/entity/AuditActorType.java
- src/main/java/com/hyrrapp/modules/featureflag/entity/CompanyOverrideStatus.java
- src/main/java/com/hyrrapp/modules/featureflag/entity/CompanyOverrideType.java
- src/main/java/com/hyrrapp/modules/featureflag/entity/DependencyStatus.java
- src/main/java/com/hyrrapp/modules/featureflag/entity/EnvironmentStatus.java
- src/main/java/com/hyrrapp/modules/featureflag/entity/FeatureAuditEventType.java
- src/main/java/com/hyrrapp/modules/featureflag/entity/FeatureAuditResourceType.java
- src/main/java/com/hyrrapp/modules/featureflag/entity/FeatureFlagStatus.java
- src/main/java/com/hyrrapp/modules/featureflag/entity/IntegrityStatus.java
- src/main/java/com/hyrrapp/modules/featureflag/entity/RolloutStatus.java
- src/main/java/com/hyrrapp/modules/featureflag/entity/ScheduleOperationType.java
- src/main/java/com/hyrrapp/modules/featureflag/entity/ScheduleStatus.java
- src/main/java/com/hyrrapp/modules/featureflag/entity/TargetingRuleStatus.java
- src/main/java/com/hyrrapp/modules/featureflag/entity/TargetingSubjectType.java

Transitions require method-level verification.
