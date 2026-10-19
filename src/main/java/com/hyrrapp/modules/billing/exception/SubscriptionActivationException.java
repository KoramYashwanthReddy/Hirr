package com.hyrrapp.modules.billing.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@Getter
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class SubscriptionActivationException extends RuntimeException {

    private final String reasonCode;

    public SubscriptionActivationException(String reasonCode, String message) {
        super(message);
        this.reasonCode = reasonCode;
    }

    public SubscriptionActivationException(String reasonCode, String message, Throwable cause) {
        super(message, cause);
        this.reasonCode = reasonCode;
    }
}
