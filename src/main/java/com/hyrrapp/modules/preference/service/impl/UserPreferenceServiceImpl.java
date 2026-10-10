package com.hyrrapp.modules.preference.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.preference.config.PreferenceProperties;
import com.hyrrapp.modules.preference.dto.UserPreferenceRequest;
import com.hyrrapp.modules.preference.dto.UserPreferenceResponse;
import com.hyrrapp.modules.preference.entity.*;
import com.hyrrapp.modules.preference.mapper.UserPreferenceMapper;
import com.hyrrapp.modules.preference.repository.UserPreferenceRepository;
import com.hyrrapp.modules.preference.service.UserPreferenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserPreferenceServiceImpl implements UserPreferenceService {

    private final UserPreferenceRepository preferenceRepository;
    private final UserRepository userRepository;
    private final PreferenceProperties preferenceProperties;

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
    }

    @Override
    @Transactional
    public UserPreferenceResponse getPreferences(String userEmail) {
        UserPreference preference = getOrCreateUserPreference(userEmail);
        return UserPreferenceMapper.toResponse(preference);
    }

    @Override
    @Transactional
    public UserPreferenceResponse updatePreferences(String userEmail, UserPreferenceRequest request) {
        UserPreference preference = getOrCreateUserPreference(userEmail);
        applyUpdates(preference, request, false);
        UserPreference saved = preferenceRepository.save(preference);
        log.info("Updated preferences for user: {}", userEmail);
        return UserPreferenceMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public UserPreferenceResponse patchPreferences(String userEmail, UserPreferenceRequest request) {
        UserPreference preference = getOrCreateUserPreference(userEmail);
        applyUpdates(preference, request, true);
        UserPreference saved = preferenceRepository.save(preference);
        log.info("Patched preferences for user: {}", userEmail);
        return UserPreferenceMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public UserPreferenceResponse resetPreferences(String userEmail) {
        UserPreference preference = getOrCreateUserPreference(userEmail);

        preference.setTimezone(preferenceProperties.getDefaultTimezone());
        preference.setLocale(preferenceProperties.getDefaultLocale());
        preference.setDateFormat(DateFormat.YYYY_MM_DD);
        preference.setTimeFormat(TimeFormat.TWENTY_FOUR_HOUR);
        preference.setWeekStartDay(WeekStartDay.MONDAY);

        preference.setNotificationsEnabled(true);
        preference.setApplicationNotificationsEnabled(true);
        preference.setApplicationStatusNotificationsEnabled(true);
        preference.setInterviewNotificationsEnabled(true);
        preference.setInterviewReminderNotificationsEnabled(true);
        preference.setGeneralNotificationsEnabled(true);

        preference.setEmailEnabled(true);
        preference.setApplicationEmailEnabled(true);
        preference.setApplicationStatusEmailEnabled(true);
        preference.setInterviewEmailEnabled(true);
        preference.setInterviewReminderEmailEnabled(true);
        preference.setGeneralEmailEnabled(true);

        preference.setRealtimeEnabled(true);
        preference.setCalendarSyncEnabled(true);
        preference.setInterviewCalendarSyncEnabled(true);

        preference.setQuietHoursEnabled(false);
        preference.setQuietHoursStart(null);
        preference.setQuietHoursEnd(null);

        preference.setInterviewRemindersEnabled(true);
        preference.setReminderLeadMinutes(1440);

        preference.setDigestEnabled(false);
        preference.setDigestFrequency(DigestFrequency.NONE);

        UserPreference saved = preferenceRepository.save(preference);
        log.info("Reset preferences to defaults for user: {}", userEmail);
        return UserPreferenceMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public UserPreference getOrCreateUserPreference(String userEmail) {
        User user = getUserByEmail(userEmail);
        return getOrCreateUserPreference(user.getId());
    }

    @Override
    @Transactional
    public UserPreference getOrCreateUserPreference(Long userId) {
        return preferenceRepository.findByUserId(userId).orElseGet(() -> {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
            UserPreference newPref = UserPreference.builder()
                    .user(user)
                    .timezone(preferenceProperties.getDefaultTimezone())
                    .locale(preferenceProperties.getDefaultLocale())
                    .dateFormat(DateFormat.YYYY_MM_DD)
                    .timeFormat(TimeFormat.TWENTY_FOUR_HOUR)
                    .weekStartDay(WeekStartDay.MONDAY)
                    .notificationsEnabled(true)
                    .applicationNotificationsEnabled(true)
                    .applicationStatusNotificationsEnabled(true)
                    .interviewNotificationsEnabled(true)
                    .interviewReminderNotificationsEnabled(true)
                    .generalNotificationsEnabled(true)
                    .emailEnabled(true)
                    .applicationEmailEnabled(true)
                    .applicationStatusEmailEnabled(true)
                    .interviewEmailEnabled(true)
                    .interviewReminderEmailEnabled(true)
                    .generalEmailEnabled(true)
                    .realtimeEnabled(true)
                    .calendarSyncEnabled(true)
                    .interviewCalendarSyncEnabled(true)
                    .quietHoursEnabled(false)
                    .interviewRemindersEnabled(true)
                    .reminderLeadMinutes(1440)
                    .digestEnabled(false)
                    .digestFrequency(DigestFrequency.NONE)
                    .build();
            try {
                return preferenceRepository.save(newPref);
            } catch (Exception ex) {
                return preferenceRepository.findByUserId(userId).orElse(newPref);
            }
        });
    }

    private void applyUpdates(UserPreference pref, UserPreferenceRequest req, boolean isPatch) {
        if (req == null) return;

        if (req.getTimezone() != null) {
            validateTimezone(req.getTimezone());
            pref.setTimezone(req.getTimezone());
        } else if (!isPatch) {
            pref.setTimezone(preferenceProperties.getDefaultTimezone());
        }

        if (req.getLocale() != null) {
            validateLocale(req.getLocale());
            pref.setLocale(req.getLocale());
        } else if (!isPatch) {
            pref.setLocale(preferenceProperties.getDefaultLocale());
        }

        if (req.getDateFormat() != null || !isPatch) pref.setDateFormat(req.getDateFormat() != null ? req.getDateFormat() : DateFormat.YYYY_MM_DD);
        if (req.getTimeFormat() != null || !isPatch) pref.setTimeFormat(req.getTimeFormat() != null ? req.getTimeFormat() : TimeFormat.TWENTY_FOUR_HOUR);
        if (req.getWeekStartDay() != null || !isPatch) pref.setWeekStartDay(req.getWeekStartDay() != null ? req.getWeekStartDay() : WeekStartDay.MONDAY);

        if (req.getNotificationsEnabled() != null || !isPatch) pref.setNotificationsEnabled(Boolean.TRUE.equals(req.getNotificationsEnabled()));
        if (req.getApplicationNotificationsEnabled() != null || !isPatch) pref.setApplicationNotificationsEnabled(Boolean.TRUE.equals(req.getApplicationNotificationsEnabled()));
        if (req.getApplicationStatusNotificationsEnabled() != null || !isPatch) pref.setApplicationStatusNotificationsEnabled(Boolean.TRUE.equals(req.getApplicationStatusNotificationsEnabled()));
        if (req.getInterviewNotificationsEnabled() != null || !isPatch) pref.setInterviewNotificationsEnabled(Boolean.TRUE.equals(req.getInterviewNotificationsEnabled()));
        if (req.getInterviewReminderNotificationsEnabled() != null || !isPatch) pref.setInterviewReminderNotificationsEnabled(Boolean.TRUE.equals(req.getInterviewReminderNotificationsEnabled()));
        if (req.getGeneralNotificationsEnabled() != null || !isPatch) pref.setGeneralNotificationsEnabled(Boolean.TRUE.equals(req.getGeneralNotificationsEnabled()));

        if (req.getEmailEnabled() != null || !isPatch) pref.setEmailEnabled(Boolean.TRUE.equals(req.getEmailEnabled()));
        if (req.getApplicationEmailEnabled() != null || !isPatch) pref.setApplicationEmailEnabled(Boolean.TRUE.equals(req.getApplicationEmailEnabled()));
        if (req.getApplicationStatusEmailEnabled() != null || !isPatch) pref.setApplicationStatusEmailEnabled(Boolean.TRUE.equals(req.getApplicationStatusEmailEnabled()));
        if (req.getInterviewEmailEnabled() != null || !isPatch) pref.setInterviewEmailEnabled(Boolean.TRUE.equals(req.getInterviewEmailEnabled()));
        if (req.getInterviewReminderEmailEnabled() != null || !isPatch) pref.setInterviewReminderEmailEnabled(Boolean.TRUE.equals(req.getInterviewReminderEmailEnabled()));
        if (req.getGeneralEmailEnabled() != null || !isPatch) pref.setGeneralEmailEnabled(Boolean.TRUE.equals(req.getGeneralEmailEnabled()));

        if (req.getRealtimeEnabled() != null || !isPatch) pref.setRealtimeEnabled(Boolean.TRUE.equals(req.getRealtimeEnabled()));

        if (req.getCalendarSyncEnabled() != null || !isPatch) pref.setCalendarSyncEnabled(Boolean.TRUE.equals(req.getCalendarSyncEnabled()));
        if (req.getInterviewCalendarSyncEnabled() != null || !isPatch) pref.setInterviewCalendarSyncEnabled(Boolean.TRUE.equals(req.getInterviewCalendarSyncEnabled()));

        if (req.getQuietHoursEnabled() != null || !isPatch) pref.setQuietHoursEnabled(Boolean.TRUE.equals(req.getQuietHoursEnabled()));

        if (req.getQuietHoursStart() != null) {
            pref.setQuietHoursStart(req.getQuietHoursStart());
        }
        if (req.getQuietHoursEnd() != null) {
            pref.setQuietHoursEnd(req.getQuietHoursEnd());
        }

        if (pref.isQuietHoursEnabled()) {
            if (pref.getQuietHoursStart() == null || pref.getQuietHoursEnd() == null) {
                throw new BadRequestException("quietHoursStart and quietHoursEnd must be provided when quietHoursEnabled is true");
            }
        }

        if (req.getInterviewRemindersEnabled() != null || !isPatch) pref.setInterviewRemindersEnabled(Boolean.TRUE.equals(req.getInterviewRemindersEnabled()));

        if (req.getReminderLeadMinutes() != null) {
            if (req.getReminderLeadMinutes() < preferenceProperties.getMinReminderLeadMinutes() ||
                    req.getReminderLeadMinutes() > preferenceProperties.getMaxReminderLeadMinutes()) {
                throw new BadRequestException("reminderLeadMinutes must be between " +
                        preferenceProperties.getMinReminderLeadMinutes() + " and " + preferenceProperties.getMaxReminderLeadMinutes());
            }
            pref.setReminderLeadMinutes(req.getReminderLeadMinutes());
        }

        if (req.getDigestEnabled() != null || !isPatch) pref.setDigestEnabled(Boolean.TRUE.equals(req.getDigestEnabled()));
        if (req.getDigestFrequency() != null || !isPatch) pref.setDigestFrequency(req.getDigestFrequency() != null ? req.getDigestFrequency() : DigestFrequency.NONE);

        if (pref.isDigestEnabled() && pref.getDigestFrequency() == DigestFrequency.NONE) {
            throw new BadRequestException("digestFrequency must not be NONE when digestEnabled is true");
        }

        if (req.getDemoGender() != null || !isPatch) pref.setDemoGender(req.getDemoGender());
        if (req.getDemoDisability() != null || !isPatch) pref.setDemoDisability(req.getDemoDisability());
        if (req.getIdentityVerified() != null || !isPatch) pref.setIdentityVerified(Boolean.TRUE.equals(req.getIdentityVerified()));
        if (req.getWorkEmailVerified() != null || !isPatch) pref.setWorkEmailVerified(Boolean.TRUE.equals(req.getWorkEmailVerified()));
        if (req.getThemeMode() != null || !isPatch) pref.setThemeMode(req.getThemeMode() != null ? req.getThemeMode() : "off");
        if (req.getSoundEffectsEnabled() != null || !isPatch) pref.setSoundEffectsEnabled(Boolean.TRUE.equals(req.getSoundEffectsEnabled()));
        if (req.getProfilePhotoVisibility() != null || !isPatch) pref.setProfilePhotoVisibility(req.getProfilePhotoVisibility() != null ? req.getProfilePhotoVisibility() : "all");
        if (req.getPreferredFeedView() != null || !isPatch) pref.setPreferredFeedView(req.getPreferredFeedView() != null ? req.getPreferredFeedView() : "relevant");
        if (req.getUnfollowedPeople() != null || !isPatch) pref.setUnfollowedPeople(req.getUnfollowedPeople());
        if (req.getContactsSyncEnabled() != null || !isPatch) pref.setContactsSyncEnabled(Boolean.TRUE.equals(req.getContactsSyncEnabled()));
        if (req.getSubscriptionType() != null || !isPatch) pref.setSubscriptionType(req.getSubscriptionType() != null ? req.getSubscriptionType() : "FREE");
        if (req.getMicrosoftConnected() != null || !isPatch) pref.setMicrosoftConnected(Boolean.TRUE.equals(req.getMicrosoftConnected()));
        if (req.getHibernated() != null || !isPatch) pref.setHibernated(Boolean.TRUE.equals(req.getHibernated()));
        if (req.getHibernateReason() != null || !isPatch) pref.setHibernateReason(req.getHibernateReason());
        if (req.getHibernateFeedback() != null || !isPatch) pref.setHibernateFeedback(req.getHibernateFeedback());
    }


    private void validateTimezone(String timezoneStr) {
        try {
            ZoneId.of(timezoneStr);
        } catch (Exception ex) {
            throw new BadRequestException("Invalid timezone identifier: " + timezoneStr);
        }
    }

    private void validateLocale(String localeStr) {
        try {
            Locale locale = Locale.forLanguageTag(localeStr);
            if (locale.getLanguage().isEmpty()) {
                throw new BadRequestException("Invalid locale tag: " + localeStr);
            }
        } catch (Exception ex) {
            throw new BadRequestException("Invalid locale tag: " + localeStr);
        }
    }
}
