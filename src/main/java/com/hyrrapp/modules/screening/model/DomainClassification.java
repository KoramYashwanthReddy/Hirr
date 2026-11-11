package com.hyrrapp.modules.screening.model;

/**
 * Classification of an email domain based on approved intelligence sources (Module 22).
 */
public enum DomainClassification {
    KNOWN_DISPOSABLE,
    KNOWN_RELAY,
    UNKNOWN,
    NOT_LISTED
}

