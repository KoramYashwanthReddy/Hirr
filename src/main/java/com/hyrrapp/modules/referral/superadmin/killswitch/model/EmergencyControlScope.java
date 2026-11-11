package com.hyrrapp.modules.referral.superadmin.killswitch.model;

public enum EmergencyControlScope {
    /**
     * Affects all tenants, companies, and campaigns across the platform.
     */
    GLOBAL,

    /**
     * Restricted to a specific designated campaign ID.
     */
    CAMPAIGN_SPECIFIC
}

