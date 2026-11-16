# REQUEST_CHANGES permission evidence in company

- src/main/java/com/hyrrapp/modules/company/controller/AdminVerificationCenterController.java:L64 @PreAuthorize("@verificationSecurity.canMakeDecision(#caseId, 'REQUEST_CHANGES')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
