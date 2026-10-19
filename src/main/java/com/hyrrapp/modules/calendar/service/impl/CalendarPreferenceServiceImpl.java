package com.hyrrapp.modules.calendar.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.dto.CalendarUserPreferenceDto;
import com.hyrrapp.modules.calendar.dto.UpdateCalendarPreferenceRequest;
import com.hyrrapp.modules.calendar.entity.CalendarUserPreference;
import com.hyrrapp.modules.calendar.entity.CalendarViewType;
import com.hyrrapp.modules.calendar.entity.LandingDateBehavior;
import com.hyrrapp.modules.calendar.repository.CalendarUserPreferenceRepository;
import com.hyrrapp.modules.calendar.service.CalendarPreferenceService;
import com.hyrrapp.modules.preference.entity.UserPreference;
import com.hyrrapp.modules.preference.entity.WeekStartDay;
import com.hyrrapp.modules.preference.repository.UserPreferenceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.time.ZoneId;

@Slf4j
@Service
@RequiredArgsConstructor
public class CalendarPreferenceServiceImpl implements CalendarPreferenceService {

    private final CalendarUserPreferenceRepository calendarUserPreferenceRepository;
    private final UserRepository userRepository;
    private final UserPreferenceRepository userPreferenceRepository;

    @Override
    @Transactional
    public CalendarUserPreferenceDto getPreferences(String userEmail) {
        User user = getUser(userEmail);
        CalendarUserPreference pref = calendarUserPreferenceRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    CalendarUserPreference def = buildDefaultPreference(user);
                    return calendarUserPreferenceRepository.save(def);
                });
        return toDto(pref);
    }

    @Override
    @Transactional
    public CalendarUserPreferenceDto updatePreferences(String userEmail, UpdateCalendarPreferenceRequest request) {
        User user = getUser(userEmail);
        CalendarUserPreference pref = calendarUserPreferenceRepository.findByUserId(user.getId())
                .orElseGet(() -> CalendarUserPreference.builder().user(user).build());

        applyPreferenceUpdates(pref, request, false);
        CalendarUserPreference saved = calendarUserPreferenceRepository.save(pref);
        log.info("Updated calendar view preferences for user ID {}", user.getId());
        return toDto(saved);
    }

    @Override
    @Transactional
    public CalendarUserPreferenceDto patchPreferences(String userEmail, UpdateCalendarPreferenceRequest request) {
        User user = getUser(userEmail);
        CalendarUserPreference pref = calendarUserPreferenceRepository.findByUserId(user.getId())
                .orElseGet(() -> buildDefaultPreference(user));

        applyPreferenceUpdates(pref, request, true);
        CalendarUserPreference saved = calendarUserPreferenceRepository.save(pref);
        log.info("Patched calendar view preferences for user ID {}", user.getId());
        return toDto(saved);
    }

    @Override
    @Transactional
    public CalendarUserPreferenceDto resetPreferences(String userEmail) {
        User user = getUser(userEmail);
        CalendarUserPreference pref = calendarUserPreferenceRepository.findByUserId(user.getId())
                .orElseGet(() -> CalendarUserPreference.builder().user(user).build());

        pref.setDefaultView(CalendarViewType.MONTH);
        pref.setWeekStartDay(WeekStartDay.MONDAY);
        pref.setTimezone("UTC");
        pref.setWorkingHoursStart(LocalTime.of(9, 0));
        pref.setWorkingHoursEnd(LocalTime.of(17, 0));
        pref.setShowWeekends(true);
        pref.setCompactDensity(false);
        pref.setDefaultLandingDate(LandingDateBehavior.TODAY);
        pref.setHighlightConflicts(true);
        pref.setShowDeclinedEvents(false);

        CalendarUserPreference saved = calendarUserPreferenceRepository.save(pref);
        log.info("Reset calendar view preferences to default for user ID {}", user.getId());
        return toDto(saved);
    }

    private void applyPreferenceUpdates(CalendarUserPreference pref, UpdateCalendarPreferenceRequest request, boolean isPatch) {
        if (request.getDefaultView() != null) {
            pref.setDefaultView(request.getDefaultView());
        } else if (!isPatch) {
            pref.setDefaultView(CalendarViewType.MONTH);
        }

        if (request.getWeekStartDay() != null) {
            pref.setWeekStartDay(request.getWeekStartDay());
        } else if (!isPatch) {
            pref.setWeekStartDay(WeekStartDay.MONDAY);
        }

        if (request.getTimezone() != null) {
            String tz = request.getTimezone().trim();
            try {
                ZoneId.of(tz);
                pref.setTimezone(tz);
            } catch (Exception e) {
                throw new BadRequestException("Invalid timezone identifier: " + tz);
            }
        } else if (!isPatch) {
            pref.setTimezone("UTC");
        }

        LocalTime start = request.getWorkingHoursStart() != null ? request.getWorkingHoursStart() : pref.getWorkingHoursStart();
        LocalTime end = request.getWorkingHoursEnd() != null ? request.getWorkingHoursEnd() : pref.getWorkingHoursEnd();

        if (start != null && end != null && !end.isAfter(start)) {
            throw new BadRequestException("Working hours end time must be after start time");
        }

        if (request.getWorkingHoursStart() != null || !isPatch) {
            pref.setWorkingHoursStart(request.getWorkingHoursStart() != null ? request.getWorkingHoursStart() : LocalTime.of(9, 0));
        }
        if (request.getWorkingHoursEnd() != null || !isPatch) {
            pref.setWorkingHoursEnd(request.getWorkingHoursEnd() != null ? request.getWorkingHoursEnd() : LocalTime.of(17, 0));
        }

        if (request.getShowWeekends() != null) {
            pref.setShowWeekends(request.getShowWeekends());
        } else if (!isPatch) {
            pref.setShowWeekends(true);
        }

        if (request.getCompactDensity() != null) {
            pref.setCompactDensity(request.getCompactDensity());
        } else if (!isPatch) {
            pref.setCompactDensity(false);
        }

        if (request.getDefaultLandingDate() != null) {
            pref.setDefaultLandingDate(request.getDefaultLandingDate());
        } else if (!isPatch) {
            pref.setDefaultLandingDate(LandingDateBehavior.TODAY);
        }

        if (request.getHighlightConflicts() != null) {
            pref.setHighlightConflicts(request.getHighlightConflicts());
        } else if (!isPatch) {
            pref.setHighlightConflicts(true);
        }

        if (request.getShowDeclinedEvents() != null) {
            pref.setShowDeclinedEvents(request.getShowDeclinedEvents());
        } else if (!isPatch) {
            pref.setShowDeclinedEvents(false);
        }
    }

    private CalendarUserPreference buildDefaultPreference(User user) {
        String defaultTz = "UTC";
        WeekStartDay startDay = WeekStartDay.MONDAY;

        var existingUserPref = userPreferenceRepository.findByUserId(user.getId());
        if (existingUserPref.isPresent()) {
            UserPreference up = existingUserPref.get();
            if (up.getTimezone() != null && !up.getTimezone().isBlank()) {
                defaultTz = up.getTimezone();
            }
            if (up.getWeekStartDay() != null) {
                startDay = up.getWeekStartDay();
            }
        }

        return CalendarUserPreference.builder()
                .user(user)
                .defaultView(CalendarViewType.MONTH)
                .weekStartDay(startDay)
                .timezone(defaultTz)
                .workingHoursStart(LocalTime.of(9, 0))
                .workingHoursEnd(LocalTime.of(17, 0))
                .showWeekends(true)
                .compactDensity(false)
                .defaultLandingDate(LandingDateBehavior.TODAY)
                .highlightConflicts(true)
                .showDeclinedEvents(false)
                .build();
    }

    private CalendarUserPreferenceDto toDto(CalendarUserPreference entity) {
        return CalendarUserPreferenceDto.builder()
                .id(entity.getId())
                .userId(entity.getUser().getId())
                .userEmail(entity.getUser().getEmail())
                .defaultView(entity.getDefaultView())
                .weekStartDay(entity.getWeekStartDay())
                .timezone(entity.getTimezone())
                .workingHoursStart(entity.getWorkingHoursStart())
                .workingHoursEnd(entity.getWorkingHoursEnd())
                .showWeekends(entity.isShowWeekends())
                .compactDensity(entity.isCompactDensity())
                .defaultLandingDate(entity.getDefaultLandingDate())
                .highlightConflicts(entity.isHighlightConflicts())
                .showDeclinedEvents(entity.isShowDeclinedEvents())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }
}
