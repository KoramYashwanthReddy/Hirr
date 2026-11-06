package com.hyrrapp.modules.resumeintelligence.layout.enums;

/**
 * Structural block classifications identified during document linearization.
 */
public enum BlockType {
    /**
     * Repeated header banner, candidate contact banner, or running top header.
     */
    HEADER("Running Header"),

    /**
     * Running footer, page numbering, or timestamp footer.
     */
    FOOTER("Running Footer"),

    /**
     * Section title or heading line (e.g. WORK EXPERIENCE, EDUCATION).
     */
    HEADING("Section Heading"),

    /**
     * Standard narrative paragraph, profile summary, or job description.
     */
    PARAGRAPH("Paragraph"),

    /**
     * Bullet point, list entry, or enumerated achievement.
     */
    LIST_ITEM("List Item"),

    /**
     * Structured table row or grid line.
     */
    TABLE_ROW("Table Row"),

    /**
     * Linearized columnar block extracted from multi-column sections.
     */
    COLUMN_BLOCK("Column Block");

    private final String description;

    BlockType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}

