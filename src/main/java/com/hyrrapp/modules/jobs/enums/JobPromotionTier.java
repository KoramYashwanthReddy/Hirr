package com.hyrrapp.modules.jobs.enums;

import lombok.Getter;

/**
 * Supported Promotion and Visibility Tiers for job postings (Module 18).
 */
@Getter
public enum JobPromotionTier {
    FEATURED("Featured Listing", "Enhanced presentation in discovery surfaces and priority search placement"),
    URGENT_HIRING("Urgent Hiring", "High-visibility badge signaling expedited hiring process"),
    HIGHLIGHTED("Highlighted Post", "Distinctive visual styling and border accentuation");

    private final String displayName;
    private final String description;

    JobPromotionTier(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public static JobPromotionTier fromStringOrDefault(String value) {
        if (value == null || value.isBlank()) {
            return FEATURED;
        }
        for (JobPromotionTier tier : values()) {
            if (tier.name().equalsIgnoreCase(value.trim()) || tier.displayName.equalsIgnoreCase(value.trim())) {
                return tier;
            }
        }
        return FEATURED;
    }
}
