package com.hyrrapp.common.exception;

public class InterviewScheduleConflictException extends DuplicateResourceException {

    public InterviewScheduleConflictException(String message) {
        super(message);
    }
}
