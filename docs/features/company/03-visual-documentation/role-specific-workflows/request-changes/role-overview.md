# REQUEST_CHANGES — company

Status IMPLEMENTED_UNVERIFIED. Absent from global Role enum; mapping UNKNOWN.

Evidence:

- src/main/java/com/hyrrapp/modules/company/controller/AdminVerificationCenterController.java:L64 @PreAuthorize("@verificationSecurity.canMakeDecision(#caseId, 'REQUEST_CHANGES')")
