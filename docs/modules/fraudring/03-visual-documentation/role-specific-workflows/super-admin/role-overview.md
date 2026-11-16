# SUPER_ADMIN — fraudring

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L24 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
