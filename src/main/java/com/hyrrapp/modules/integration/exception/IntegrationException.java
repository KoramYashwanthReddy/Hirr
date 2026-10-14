package com.hyrrapp.modules.integration.exception;

import com.hyrrapp.common.exception.BusinessException;
import lombok.Getter;

/**
 * Domain exception for Integration Platform failures, OAuth errors, and adapter anomalies.
 */
@Getter
public class IntegrationException extends BusinessException {

    private final String errorDetailsCode;

    public IntegrationException(String message) {
        super(message);
        this.errorDetailsCode = "INTEGRATION_ERROR";
    }

    public IntegrationException(String message, String errorDetailsCode) {
        super(message);
        this.errorDetailsCode = errorDetailsCode != null ? errorDetailsCode : "INTEGRATION_ERROR";
    }

    public IntegrationException(String message, Throwable cause) {
        super(message, cause);
        this.errorDetailsCode = "INTEGRATION_ERROR";
    }
}
