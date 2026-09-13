package com.hyrrapp.common.exception;

public class InvalidInterviewStatusTransitionException extends BadRequestException {

    public InvalidInterviewStatusTransitionException(String message) {
        super(message);
    }
}
