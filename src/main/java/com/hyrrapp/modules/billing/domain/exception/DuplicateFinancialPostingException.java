package com.hyrrapp.modules.billing.domain.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class DuplicateFinancialPostingException extends RuntimeException {
    public DuplicateFinancialPostingException(String message) {
        super(message);
    }
}
