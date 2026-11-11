package com.hyrrapp.modules.referral.privacy.enums;

public enum ReferralRetentionAction {
    /**
     * Replaces direct identifiers (candidate name, email, phone, notes)
     * with pseudonymized/anonymized values while preserving relational and ledger integrity.
     */
    ANONYMIZE,

    /**
     * Permanently purges eligible non-financial files, temporary tokens, or secondary records.
     */
    PURGE,

    /**
     * Temporarily or permanently restricts data processing without deleting records.
     */
    RESTRICT
}

