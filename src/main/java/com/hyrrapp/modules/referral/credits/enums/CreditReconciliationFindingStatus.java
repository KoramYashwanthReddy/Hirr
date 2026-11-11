package com.hyrrapp.modules.referral.credits.enums;

/**
 * Resolution status for a cross-system credit reconciliation finding (Module 70 Sections 10–11).
 */
public enum CreditReconciliationFindingStatus {
    OPEN,
    AUTO_REPAIRED,
    MANUAL_REVIEW_REQUIRED,
    MANUALLY_RESOLVED,
    DISMISSED_VALID_STATE
}

