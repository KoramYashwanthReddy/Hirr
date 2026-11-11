package com.hyrrapp.modules.referral.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;

/**
 * Supported multi-channel sharing distribution channels for HirrApp Module 15.
 */
@Getter
public enum SharingChannel {
    COPY_LINK("Direct link copy to clipboard"),
    NATIVE_SHARE("Device Web Share API sheet"),
    EMAIL("Email client handoff via mailto protocol"),
    WHATSAPP("WhatsApp messaging share handoff"),
    TELEGRAM("Telegram instant message share handoff"),
    LINKEDIN("LinkedIn professional network post handoff"),
    GENERIC("Generic cross-platform fallback share");

    private final String description;

    SharingChannel(String description) {
        this.description = description;
    }

    @JsonValue
    public String toValue() {
        return name();
    }

    @JsonCreator
    public static SharingChannel fromValue(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String normalized = value.trim().toUpperCase();
        return Arrays.stream(values())
                .filter(v -> v.name().equalsIgnoreCase(normalized))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown SharingChannel: " + value));
    }
}

