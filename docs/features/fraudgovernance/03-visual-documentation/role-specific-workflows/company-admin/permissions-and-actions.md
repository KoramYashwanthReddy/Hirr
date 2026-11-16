# COMPANY_ADMIN permission evidence in fraudgovernance

- src/main/java/com/hyrrapp/modules/fraudgovernance/controller/FraudRuleGovernanceController.java:L23 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
