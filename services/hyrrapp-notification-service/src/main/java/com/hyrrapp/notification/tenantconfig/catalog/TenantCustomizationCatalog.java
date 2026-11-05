package com.hyrrapp.notification.tenantconfig.catalog;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.tenantconfig.dto.UpdateTenantConfigurationRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.ZoneId;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Module 45: Canonical Tenant Customization Catalog and Input Validation Engine.
 * Enforces strict boundaries on customizable settings and prohibits unsafe platform overrides.
 */
@Slf4j
@Component
public class TenantCustomizationCatalog {

    // Platform Default Constants
    public static final String PLATFORM_DEFAULT_LOCALE = "en";
    public static final int PLATFORM_DEFAULT_REMINDER_LEAD_TIME_MINUTES = 15;
    public static final String PLATFORM_DEFAULT_SENDER_NAME = "HirrApp";
    public static final String PLATFORM_DEFAULT_PRIMARY_COLOR = "#1D4ED8";
    public static final boolean PLATFORM_DEFAULT_EMAIL_ENABLED = true;
    public static final boolean PLATFORM_DEFAULT_IN_APP_ENABLED = true;
    public static final boolean PLATFORM_DEFAULT_SMS_ENABLED = false;
    public static final boolean PLATFORM_DEFAULT_WEBHOOK_ENABLED = false;
    public static final boolean PLATFORM_DEFAULT_QUIET_HOURS_ENABLED = false;
    public static final String PLATFORM_DEFAULT_QUIET_HOURS_START = "22:00";
    public static final String PLATFORM_DEFAULT_QUIET_HOURS_END = "08:00";
    public static final String PLATFORM_DEFAULT_TIMEZONE = "UTC";
    public static final String PLATFORM_DEFAULT_DIGEST_FREQUENCY = "DAILY";
    public static final String PLATFORM_DEFAULT_PERMITTED_CATEGORIES =
            "APPLICATION_STATUS,INTERVIEW_REMINDER,GENERAL,RECRUITMENT_UPDATE";

    private static final Set<String> ALLOWED_LOCALES = Set.of("en", "es", "fr", "de");
    private static final Set<String> ALLOWED_DIGEST_FREQUENCIES = Set.of("DAILY", "WEEKLY", "NONE");
    public static final Pattern HEX_COLOR_PATTERN = Pattern.compile("^#([A-Fa-f0-9]{6}|[A-Fa-f0-9]{3})$");
    private static final Pattern TIME_24H_PATTERN = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");
    private static final Pattern HEADER_INJECTION_PATTERN = Pattern.compile("[\\r\\n\\u0000-\\u001F\\u007F]");

    public static boolean isValidHexColor(String hex) {
        return hex != null && HEX_COLOR_PATTERN.matcher(hex.trim()).matches();
    }

    public void validate(UpdateTenantConfigurationRequest request) {
        if (request == null) {
            throw new BadRequestException("Tenant configuration update request cannot be null");
        }

        // 1. Locale
        if (request.getDefaultLocale() != null) {
            String loc = request.getDefaultLocale().trim().toLowerCase();
            if (!ALLOWED_LOCALES.contains(loc)) {
                throw new BadRequestException("Unsupported locale: " + request.getDefaultLocale() +
                        ". Permitted locales: " + ALLOWED_LOCALES);
            }
        }

        // 2. Reminder Lead Time
        if (request.getReminderLeadTimeMinutes() != null) {
            int mins = request.getReminderLeadTimeMinutes();
            if (mins < 5 || mins > 10080) {
                throw new BadRequestException("reminderLeadTimeMinutes must be between 5 and 10080 minutes (7 days)");
            }
        }

        // 3. Sender Display Name
        if (request.getSenderDisplayName() != null) {
            String name = request.getSenderDisplayName().trim();
            if (name.isEmpty() || name.length() > 100) {
                throw new BadRequestException("senderDisplayName must be between 1 and 100 characters");
            }
            if (HEADER_INJECTION_PATTERN.matcher(name).find()) {
                throw new BadRequestException("senderDisplayName contains illegal control or newline characters");
            }
        }

        // 4. Primary Brand Color Hex
        if (request.getPrimaryBrandColorHex() != null) {
            String hex = request.getPrimaryBrandColorHex().trim();
            if (!HEX_COLOR_PATTERN.matcher(hex).matches()) {
                throw new BadRequestException("primaryBrandColorHex must be a valid hex color (e.g. #1D4ED8)");
            }
        }

        // 5. Logo URL Safety
        if (request.getLogoUrl() != null) {
            String url = request.getLogoUrl().trim().toLowerCase();
            if (!url.startsWith("https://") && !url.startsWith("/")) {
                throw new BadRequestException("logoUrl must use HTTPS or be an absolute CDN path (https://...)");
            }
            if (url.contains("javascript:") || url.contains("data:") || url.contains("<script")) {
                throw new BadRequestException("logoUrl contains unsafe URI scheme or payload");
            }
        }

        // 6. Quiet Hours Format
        if (request.getQuietHoursStart() != null) {
            if (!TIME_24H_PATTERN.matcher(request.getQuietHoursStart().trim()).matches()) {
                throw new BadRequestException("quietHoursStart must match 24-hour format HH:mm");
            }
        }
        if (request.getQuietHoursEnd() != null) {
            if (!TIME_24H_PATTERN.matcher(request.getQuietHoursEnd().trim()).matches()) {
                throw new BadRequestException("quietHoursEnd must match 24-hour format HH:mm");
            }
        }

        // 7. Timezone
        if (request.getTimezone() != null) {
            try {
                ZoneId.of(request.getTimezone().trim());
            } catch (Exception ex) {
                throw new BadRequestException("Invalid timezone identifier: " + request.getTimezone());
            }
        }

        // 8. Digest Frequency
        if (request.getDigestFrequency() != null) {
            if (!ALLOWED_DIGEST_FREQUENCIES.contains(request.getDigestFrequency().trim().toUpperCase())) {
                throw new BadRequestException("digestFrequency must be one of: " + ALLOWED_DIGEST_FREQUENCIES);
            }
        }

        // 9. Permitted Categories
        if (StringUtils.hasText(request.getPermittedCategories())) {
            String[] tokens = request.getPermittedCategories().split(",");
            for (String token : tokens) {
                String clean = token.trim();
                if (!clean.isEmpty()) {
                    try {
                        NotificationType.valueOf(clean.toUpperCase());
                    } catch (IllegalArgumentException ex) {
                        throw new BadRequestException("Unknown notification category type: " + clean);
                    }
                }
            }
        }
    }
}

