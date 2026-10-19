package com.hyrrapp.common.exception;

import com.hyrrapp.modules.calendar.dto.ConflictCheckResultDto;
import lombok.Getter;

@Getter
public class CalendarScheduleConflictException extends DuplicateResourceException {

    private final ConflictCheckResultDto conflictResult;

    public CalendarScheduleConflictException(String message) {
        super(message);
        this.conflictResult = null;
    }

    public CalendarScheduleConflictException(String message, ConflictCheckResultDto conflictResult) {
        super(message);
        this.conflictResult = conflictResult;
    }
}
