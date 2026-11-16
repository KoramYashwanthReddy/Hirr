# PRIVILEGED_GOVERNANCE_READ — referral

Status IMPLEMENTED_UNVERIFIED. Absent from global Role enum; mapping UNKNOWN.

Evidence:

- src/main/java/com/hyrrapp/modules/referral/superadmin/governance/dualcontrol/controller/SuperAdminDualControlApprovalController.java:L33 @PreAuthorize("hasRole('SUPER_ADMIN') or hasAuthority('REFERRAL_SYSTEM_ADMIN') or hasAuthority('PRIVILEGED_GOVERNANCE_READ')")
