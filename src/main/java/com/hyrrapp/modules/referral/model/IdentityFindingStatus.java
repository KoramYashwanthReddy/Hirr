package com.hyrrapp.modules.referral.model;

/**
 * Lifecycle status of an identity relationship finding.
 */
public enum IdentityFindingStatus {
    /**
     * Currently active finding governing the referral's identity profile.
     */
    ACTIVE,

    /**
     * Superseded by a subsequent re-evaluation with newer verified identity information.
     */
    SUPERSEDED,

    /**
     * Formally reviewed and dismissed by an authorized investigator or administrator.
     */
    DISMISSED
}

