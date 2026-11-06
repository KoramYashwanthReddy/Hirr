package com.hyrrapp.modules.resumeintelligence.qualifications.enums;

public enum LanguageProficiency {
    NATIVE("Native / Bilingual", "Native or mother-tongue proficiency"),
    FLUENT("Fluent", "Fluent written and verbal communication"),
    PROFESSIONAL_WORKING("Professional Working", "Able to communicate fluently in a professional work environment"),
    INTERMEDIATE("Intermediate / Conversational", "Conversational competence in day-to-day scenarios"),
    ELEMENTARY("Elementary / Basic", "Basic or beginner comprehension"),
    UNSPECIFIED("Unspecified", "Proficiency level not explicitly stated in source");

    private final String displayName;
    private final String description;

    LanguageProficiency(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }
}

