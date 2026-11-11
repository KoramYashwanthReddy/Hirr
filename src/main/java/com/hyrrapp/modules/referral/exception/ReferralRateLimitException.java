package com.hyrrapp.modules.referral.exception;

import com.hyrrapp.modules.referral.model.ReferralErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Thrown when referral generation or submission rate limits have been exceeded.
 */
@Getter
public class ReferralRateLimitException extends ReferralDomainException {

    private final long retryAfterSeconds;

    public ReferralRateLimitException(String message) {
        this(message, 60);
    }

    public ReferralRateLimitException(String message, long retryAfterSeconds) {
        super(null, ReferralErrorCode.REFERRAL_RATE_LIMIT_EXCEEDED.name(), message, HttpStatus.TOO_MANY_REQUESTS);
        this.retryAfterSeconds = retryAfterSeconds;
    }
}

