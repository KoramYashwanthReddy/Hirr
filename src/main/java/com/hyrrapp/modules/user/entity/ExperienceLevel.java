package com.hyrrapp.modules.user.entity;

public enum ExperienceLevel {
    STUDENT("Student"),
    FRESHER("Fresher"),
    LESS_THAN_1_YEAR("Less than 1 year"),
    ONE_TO_THREE_YEARS("1–3 years"),
    THREE_TO_FIVE_YEARS("3–5 years"),
    FIVE_TO_TEN_YEARS("5–10 years"),
    TEN_PLUS_YEARS("10+ years");

    private final String label;

    ExperienceLevel(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static ExperienceLevel fromString(String val) {
        if (val == null || val.isBlank()) return FRESHER;
        String clean = val.trim().toUpperCase().replace(" ", "_").replace("-", "_").replace("–", "_").replace("+", "_PLUS");
        for (ExperienceLevel level : values()) {
            if (level.name().equalsIgnoreCase(clean)) {
                return level;
            }
        }
        if (clean.contains("STUDENT")) return STUDENT;
        if (clean.contains("FRESHER")) return FRESHER;
        if (clean.contains("LESS")) return LESS_THAN_1_YEAR;
        if (clean.contains("1_3") || clean.contains("1_TO_3")) return ONE_TO_THREE_YEARS;
        if (clean.contains("3_5") || clean.contains("3_TO_5")) return THREE_TO_FIVE_YEARS;
        if (clean.contains("5_10") || clean.contains("5_TO_10")) return FIVE_TO_TEN_YEARS;
        if (clean.contains("10")) return TEN_PLUS_YEARS;
        return FRESHER;
    }
}
