package com.hyrrapp.modules.anomaly.model;

/**
 * Observed technical context classification.
 * Strictly describes the technical context, NOT a definitive assertion of user identity.
 */
public enum ContextClassification {
    KNOWN_CONTEXT,
    NEW_CONTEXT,
    CHANGED_CONTEXT,
    SHARED_CONTEXT,
    INSUFFICIENT_DATA
}

