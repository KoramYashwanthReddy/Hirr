# ADMIN — featureflag

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureFlagController.java:L23 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
