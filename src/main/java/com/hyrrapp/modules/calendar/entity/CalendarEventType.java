package com.hyrrapp.modules.calendar.entity;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum CalendarEventType {
    INTERVIEW,
    SCREENING,
    MEETING,
    REMINDER,
    FOLLOW_UP,
    TASK,
    BLOCK,
    SYSTEM,
    REVIEW,
    DEADLINE;

    @JsonCreator
    public static CalendarEventType fromString(String value) {
        if (value == null || value.isBlank()) {
            return MEETING;
        }
        for (CalendarEventType type : values()) {
            if (type.name().equalsIgnoreCase(value.trim())) {
                return type;
            }
        }
        String upper = value.trim().toUpperCase();
        if (upper.contains("REVIEW")) return REVIEW;
        if (upper.contains("DEADLINE")) return DEADLINE;
        return MEETING;
    }
}
