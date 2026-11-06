package com.hyrrapp.modules.resumeintelligence.section.enums;

/**
 * Overall status classification for resume section recognition.
 */
public enum RecognitionStatus {
    /**
     * All major resume sections were successfully recognized and segmented.
     */
    COMPLETED("Completed", "Resume sections successfully identified and segmented"),

    /**
     * Sections were recognized, but warnings were detected (e.g. repeated or missing essential sections).
     */
    COMPLETED_WITH_WARNINGS("Completed with Warnings", "Sections recognized with warnings (e.g. missing sections or repeated headings)"),

    /**
     * Input document contained empty, blank, or insufficient text for section parsing.
     */
    EMPTY_INPUT("Empty Input", "Document text was blank or too short to extract sections"),

    /**
     * Section recognition encountered an unrecoverable failure.
     */
    FAILED("Recognition Failed", "An internal error occurred during section segmentation");

    private final String displayName;
    private final String description;

    RecognitionStatus(String displayName, String description) {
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

