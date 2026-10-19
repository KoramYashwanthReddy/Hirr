package com.hyrrapp.modules.billing.domain.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class UnsupportedTaxJurisdictionException extends RuntimeException {
    public UnsupportedTaxJurisdictionException(String message) {
        super(message);
    }
}
