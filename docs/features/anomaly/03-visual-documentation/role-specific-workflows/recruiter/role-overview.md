# RECRUITER — anomaly

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L64 @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L84 @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L129 @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L151 @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L193 @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
