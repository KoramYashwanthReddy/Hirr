package com.hyrrapp.modules.company.entity;

public enum DuplicateMatchConfidence {
    EXACT_IDENTIFIER_MATCH,
    EXACT_ACTIVE_CASE_MATCH,
    EXACT_DOCUMENT_MATCH,
    STRONG_MATCH,
    POSSIBLE_MATCH,
    NO_MATCH,
    MATCH_REQUIRES_REVIEW
}
