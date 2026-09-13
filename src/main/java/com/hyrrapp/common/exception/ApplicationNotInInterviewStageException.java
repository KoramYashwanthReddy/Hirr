package com.hyrrapp.common.exception;

public class ApplicationNotInInterviewStageException extends BadRequestException {

    public ApplicationNotInInterviewStageException(String message) {
        super(message);
    }
}
