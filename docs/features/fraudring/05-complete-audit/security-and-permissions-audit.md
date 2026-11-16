# fraudring security audit

- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L24 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L24 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")

No unmapped literal found in scanned annotations.

Verify global security, tenant/resource ownership and denied behavior.
