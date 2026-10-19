package com.hyrrapp.modules.calendar.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.dto.SupportedTimezoneDto;
import com.hyrrapp.modules.calendar.dto.TimezoneConversionRequest;
import com.hyrrapp.modules.calendar.dto.TimezoneConversionResponse;
import com.hyrrapp.modules.calendar.dto.UpdateTimezoneRequest;
import com.hyrrapp.modules.calendar.dto.UserTimezoneDto;
import com.hyrrapp.modules.calendar.service.CalendarTimezoneService;
import com.hyrrapp.modules.preference.entity.UserPreference;
import com.hyrrapp.modules.preference.repository.UserPreferenceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.zone.ZoneOffsetTransition;
import java.time.zone.ZoneRules;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

@Slf4j
@Service
@RequiredArgsConstructor
public class CalendarTimezoneServiceImpl implements CalendarTimezoneService {

    private final UserPreferenceRepository userPreferenceRepository;
    private final UserRepository userRepository;

    private static final String DEFAULT_TIMEZONE = "UTC";

    private static final List<String> CURATED_ZONES = List.of(
            "UTC",
            "Asia/Kolkata",
            "America/New_York",
            "America/Chicago",
            "America/Denver",
            "America/Los_Angeles",
            "Europe/London",
            "Europe/Paris",
            "Europe/Berlin",
            "Asia/Dubai",
            "Asia/Singapore",
            "Asia/Tokyo",
            "Australia/Sydney",
            "Pacific/Auckland"
    );

    @Override
    @Transactional(readOnly = true)
    public UserTimezoneDto getUserTimezone(User currentUser) {
        ZoneId zoneId = resolveUserZoneId(currentUser);
        Instant now = Instant.now();
        ZoneOffset currentOffset = zoneId.getRules().getOffset(now);
        boolean inDst = zoneId.getRules().isDaylightSavings(now);
        LocalDateTime localNow = LocalDateTime.ofInstant(now, zoneId);

        String offsetString = currentOffset.getId();
        if ("Z".equals(offsetString)) {
            offsetString = "+00:00";
        }

        String displayName = String.format("(UTC%s) %s", offsetString, zoneId.getId());

        return UserTimezoneDto.builder()
                .timezone(zoneId.getId())
                .displayName(displayName)
                .currentOffset(offsetString)
                .inDaylightSavings(inDst)
                .currentLocalTime(localNow)
                .build();
    }

    @Override
    @Transactional
    public UserTimezoneDto updateUserTimezone(User currentUser, UpdateTimezoneRequest request) {
        if (currentUser == null) {
            throw new BadRequestException("Current user cannot be null");
        }
        if (request == null || request.getTimezone() == null || request.getTimezone().isBlank()) {
            throw new BadRequestException("Timezone identifier is required");
        }

        String cleanZone = request.getTimezone().trim();
        if (!isValidTimezone(cleanZone)) {
            throw new BadRequestException("Invalid IANA timezone identifier: " + cleanZone);
        }

        ZoneId zoneId = ZoneId.of(cleanZone);

        // Update UserPreference
        UserPreference preference = userPreferenceRepository.findByUserId(currentUser.getId())
                .orElseGet(() -> UserPreference.builder()
                        .user(currentUser)
                        .timezone(zoneId.getId())
                        .build());
        preference.setTimezone(zoneId.getId());
        userPreferenceRepository.save(preference);

        // Synchronize on User entity
        currentUser.setTimezone(zoneId.getId());
        userRepository.save(currentUser);

        log.info("Updated timezone preference for user {} to {}", currentUser.getId(), zoneId.getId());
        return getUserTimezone(currentUser);
    }

    @Override
    public List<SupportedTimezoneDto> getSupportedTimezones() {
        Set<String> allZoneIds = new TreeSet<>(CURATED_ZONES);
        // Add all IANA available IDs
        allZoneIds.addAll(ZoneId.getAvailableZoneIds());

        Instant now = Instant.now();
        List<SupportedTimezoneDto> list = new ArrayList<>();

        for (String id : allZoneIds) {
            try {
                ZoneId zoneId = ZoneId.of(id);
                ZoneOffset offset = zoneId.getRules().getOffset(now);
                String offsetId = offset.getId();
                if ("Z".equals(offsetId)) {
                    offsetId = "+00:00";
                }
                String region = "Other";
                if (id.contains("/")) {
                    region = id.substring(0, id.indexOf('/'));
                } else if ("UTC".equalsIgnoreCase(id) || "GMT".equalsIgnoreCase(id)) {
                    region = "Universal";
                }

                list.add(SupportedTimezoneDto.builder()
                        .id(id)
                        .displayName(String.format("(UTC%s) %s", offsetId, id))
                        .rawOffset(offsetId)
                        .region(region)
                        .build());
            } catch (Exception ignored) {
            }
        }

        list.sort(Comparator.comparing(SupportedTimezoneDto::getRawOffset)
                .thenComparing(SupportedTimezoneDto::getId));

        return list;
    }

