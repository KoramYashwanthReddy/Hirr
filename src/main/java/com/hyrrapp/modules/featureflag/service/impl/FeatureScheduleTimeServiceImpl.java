package com.hyrrapp.modules.featureflag.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.featureflag.service.FeatureScheduleTimeService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.zone.ZoneRules;
import java.util.List;

@Service
@Slf4j
public class FeatureScheduleTimeServiceImpl implements FeatureScheduleTimeService {

    private final Clock clock;
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z");

    public FeatureScheduleTimeServiceImpl() {
        this.clock = Clock.systemUTC();
    }

    public FeatureScheduleTimeServiceImpl(Clock clock) {
        this.clock = clock != null ? clock : Clock.systemUTC();
    }

    @Override
    public ZoneId validateAndResolveZoneId(String timezone) {
        if (timezone == null || timezone.isBlank()) {
            throw new BadRequestException("Timezone identifier is required.");
        }
        try {
            return ZoneId.of(timezone.trim());
        } catch (DateTimeException ex) {
            throw new BadRequestException(String.format("Invalid or unsupported timezone identifier: '%s'", timezone));
        }
    }

    @Override
    public Instant resolveScheduledInstant(Instant directInstant, String localDateTimeStr, String timezone) {
        ZoneId zoneId = validateAndResolveZoneId(timezone);

        if (localDateTimeStr != null && !localDateTimeStr.isBlank()) {
            LocalDateTime localDateTime;
            String cleanStr = localDateTimeStr.trim().replace(" ", "T");
            try {
                localDateTime = LocalDateTime.parse(cleanStr);
            } catch (DateTimeParseException ex) {
                try {
                    localDateTime = LocalDateTime.parse(cleanStr + ":00");
                } catch (Exception e) {
                    throw new BadRequestException(String.format("Invalid date/time format: '%s'. Expected format: YYYY-MM-DDTHH:mm:ss", localDateTimeStr));
                }
            }

            ZoneRules rules = zoneId.getRules();
            List<ZoneOffset> validOffsets = rules.getValidOffsets(localDateTime);

            if (validOffsets.isEmpty()) {
                // DST Spring forward gap: the local time does not exist
                throw new BadRequestException(String.format(
                        "The requested local time '%s' does not exist in timezone '%s' due to a Daylight Saving Time forward transition. Please select a valid time.",
                        localDateTimeStr, timezone
                ));
            }

            // If ambiguous (overlap / fall back transition), ZonedDateTime.ofLocal consistently resolves
            ZonedDateTime zonedDateTime = ZonedDateTime.ofLocal(localDateTime, zoneId, null);
            return zonedDateTime.toInstant();
        }

        if (directInstant != null) {
            return directInstant;
        }

        throw new BadRequestException("Scheduled execution time must be provided.");
    }

    @Override
    public void validateFutureTime(Instant scheduledTime, String timezone) {
        if (scheduledTime == null) {
            throw new BadRequestException("Scheduled execution time cannot be null.");
        }
        Instant now = clock.instant();
        if (!scheduledTime.isAfter(now)) {
            throw new BadRequestException("Scheduled execution time must be in the future. Selected: " +
                    formatForTimezone(scheduledTime, timezone) + ", Current Server Time: " + formatForTimezone(now, "UTC"));
        }
    }

    @Override
    public String formatForTimezone(Instant instant, String timezone) {
        if (instant == null) {
            return null;
        }
        try {
            ZoneId zoneId = (timezone != null && !timezone.isBlank()) ? ZoneId.of(timezone.trim()) : ZoneId.of("UTC");
            return instant.atZone(zoneId).format(FORMATTER);
        } catch (Exception ex) {
            return instant.atZone(ZoneId.of("UTC")).format(FORMATTER);
        }
    }
}
