package com.hyrrapp.modules.jobs.form.enums;

/**
 * Supported field types for recruitment application dynamic forms.
 */
public enum JobFormFieldType {
    SHORT_TEXT,
    LONG_TEXT,
    EMAIL,
    PHONE,
    NUMBER,
    SINGLE_CHOICE,
    MULTIPLE_CHOICE,
    DROPDOWN,
    BOOLEAN,
    DATE,
    URL,
    FILE_UPLOAD;

    /**
     * Checks if this field type requires pre-configured choice options.
     */
    public boolean requiresOptions() {
        return this == SINGLE_CHOICE || this == MULTIPLE_CHOICE || this == DROPDOWN;
    }
}
