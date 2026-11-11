package com.hyrrapp.modules.referral.exception;

import com.hyrrapp.modules.referral.model.ReferralErrorCode;
import org.springframework.http.HttpStatus;

/**
 * Thrown when a referral operation conflicts with existing referral records,
 * duplicate candidate submissions, or active cooling-off windows (REF-DOM-011, REF-DOM-012).
 */
public class ReferralConflictException extends ReferralDomainException {

    public ReferralConflictException(String message) {
        super(null, ReferralErrorCode.DUPLICATE_CANDIDATE_REFERRAL.name(), message, HttpStatus.CONFLICT);
    }

    public ReferralConflictException(ReferralErrorCode code, String message) {
        super(null, code.name(), message, HttpStatus.CONFLICT);
    }

    public ReferralConflictException(String ruleId, ReferralErrorCode code, String message) {
        super(ruleId, code.name(), message, HttpStatus.CONFLICT);
    }

    public ReferralConflictException(String ruleId, String errorCode, String message) {
        super(ruleId, errorCode, message, HttpStatus.CONFLICT);
    }
}

