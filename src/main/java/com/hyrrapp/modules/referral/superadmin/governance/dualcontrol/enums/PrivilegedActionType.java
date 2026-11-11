package com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Authoritative catalogue of sensitive privileged administrative actions protected by dual-control approval (Module 90).
 */
@Getter
@RequiredArgsConstructor
public enum PrivilegedActionType {

    PUBLISH_GLOBAL_POLICY(
            "POLICY_GOVERNANCE",
            "Publish Global Referral Policy",
            "Publishes and activates a global referral policy version, impacting reward calculations platform-wide.",
            PrivilegedActionScope.GLOBAL,
            "ROLE_SUPER_ADMIN"
    ),
    RETIRE_GLOBAL_POLICY(
            "POLICY_GOVERNANCE",
            "Retire Global Referral Policy",
            "Deprecates and sunsets a global referral policy version from active use.",
            PrivilegedActionScope.GLOBAL,
            "ROLE_SUPER_ADMIN"
    ),
    ACTIVATE_EMERGENCY_CONTROL(
            "EMERGENCY_KILLSWITCH",
            "Activate Emergency Kill-Switch / Suspension",
            "Immediately halts credit issuance, referral pipeline submissions, or company bounty funding.",
            PrivilegedActionScope.GLOBAL,
            "ROLE_SUPER_ADMIN"
    ),
    DEACTIVATE_EMERGENCY_CONTROL(
            "EMERGENCY_KILLSWITCH",
            "Deactivate Emergency Control / Lift Suspension",
            "Re-enables halted referral flows or credit issuance.",
            PrivilegedActionScope.GLOBAL,
            "ROLE_SUPER_ADMIN"
    ),
    AUTHORIZE_CREDIT_ADJUSTMENT(
            "FINANCIAL_ADJUSTMENT",
            "Authorize Hirr Credits Financial Adjustment",
            "Authorizes credit debit or credit grant resulting from resolved dispute.",
            PrivilegedActionScope.TENANT,
            "ROLE_SUPER_ADMIN"
    ),
    EXECUTE_CREDIT_ADJUSTMENT(
            "FINANCIAL_ADJUSTMENT",
            "Execute Hirr Credits Adjustment on Ledger",
            "Executes corrective financial transaction against the immutable Hirr Credits ledger.",
            PrivilegedActionScope.TENANT,
            "ROLE_SUPER_ADMIN"
    ),
    GLOBAL_GOVERNANCE_CONFIG_CHANGE(
            "SECURITY_GOVERNANCE",
            "Change Global Governance Configuration",
            "Modifies privileged action dual-control policies or threshold limits.",
            PrivilegedActionScope.GLOBAL,
            "ROLE_SUPER_ADMIN"
    );

    private final String actionCategory;
    private final String displayName;
    private final String description;
    private final PrivilegedActionScope defaultScope;
    private final String minimumRequiredAuthority;
}

