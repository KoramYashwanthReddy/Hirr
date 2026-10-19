package com.hyrrapp.modules.calendar.util;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.calendar.entity.MeetingProvider;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.regex.Pattern;

public final class MeetingUrlValidator {

    private static final int MAX_URL_LENGTH = 1000;
    private static final Pattern UNSAFE_PATTERN = Pattern.compile("(?i)(<script|javascript:|data:|vbscript:|file:|[\"'>\n\r])");

    private MeetingUrlValidator() {
    }

    /**
     * Validates and normalizes a meeting link.
     * Must be a valid HTTPS URL, at most 1000 characters, without unsafe schemes or scripts.
     *
     * @param url the candidate URL string
     * @return the trimmed, validated URL
     */
    public static String validateAndNormalize(String url) {
        if (url == null || url.trim().isBlank()) {
            return null;
        }

        String trimmed = url.trim();

        if (trimmed.length() > MAX_URL_LENGTH) {
            throw new BadRequestException("Meeting link exceeds maximum length of " + MAX_URL_LENGTH + " characters");
        }

        if (UNSAFE_PATTERN.matcher(trimmed).find()) {
            throw new BadRequestException("Meeting link contains unsafe scheme or characters");
        }

        try {
            URI uri = new URI(trimmed);
            String scheme = uri.getScheme();
            if (scheme == null || !scheme.equalsIgnoreCase("https")) {
                throw new BadRequestException("Meeting link must use the secure https:// scheme");
            }

            String host = uri.getHost();
            if (host == null || host.isBlank()) {
                throw new BadRequestException("Meeting link must have a valid host name");
            }

            return trimmed;
        } catch (URISyntaxException e) {
            throw new BadRequestException("Invalid meeting link format: " + e.getMessage());
        }
    }

    /**
     * Inspects a validated URL to detect the associated meeting provider if known.
     */
    public static MeetingProvider detectProvider(String url) {
        if (url == null || url.isBlank()) {
            return MeetingProvider.NONE;
        }

        String lower = url.toLowerCase(Locale.ROOT);
        if (lower.contains("meet.google.com")) {
            return MeetingProvider.GOOGLE_MEET;
        } else if (lower.contains("teams.microsoft.com") || lower.contains("teams.live.com")) {
            return MeetingProvider.MICROSOFT_TEAMS;
        } else if (lower.contains("zoom.us")) {
            return MeetingProvider.ZOOM;
        }
        return MeetingProvider.MANUAL;
    }
}
