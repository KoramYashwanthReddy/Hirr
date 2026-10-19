package com.hyrrapp.modules.billing.domain.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class TaxConfigurationException extends RuntimeException {
    public TaxConfigurationException(String message) {
        super(message);
    }
}
