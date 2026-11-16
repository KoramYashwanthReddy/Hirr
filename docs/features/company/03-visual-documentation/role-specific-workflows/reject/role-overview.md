# REJECT — company

Status IMPLEMENTED_UNVERIFIED. Absent from global Role enum; mapping UNKNOWN.

Evidence:

- src/main/java/com/hyrrapp/modules/company/controller/AdminVerificationCenterController.java:L74 @PreAuthorize("@verificationSecurity.canMakeDecision(#caseId, 'REJECT')")
