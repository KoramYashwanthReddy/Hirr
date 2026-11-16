# PRIVILEGED_GOVERNANCE_READ permission evidence in referral

- src/main/java/com/hyrrapp/modules/referral/superadmin/governance/dualcontrol/controller/SuperAdminDualControlApprovalController.java:L33 @PreAuthorize("hasRole('SUPER_ADMIN') or hasAuthority('REFERRAL_SYSTEM_ADMIN') or hasAuthority('PRIVILEGED_GOVERNANCE_READ')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
