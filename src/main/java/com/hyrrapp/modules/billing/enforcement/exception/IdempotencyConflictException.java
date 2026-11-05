package com.hyrrapp.modules.billing.enforcement.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@Getter
@ResponseStatus(HttpStatus.CONFLICT)
public class IdempotencyConflictException extends RuntimeException {

    private final String idempotencyKey;
    private final String operation;

    public IdempotencyConflictException(String idempotencyKey, String operation, String message) {
        super(message);
        this.idempotencyKey = idempotencyKey;
        this.operation = operation;
    }
}

