package com.hyrrapp.common.exception;

public class IdempotencyConflictException extends AppException {

    public IdempotencyConflictException(String message) {
        super(message);
    }
}
