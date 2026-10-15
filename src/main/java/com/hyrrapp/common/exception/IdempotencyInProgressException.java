package com.hyrrapp.common.exception;

public class IdempotencyInProgressException extends AppException {

    public IdempotencyInProgressException(String message) {
        super(message);
    }
}
