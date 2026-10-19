package com.hyrrapp.modules.billing.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@Getter
@ResponseStatus(HttpStatus.FORBIDDEN)
public class FeatureNotEntitledException extends RuntimeException {

    private final String featureCode;
    private final Long billingAccountId;

    public FeatureNotEntitledException(String featureCode, Long billingAccountId, String message) {
        super(message);
        this.featureCode = featureCode;
        this.billingAccountId = billingAccountId;
    }
}
