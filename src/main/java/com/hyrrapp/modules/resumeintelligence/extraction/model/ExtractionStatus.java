package com.hyrrapp.modules.resumeintelligence.extraction.model;

/**
 * Deterministic status classification for resume document text extraction.
 */
public enum ExtractionStatus {
    /** Document successfully extracted and normalized. */
    COMPLETED,

    /** Extracted with warnings (e.g. multi-column layout or excessive blank pages). */
    COMPLETED_WITH_WARNINGS,

    /** Document has insufficient extractable text (< minExtractableCharacters). */
    INSUFFICIENT_TEXT,

    /** Document appears to be a scanned image / photo and requires OCR processing. */
    REQUIRES_OCR,

    /** Document is password-protected or encrypted. */
    ENCRYPTED,

    /** Document structure is corrupted or unreadable. */
    CORRUPTED,

    /** Generic extraction failure (e.g. timeout or internal parser error). */
    FAILED,

    /** Rejected prior to extraction by security policy (quarantined, infected, or unverified). */
    SECURITY_REJECTED
}

