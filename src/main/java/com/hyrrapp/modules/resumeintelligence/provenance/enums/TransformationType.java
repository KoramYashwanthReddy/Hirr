package com.hyrrapp.modules.resumeintelligence.provenance.enums;

/**
 * Type of transformation applied to an extracted value.
 */
public enum TransformationType {
    EXACT_EXTRACTION,
    TEXT_NORMALIZATION,
    DATE_NORMALIZATION,
    SKILL_ALIAS_CANONICALIZATION,
    DERIVED_CALCULATION,
    VALIDATION_AUGMENTATION,
    NONE
}

