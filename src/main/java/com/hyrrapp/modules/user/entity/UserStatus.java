package com.hyrrapp.modules.user.entity;

public enum UserStatus {
    STUDENT,
    FRESHER,
    WORKING_PROFESSIONAL,
    LOOKING_FOR_JOB,
    CAREER_SWITCHER;

    public static UserStatus fromString(String val) {
        if (val == null || val.isBlank()) return WORKING_PROFESSIONAL;
        String clean = val.trim().toUpperCase().replace(" ", "_").replace("-", "_");
        for (UserStatus s : values()) {
            if (s.name().equalsIgnoreCase(clean)) {
                return s;
            }
        }
        if (clean.contains("STUDENT")) return STUDENT;
        if (clean.contains("FRESHER")) return FRESHER;
        if (clean.contains("SWITCH")) return CAREER_SWITCHER;
        if (clean.contains("LOOKING")) return LOOKING_FOR_JOB;
        return WORKING_PROFESSIONAL;
    }
}
