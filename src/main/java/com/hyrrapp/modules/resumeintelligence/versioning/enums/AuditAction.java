package com.hyrrapp.modules.resumeintelligence.versioning.enums;

/**
 * Audit actions for resume version lifecycle and governance.
 */
public enum AuditAction {
    VERSION_CREATED,
    REPLACEMENT_UPLOAD,
    DUPLICATE_DETECTED,
    EXTRACTION_ASSOCIATED,
    PARSING_ASSOCIATED,
    CURRENT_VERSION_CHANGED,
    VERSION_DEACTIVATED
}

