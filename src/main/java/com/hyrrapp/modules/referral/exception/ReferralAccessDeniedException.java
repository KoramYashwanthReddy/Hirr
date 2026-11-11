package com.hyrrapp.modules.referral.exception;

import com.hyrrapp.modules.referral.model.ReferralErrorCode;
import org.springframework.http.HttpStatus;

/**
 * Thrown when an authenticated user attempts to access or mutate referral data outside
 * their authorized company tenant or role entitlement.
 */
public class ReferralAccessDeniedException extends ReferralDomainException {

    public ReferralAccessDeniedException(String message) {
        super(null, ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(), message, HttpStatus.FORBIDDEN);
    }

    public ReferralAccessDeniedException(ReferralErrorCode code, String message) {
        super(null, code.name(), message, HttpStatus.FORBIDDEN);
    }

    public ReferralAccessDeniedException(String ruleId, ReferralErrorCode code, String message) {
        super(ruleId, code.name(), message, HttpStatus.FORBIDDEN);
    }

    public ReferralAccessDeniedException(String ruleId, String errorCode, String message) {
        super(ruleId, errorCode, message, HttpStatus.FORBIDDEN);
    }
}

