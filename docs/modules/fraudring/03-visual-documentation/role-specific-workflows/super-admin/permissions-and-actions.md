# SUPER_ADMIN permission evidence in fraudring

- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L24 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
