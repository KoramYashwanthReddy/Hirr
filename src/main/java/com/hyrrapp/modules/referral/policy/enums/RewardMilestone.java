package com.hyrrapp.modules.referral.policy.enums;

public enum RewardMilestone {
    QUALIFIED_REFERRAL,
    APPLICATION_SUBMITTED,
    FIRST_INTERVIEW_COMPLETED,
    INTERVIEW_COMPLETED,
    OFFER_ACCEPTED,
    CANDIDATE_HIRED,
    RETENTION_PROBATION_COMPLETED;

    public static RewardMilestone fromString(String value) {
        if (value == null) return null;
        for (RewardMilestone milestone : values()) {
            if (milestone.name().equalsIgnoreCase(value.trim())) {
                return milestone;
            }
        }
        return null;
    }
}

