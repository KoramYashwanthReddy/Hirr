# USER permission evidence in recommendation

- src/main/java/com/hyrrapp/modules/recommendation/scheduler/controller/RecommendationSchedulerOperationsController.java:L45 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'USER')")
- src/main/java/com/hyrrapp/modules/recommendation/scheduler/controller/RecommendationSchedulerOperationsController.java:L58 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'USER')")
- src/main/java/com/hyrrapp/modules/recommendation/scheduler/controller/RecommendationSchedulerOperationsController.java:L107 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'USER')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
