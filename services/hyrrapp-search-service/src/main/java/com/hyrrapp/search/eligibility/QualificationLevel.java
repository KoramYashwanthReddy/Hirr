package com.hyrrapp.search.eligibility;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Standard educational qualification tiers in ascending order of academic depth (Module 67).
 */
@Getter
@RequiredArgsConstructor
public enum QualificationLevel {
    NONE(0, "None / Not Specified"),
    OTHER(0, "Other Qualification"),
    HIGH_SCHOOL(1, "High School / Secondary"),
    DIPLOMA(2, "Vocational Diploma / Certificate"),
    ASSOCIATES(3, "Associate Degree"),
    BACHELORS(4, "Bachelor's Degree"),
    MASTERS(5, "Master's Degree"),
    DOCTORATE(6, "Doctorate / Ph.D.");

    private final int rank;
    private final String displayName;

    /**
     * Checks if this qualification level meets or exceeds the required level.
     */
    public boolean meetsOrExceeds(QualificationLevel required) {
        if (required == null || required == NONE || required == OTHER) {
            return true;
        }
        return this.rank >= required.rank;
    }
}

