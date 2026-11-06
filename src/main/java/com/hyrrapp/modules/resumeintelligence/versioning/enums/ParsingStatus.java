package com.hyrrapp.modules.resumeintelligence.versioning.enums;

/**
 * Parsing result status for downstream structured parsing (Modules 06–12).
 */
public enum ParsingStatus {
    PENDING,
    PARSED,
    PARTIAL,
    FAILED,
    UNSUPPORTED_LAYOUT
}

