package com.hyrrapp.modules.billing.risk;

public enum RiskCaseResolution {
    ALLOW_TRANSACTION,
    CONFIRM_FRAUD_BLOCK,
    RESTRICT_ACCOUNT,
    DISMISS_FALSE_POSITIVE,
    REQUIRES_FURTHER_INSPECTION
}
