# COMPANY_ADMIN — fraudgovernance

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/fraudgovernance/controller/FraudRuleGovernanceController.java:L23 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN')")
