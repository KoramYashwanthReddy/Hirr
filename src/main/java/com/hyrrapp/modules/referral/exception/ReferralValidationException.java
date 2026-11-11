package com.hyrrapp.modules.referral.exception;

import com.hyrrapp.modules.referral.model.ReferralErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.util.Collections;
import java.util.Map;

/**
 * Thrown when a referral request fails semantic or field-level validation at the API or service boundary.
 */
@Getter
public class ReferralValidationException extends ReferralDomainException {

    private final Map<String, String> fieldErrors;

    public ReferralValidationException(String message) {
        this(message, Collections.emptyMap());
    }

    public ReferralValidationException(String errorCode, String message) {
        super(null, errorCode, message, HttpStatus.BAD_REQUEST);
        this.fieldErrors = Collections.emptyMap();
    }

    public ReferralValidationException(String message, Map<String, String> fieldErrors) {
        super(null, ReferralErrorCode.REFERRAL_VALIDATION_FAILED.name(), message, HttpStatus.BAD_REQUEST);
        this.fieldErrors = fieldErrors != null ? fieldErrors : Collections.emptyMap();
    }

    public ReferralValidationException(String ruleId, String message, Map<String, String> fieldErrors) {
        super(ruleId, ReferralErrorCode.REFERRAL_VALIDATION_FAILED.name(), message, HttpStatus.BAD_REQUEST);
        this.fieldErrors = fieldErrors != null ? fieldErrors : Collections.emptyMap();
    }
}

