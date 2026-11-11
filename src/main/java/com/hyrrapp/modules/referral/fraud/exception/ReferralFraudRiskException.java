package com.hyrrapp.modules.referral.fraud.exception;

import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import lombok.Getter;

/**
 * Thrown when an operation is blocked by referral fraud risk controls (Module 100).
 */
@Getter
public class ReferralFraudRiskException extends ReferralDomainException {

    private final String riskCategory;
    private final int riskScore;

    public ReferralFraudRiskException(String message) {
        super(message);
        this.riskCategory = "HIGH";
        this.riskScore = 80;
    }

    public ReferralFraudRiskException(String message, String riskCategory, int riskScore) {
        super(message);
        this.riskCategory = riskCategory;
        this.riskScore = riskScore;
    }
}

