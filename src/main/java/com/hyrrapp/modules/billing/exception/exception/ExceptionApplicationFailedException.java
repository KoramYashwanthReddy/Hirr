package com.hyrrapp.modules.billing.exception.exception;

public class ExceptionApplicationFailedException extends RuntimeException {
    public ExceptionApplicationFailedException(String message) {
        super(message);
    }

    public ExceptionApplicationFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}
