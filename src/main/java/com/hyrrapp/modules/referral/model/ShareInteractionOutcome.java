package com.hyrrapp.modules.referral.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;

/**
 * Observable outcomes for multi-channel sharing interactions in HirrApp Module 15.
 * Strictly distinguishes observable user/client actions from verified downstream clicks/claims.
 */
@Getter
public enum ShareInteractionOutcome {
    COPIED("Link or message successfully copied to clipboard"),
    NATIVE_SHARED("Native device share sheet completed sharing interaction"),
    HANDOFF_INITIATED("External provider application or URL successfully launched"),
    CANCELLED("User dismissed or cancelled the share dialog"),
    FAILED("Client-side sharing action or clipboard access failed");

    private final String description;

    ShareInteractionOutcome(String description) {
        this.description = description;
    }

    @JsonValue
    public String toValue() {
        return name();
    }

    @JsonCreator
    public static ShareInteractionOutcome fromValue(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String normalized = value.trim().toUpperCase();
        return Arrays.stream(values())
                .filter(v -> v.name().equalsIgnoreCase(normalized))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown ShareInteractionOutcome: " + value));
    }
}

