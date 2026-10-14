package com.hyrrapp.modules.integration.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Functional categories for external integration providers.
 */
public enum IntegrationCategory {
    COMMUNICATIONS("Team Messaging & Notifications"),
    CALENDAR_CONFERENCING("Calendar & Video Conferencing"),
    RECRUITMENT_ATS("Applicant Tracking & Talent Systems"),
    AUTHENTICATION_SSO("Identity & Single Sign-On Providers"),
    AI_ANALYTICS("AI Screening & Analytics Services"),
    PAYMENTS_BILLING("Payments & Subscription Gateways"),
    PRODUCTIVITY_STORAGE("Productivity & Document Storage"),
    SYSTEM_INFRASTRUCTURE("Core Infrastructure & Messaging");

    private final String displayName;

    IntegrationCategory(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    @JsonCreator
    public static IntegrationCategory fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (IntegrationCategory cat : values()) {
            if (cat.name().equalsIgnoreCase(value.trim())) {
                return cat;
            }
        }
        throw new IllegalArgumentException("Unknown integration category: " + value);
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
