package com.hyrrapp.modules.referral.credits.enums;

/**
 * Identifies the controlled lifecycle origin that provisioned a Hirr Credits wallet (Module 60 Section 7).
 */
public enum WalletProvisioningSource {
    USER_REGISTRATION,
    COMPANY_VERIFICATION,
    PLATFORM_BOOTSTRAP,
    ADMIN_PROVISIONING,
    BACKFILL,
    REWARD_ISSUANCE,
    ON_DEMAND
}

