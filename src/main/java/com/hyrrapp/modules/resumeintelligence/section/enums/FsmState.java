package com.hyrrapp.modules.resumeintelligence.section.enums;

/**
 * Processing states of the Finite-State Machine during section recognition.
 */
public enum FsmState {
    /**
     * Initial state before reading any lines.
     */
    INITIAL,

    /**
     * Processing initial lines preceding the first recognized section heading.
     */
    PREAMBLE,

    /**
     * Actively accumulating content lines within an accepted section.
     */
    IN_SECTION,

    /**
     * Successfully reached end of document with all sections finalized.
     */
    COMPLETED,

    /**
     * Unrecoverable processing failure during section segmentation.
     */
    FAILED
}