    @Override
    public TimezoneConversionResponse convertTimezone(TimezoneConversionRequest request) {
        if (request == null || request.getDateTime() == null) {
            throw new BadRequestException("Date and time must not be null");
        }

        String sourceZoneStr = (request.getSourceTimezone() != null && !request.getSourceTimezone().isBlank())
                ? request.getSourceTimezone().trim()
                : DEFAULT_TIMEZONE;
        String targetZoneStr = (request.getTargetTimezone() != null && !request.getTargetTimezone().isBlank())
                ? request.getTargetTimezone().trim()
                : DEFAULT_TIMEZONE;

        if (!isValidTimezone(sourceZoneStr)) {
            throw new BadRequestException("Invalid source timezone identifier: " + sourceZoneStr);
        }
        if (!isValidTimezone(targetZoneStr)) {
            throw new BadRequestException("Invalid target timezone identifier: " + targetZoneStr);
        }

        ZoneId sourceZone = ZoneId.of(sourceZoneStr);
        ZoneId targetZone = ZoneId.of(targetZoneStr);

        LocalDateTime localDt = request.getDateTime();
        ZoneRules rules = sourceZone.getRules();
        List<ZoneOffset> validOffsets = rules.getValidOffsets(localDt);

        boolean dstTransitionDetected = false;
        String transitionNote = null;

        ZonedDateTime sourceZdt;
        if (validOffsets.isEmpty()) {
            // Spring forward gap - nonexistent local time!
            dstTransitionDetected = true;
            ZoneOffsetTransition transition = rules.getTransition(localDt);
            sourceZdt = ZonedDateTime.of(localDt, sourceZone);
            transitionNote = "Local time falls into DST forward transition gap; shifted by transition gap (" 
                    + (transition != null ? transition.getDuration().toMinutes() + " minutes" : "standard forward shift") + ")";
        } else if (validOffsets.size() > 1) {
            // Fall back overlap - ambiguous local time occurs twice!
            dstTransitionDetected = true;
            sourceZdt = ZonedDateTime.of(localDt, sourceZone);
            transitionNote = "Local time falls into DST backward transition overlap (occurs twice); resolved using earlier daylight offset (" 
                    + validOffsets.get(0).getId() + ")";
        } else {
            sourceZdt = ZonedDateTime.of(localDt, sourceZone);
        }

        Instant instant = sourceZdt.toInstant();
        ZonedDateTime targetZdt = instant.atZone(targetZone);

        return TimezoneConversionResponse.builder()
                .sourceTimezone(sourceZone.getId())
                .targetTimezone(targetZone.getId())
                .sourceDateTime(sourceZdt.toLocalDateTime())
                .targetDateTime(targetZdt.toLocalDateTime())
                .instant(instant)
                .dstTransitionDetected(dstTransitionDetected)
                .transitionNote(transitionNote)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ZoneId resolveUserZoneId(User user) {
        if (user == null) {
            return ZoneId.of(DEFAULT_TIMEZONE);
        }

        if (user.getId() != null) {
            var prefOpt = userPreferenceRepository.findByUserId(user.getId());
            if (prefOpt.isPresent() && isValidTimezone(prefOpt.get().getTimezone())) {
                return ZoneId.of(prefOpt.get().getTimezone().trim());
            }
        }

        if (isValidTimezone(user.getTimezone())) {
            return ZoneId.of(user.getTimezone().trim());
        }

        return ZoneId.of(DEFAULT_TIMEZONE);
    }

    @Override
    public LocalDateTime toUtc(LocalDateTime localDateTime, String zoneIdString) {
        if (localDateTime == null) {
            return null;
        }
        ZoneId zoneId = isValidTimezone(zoneIdString) ? ZoneId.of(zoneIdString.trim()) : ZoneId.of(DEFAULT_TIMEZONE);
        ZonedDateTime zdt = localDateTime.atZone(zoneId);
        return zdt.withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }

    @Override
    public LocalDateTime fromUtc(LocalDateTime utcDateTime, String targetZoneIdString) {
        if (utcDateTime == null) {
            return null;
        }
        ZoneId targetZone = isValidTimezone(targetZoneIdString) ? ZoneId.of(targetZoneIdString.trim()) : ZoneId.of(DEFAULT_TIMEZONE);
        ZonedDateTime utcZdt = utcDateTime.atZone(ZoneOffset.UTC);
        return utcZdt.withZoneSameInstant(targetZone).toLocalDateTime();
    }

    @Override
    public boolean isValidTimezone(String zoneIdString) {
        if (zoneIdString == null || zoneIdString.isBlank()) {
            return false;
        }
        try {
            ZoneId.of(zoneIdString.trim());
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
