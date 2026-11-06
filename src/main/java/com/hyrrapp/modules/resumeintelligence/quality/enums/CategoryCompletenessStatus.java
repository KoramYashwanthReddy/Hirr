package com.hyrrapp.modules.resumeintelligence.quality.enums;

import lombok.Getter;

/**
 * Status of an individual category evaluated in a resume quality assessment.
 */
@Getter
public enum CategoryCompletenessStatus {
    COMPLETE("Complete"),
    PARTIALLY_COMPLETE("Partially Complete"),
    INCOMPLETE("Incomplete"),
    UNAVAILABLE("Unavailable"),
    NOT_EVALUATED("Not Evaluated");

    private final String displayName;

    CategoryCompletenessStatus(String displayName) {
        this.displayName = displayName;
    }
}

