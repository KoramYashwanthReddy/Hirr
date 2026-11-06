package com.hyrrapp.modules.resumeintelligence.layout.enums;

/**
 * Layout compatibility and adaptation status for resume text processing.
 */
public enum LayoutCompatibilityStatus {
    /**
     * Document layout is standard and directly compatible without structural realignment.
     */
    COMPATIBLE("Compatible", "Document layout is standard single-column and directly compatible"),

    /**
     * Document layout required deterministic adaptation (e.g. header/footer stripping, hard-wrap unwrapping).
     */
    COMPATIBLE_WITH_ADAPTATIONS("Compatible (Adapted)", "Layout successfully adapted through deterministic normalization"),

    /**
     * Multi-column layout was detected and successfully linearized into sequential reading order.
     */
    MULTI_COLUMN_ADAPTED("Multi-Column Linearized", "Multi-column layout successfully linearized into sequential reading blocks"),

    /**
     * Document appears to be a scanned image or contains non-extractable text requiring OCR.
     */
    REQUIRES_OCR("Requires OCR", "Document is scanned or image-based and requires optical character recognition"),

    /**
     * Extracted text is empty or falls below minimum character thresholds for meaningful parsing.
     */
    INSUFFICIENT_TEXT("Insufficient Text", "Document text is empty or too short for reliable parsing"),

    /**
     * Layout structure is heavily corrupted, overlapping, or unparseable.
     */
    UNSUPPORTED_LAYOUT("Unsupported Layout", "Complex or corrupted layout structure cannot be reliably parsed"),

    /**
     * Layout adaptation encountered an unexpected failure during processing.
     */
    FAILED("Adaptation Failed", "Layout adaptation encountered an unexpected internal error");

    private final String displayName;
    private final String description;

    LayoutCompatibilityStatus(String displayName, String description) {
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

