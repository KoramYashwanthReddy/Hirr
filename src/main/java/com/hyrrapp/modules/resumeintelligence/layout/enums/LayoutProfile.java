package com.hyrrapp.modules.resumeintelligence.layout.enums;

/**
 * Structural layout classifications detected during resume document layout analysis.
 */
public enum LayoutProfile {
    /**
     * Standard single-column sequential text flow from top to bottom.
     */
    SINGLE_COLUMN("Single Column", "Standard single-column sequential text flow"),

    /**
     * Two-column layout with a narrower left sidebar/rail (skills, contact, education)
     * and a wider right column (experience, projects, summary).
     */
    MULTI_COLUMN_LEFT_RAIL("Multi-Column (Left Rail)", "Two-column layout with narrow left sidebar and wide right content"),

    /**
     * Two-column layout with a wider left main column and a narrower right sidebar.
     */
    MULTI_COLUMN_RIGHT_RAIL("Multi-Column (Right Rail)", "Two-column layout with wide left content and narrow right sidebar"),

    /**
     * Multi-column layout with roughly equal-width column divisions.
     */
    MULTI_COLUMN_EQUAL("Multi-Column (Equal)", "Multi-column layout with balanced column widths"),

    /**
     * Table or grid-based layout utilizing cells/borders to align resume content.
     */
    TABLE_BASED_LAYOUT("Table-Based Layout", "Visual grid or table-cell based structured layout"),

    /**
     * Unstructured or raw text without distinct column or table boundaries.
     */
    RAW_TEXT("Raw Text", "Unstructured plain text without detected column or tabular boundaries");

    private final String displayName;
    private final String description;

    LayoutProfile(String displayName, String description) {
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

