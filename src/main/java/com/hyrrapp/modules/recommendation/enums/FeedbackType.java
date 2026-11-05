package com.hyrrapp.modules.recommendation.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;

/**
 * Types of explicit and implicit feedback signals emitted by users on recommendations.
 */
@Getter
public enum FeedbackType {

    RELEVANT(
            "Relevant",
            "Positive feedback indicating high affinity and usefulness.",
            true, false
    ),
    NOT_RELEVANT(
            "Not Relevant",
            "Mismatched skills, experience level, or domain interest.",
            false, true
    ),
    NOT_INTERESTED(
            "Not Interested",
            "Explicit disinterest in the specific company, role, or user.",
            false, true
    ),
    DISMISS(
            "Dismiss",
            "Remove card from immediate feed view without necessarily applying a strong negative penalty.",
            false, true
    ),
    SAVE(
            "Saved",
            "Candidate or job bookmarked for future review.",
            true, false
    ),
    APPLIED(
            "Applied",
            "User initiated or completed an application for the recommended job.",
            true, false
    ),
    ALREADY_KNOWN(
            "Already Known",
            "User is already familiar with or in contact with this profile/company.",
            false, false
    ),
    INAPPROPRIATE(
            "Inappropriate",
            "Content flagged for policy, spam, or inaccurate information.",
            false, true
    ),
    ALREADY_APPLIED(
            "Already Applied",
            "User has already applied for this role outside or through another channel.",
            false, true
    ),
    WRONG_SKILLS(
            "Wrong Skills",
            "Recommendation requires skills the user does not possess or want to use.",
            false, true
    ),
    WRONG_EXPERIENCE_LEVEL(
            "Wrong Experience Level",
            "Recommendation is under- or over-qualified for user's career stage.",
            false, true
    ),
    WRONG_LOCATION(
            "Wrong Location",
            "Recommendation location does not match user's geographic preferences.",
            false, true
    ),
    DUPLICATE_RECOMMENDATION(
            "Duplicate Recommendation",
            "User has already seen or received this recommendation repeatedly.",
            false, true
    ),
    LOW_QUALITY(
            "Low Quality",
            "Incomplete description, poor pay disclosure, or low-quality posting.",
            false, true
    ),
    HIDE_RECOMMENDATION(
            "Hide Recommendation",
            "Suppress this specific recommendation from immediate view.",
            false, true
    ),
    POSITIVE_FEEDBACK(
            "Positive Feedback",
            "Explicit high-affinity endorsement of recommendation quality.",
            true, false
    ),
    HELPFUL(
            "Helpful",
            "Recommendation was helpful and actionable.",
            true, false
    ),
    NOT_HELPFUL(
            "Not Helpful",
            "Recommendation was unneeded, unhelpful, or ineffective.",
            false, true
    ),
    INCORRECT_DATA(
            "Incorrect Data",
            "Recommendation was based on outdated or incorrect candidate/job data.",
            false, true
    ),
    OUTCOME_ACTIONED(
            "Outcome Actioned",
            "User explicitly completed the recommended next step or action.",
            true, false
    ),
    OTHER(
            "Other",
            "User-specified feedback reason.",
            false, false
    );

    private final String displayName;
    private final String description;
    private final boolean positiveSignal;
    private final boolean suppressTarget;

    FeedbackType(String displayName, String description, boolean positiveSignal, boolean suppressTarget) {
        this.displayName = displayName;
        this.description = description;
        this.positiveSignal = positiveSignal;
        this.suppressTarget = suppressTarget;
    }

    @JsonCreator
    public static FeedbackType fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String clean = value.trim().toUpperCase().replace("-", "_").replace(" ", "_");
        for (FeedbackType type : FeedbackType.values()) {
            if (type.name().equalsIgnoreCase(clean) || type.displayName.equalsIgnoreCase(value.trim())) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown feedback type: " + value + 
                ". Permitted values: " + Arrays.toString(FeedbackType.values()));
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
