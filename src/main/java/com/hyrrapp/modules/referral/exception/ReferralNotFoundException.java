package com.hyrrapp.modules.referral.exception;

import com.hyrrapp.modules.referral.model.ReferralErrorCode;
import org.springframework.http.HttpStatus;

/**
 * Thrown when a requested referral resource (policy, campaign, link, submission, reward eligibility)
 * cannot be found.
 */
public class ReferralNotFoundException extends ReferralDomainException {

    public ReferralNotFoundException(String message) {
        super(null, ReferralErrorCode.REFERRAL_RESOURCE_NOT_FOUND.name(), message, HttpStatus.NOT_FOUND);
    }

    public ReferralNotFoundException(String resourceType, Object identifier) {
        super(null, ReferralErrorCode.REFERRAL_RESOURCE_NOT_FOUND.name(),
                String.format("%s not found with identifier: %s", resourceType, identifier),
                HttpStatus.NOT_FOUND);
    }

    public ReferralNotFoundException(String errorCode, String message) {
        super(null, errorCode, message, HttpStatus.NOT_FOUND);
    }
}

