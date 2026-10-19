package com.hyrrapp.modules.billing.domain.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class InvalidFinancialAdjustmentException extends RuntimeException {
    public InvalidFinancialAdjustmentException(String message) {
        super(message);
    }
}
