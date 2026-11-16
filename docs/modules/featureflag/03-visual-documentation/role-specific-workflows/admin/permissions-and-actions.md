# ADMIN permission evidence in featureflag

- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureFlagController.java:L23 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
