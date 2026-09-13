package com.hyrrapp.common.exception;

public class InvalidApplicationStatusTransitionException extends BadRequestException {

    public InvalidApplicationStatusTransitionException(String message) {
        super(message);
    }
}
