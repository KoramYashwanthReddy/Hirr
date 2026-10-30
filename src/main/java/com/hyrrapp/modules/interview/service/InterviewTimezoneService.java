package com.hyrrapp.modules.interview.service;

import com.hyrrapp.common.exception.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.zone.ZoneOffsetTransition;
import java.time.zone.ZoneRules;
import java.util.List;

@Slf4j
@Service
public class InterviewTimezoneService {

    public ZoneId validateAndGetZoneId(String timezone) {
        if (timezone == null || timezone.isBlank()) {
            throw new BadRequestException("Time zone identifier is required");
        }
        try {
            return ZoneId.of(timezone.trim());
        } catch (DateTimeException e) {
            throw new BadRequestException("Invalid or unsupported IANA time zone identifier: '" + timezone + "'");
        }
    }

    /**
     * Converts a local date-time in the specified client time zone to canonical UTC LocalDateTime.
     * Safely handles daylight saving forward (gaps) and backward (overlaps) transitions.
     */
    public LocalDateTime toUtcInstant(LocalDateTime localDateTime, String clientTimezone) {
        if (localDateTime == null) {
            return null;
        }
        ZoneId zone = validateAndGetZoneId(clientTimezone);
        ZoneRules rules = zone.getRules();

        List<ZoneOffset> validOffsets = rules.getValidOffsets(localDateTime);
        ZonedDateTime zdt;

        if (validOffsets.isEmpty()) {
            // Forward DST transition: non-existent local time (gap)
            ZoneOffsetTransition transition = rules.getTransition(localDateTime);
            LocalDateTime adjusted = transition != null ? transition.getDateTimeAfter() : localDateTime;
            log.warn("Non-existent local time {} in zone {} due to DST forward gap; adjusted to {}", localDateTime, clientTimezone, adjusted);
            zdt = adjusted.atZone(zone);
        } else if (validOffsets.size() > 1) {
            // Backward DST transition: ambiguous local time (overlap)
            // Predictably choose earlier offset (daylight savings)
            ZoneOffset chosenOffset = validOffsets.get(0);
            zdt = ZonedDateTime.ofStrict(localDateTime, chosenOffset, zone);
        } else {
            zdt = localDateTime.atZone(zone);
        }

        return zdt.withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }

    /**
     * Converts a canonical UTC LocalDateTime to local LocalDateTime in target time zone.
     */
    public LocalDateTime fromUtcToLocal(LocalDateTime utcDateTime, String targetTimezone) {
        if (utcDateTime == null) {
            return null;
        }
        ZoneId targetZone = validateAndGetZoneId(targetTimezone);
        ZonedDateTime utcZdt = utcDateTime.atZone(ZoneOffset.UTC);
        return utcZdt.withZoneSameInstant(targetZone).toLocalDateTime();
    }

    /**
     * Formats local time display with time zone code and abbreviation.
     */
    public String formatLocalDisplay(LocalDateTime utcDateTime, String targetTimezone) {
        if (utcDateTime == null) {
            return "-";
        }
        ZoneId zone = validateAndGetZoneId(targetTimezone);
        ZonedDateTime zdt = utcDateTime.atZone(ZoneOffset.UTC).withZoneSameInstant(zone);
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        String abbr = zone.getRules().isDaylightSavings(zdt.toInstant()) ? " (DST)" : "";
        return zdt.format(formatter) + " " + zone.getId() + abbr;
    }
}

