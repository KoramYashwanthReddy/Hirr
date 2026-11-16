# REJECT permission evidence in company

- src/main/java/com/hyrrapp/modules/company/controller/AdminVerificationCenterController.java:L74 @PreAuthorize("@verificationSecurity.canMakeDecision(#caseId, 'REJECT')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
