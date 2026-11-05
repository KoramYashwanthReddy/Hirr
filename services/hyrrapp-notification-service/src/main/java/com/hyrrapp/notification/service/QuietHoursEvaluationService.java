package com.hyrrapp.notification.service;

import com.hyrrapp.notification.entity.NotificationPreference;
import com.hyrrapp.notification.entity.NotificationType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;

/**
 * Module 23: Quiet Hours and Timezone Evaluation Service.
 * Evaluates whether a recipient is currently within their configured quiet hours window,
 * using timezone-aware calculations and handling midnight-crossing and DST transitions.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuietHoursEvaluationService {

    private final NotificationConsentPolicyEvaluator consentPolicyEvaluator;

    public static final String DEFAULT_TIMEZONE = "UTC";
    public static final String DEFAULT_START = "22:00";
    public static final String DEFAULT_END = "08:00";

    /**
     * Validates whether a timezone identifier is a recognized IANA zone ID.
     */
    public boolean isValidTimezone(String timezone) {
        if (timezone == null || timezone.isBlank()) {
            return false;
        }
        try {
            ZoneId.of(timezone.trim());
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    /**
     * Validates whether a time string matches HH:mm (24-hour).
     */
    public boolean isValidTime(String time) {
        if (time == null || time.isBlank()) {
            return false;
        }
        try {
            LocalTime.parse(time.trim());
            return true;
        } catch (DateTimeParseException ex) {
            return false;
        }
    }

    /**
     * Resolves a ZoneId with safe fallback to UTC.
     */
    public ZoneId resolveZoneId(String timezone) {
        if (timezone == null || timezone.isBlank()) {
            return ZoneId.of(DEFAULT_TIMEZONE);
        }
        try {
            return ZoneId.of(timezone.trim());
        } catch (Exception ex) {
            log.warn("Invalid timezone '{}' specified; falling back to UTC", timezone);
            return ZoneId.of(DEFAULT_TIMEZONE);
        }
    }

    /**
     * Parses LocalTime with fallback to defaults.
     */
    public LocalTime parseTime(String timeStr, LocalTime fallback) {
        if (timeStr == null || timeStr.isBlank()) {
            return fallback;
        }
        try {
            return LocalTime.parse(timeStr.trim());
        } catch (DateTimeParseException ex) {
            log.warn("Failed to parse quiet-hour time '{}'; using fallback '{}'", timeStr, fallback);
            return fallback;
        }
    }

    /**
     * Checks if a notification type is exempt from quiet-hour deferrals.
     * Essential security and compliance notifications are never deferred.
     */
    public boolean isExemptFromQuietHours(NotificationType type) {
        if (type == null) {
            return false;
        }
        NotificationConsentPolicyEvaluator.CommunicationPurpose purpose = consentPolicyEvaluator.classifyPurpose(type);
        return purpose == NotificationConsentPolicyEvaluator.CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE;
    }

    /**
     * Determines whether the given instant falls within the user's quiet hours window.
     */
    public boolean isInQuietHours(NotificationPreference pref, Instant instant) {
        if (pref == null || !pref.isQuietHoursEnabled()) {
            return false;
        }

        ZoneId zoneId = resolveZoneId(pref.getTimezone());
        ZonedDateTime userZonedDateTime = (instant != null ? instant : Instant.now()).atZone(zoneId);
        LocalTime userLocalTime = userZonedDateTime.toLocalTime();

        LocalTime start = parseTime(pref.getQuietHoursStart(), LocalTime.of(22, 0));
        LocalTime end = parseTime(pref.getQuietHoursEnd(), LocalTime.of(8, 0));

        // When start and end are identical, the quiet hours duration is considered zero
        if (start.equals(end)) {
            return false;
        }

        // Case A: Window crosses midnight (e.g. 22:00 to 08:00)
        if (start.isAfter(end)) {
            // Quiet if time >= start OR time < end
            return !userLocalTime.isBefore(start) || userLocalTime.isBefore(end);
        }

        // Case B: Window within the same day (e.g. 13:00 to 15:00)
        // Quiet if time >= start AND time < end
        return !userLocalTime.isBefore(start) && userLocalTime.isBefore(end);
    }

    /**
     * Determines whether current time falls within user's quiet hours.
     */
    public boolean isInQuietHours(NotificationPreference pref) {
        return isInQuietHours(pref, Instant.now());
    }
}

