package com.hyrrapp.modules.referral.exception;

import com.hyrrapp.modules.referral.model.ReferralErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Domain-level base exception representing a referral invariant, business rule,
 * or operational constraint violation in HirrApp (Module 02, Module 04).
 */
@Getter
public class ReferralDomainException extends RuntimeException {

    private final String ruleId;
    private final String errorCode;
    private final HttpStatus httpStatus;

    public ReferralDomainException(String message) {
        this(null, ReferralErrorCode.REFERRAL_POLICY_VIOLATION.name(), message, HttpStatus.BAD_REQUEST);
    }

    public ReferralDomainException(ReferralErrorCode code, String message) {
        this(null, code.name(), message, code.getHttpStatus());
    }

    public ReferralDomainException(String errorCode, String message) {
        this(null, errorCode, message, HttpStatus.BAD_REQUEST);
    }

    public ReferralDomainException(String ruleId, ReferralErrorCode code, String message) {
        this(ruleId, code.name(), message, code.getHttpStatus());
    }

    public ReferralDomainException(String ruleId, String errorCode, String message) {
        this(ruleId, errorCode, message, HttpStatus.BAD_REQUEST);
    }

    public ReferralDomainException(String ruleId, String errorCode, String message, HttpStatus httpStatus) {
        super(message);
        this.ruleId = ruleId;
        this.errorCode = errorCode != null ? errorCode : ReferralErrorCode.REFERRAL_POLICY_VIOLATION.name();
        this.httpStatus = httpStatus != null ? httpStatus : HttpStatus.BAD_REQUEST;
    }
}
