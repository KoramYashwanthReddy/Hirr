package com.hyrrapp.modules.preference.service.impl;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.preference.dto.PreferenceDecision;
import com.hyrrapp.modules.preference.entity.UserPreference;
import com.hyrrapp.modules.preference.service.PreferenceResolver;
import com.hyrrapp.modules.preference.service.UserPreferenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class PreferenceResolverImpl implements PreferenceResolver {

    private final UserPreferenceService userPreferenceService;

    @Override
    @Transactional(readOnly = true)
    public boolean isNotificationAllowed(User user, NotificationType type) {
        if (user == null) return false;
        return isNotificationAllowed(user.getId(), type);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isNotificationAllowed(Long userId, NotificationType type) {
        if (userId == null) return false;
        UserPreference pref = userPreferenceService.getOrCreateUserPreference(userId);
        if (!pref.isNotificationsEnabled()) {
            return false;
        }
        if (type == null) {
            return true;
        }
        return switch (type) {
            case APPLICATION_CREATED -> pref.isApplicationNotificationsEnabled();
            case APPLICATION_STATUS_CHANGED -> pref.isApplicationStatusNotificationsEnabled();
            case INTERVIEW_CREATED, INTERVIEW_RESCHEDULED, INTERVIEW_CANCELLED, INTERVIEW_COMPLETED, INTERVIEW_NO_SHOW ->
                    pref.isInterviewNotificationsEnabled();
            case INTERVIEW_REMINDER -> pref.isInterviewReminderNotificationsEnabled();
            case COMPANY_INVITATION, ROLE_ACTIVATED, INVITATION_ACCEPTED, INVITATION_REVOKED, INVITATION_EXPIRED, GENERAL ->
                    pref.isGeneralNotificationsEnabled();
            default -> pref.isGeneralNotificationsEnabled();
        };
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isEmailAllowed(User user, String category) {
        if (user == null) return false;
        return isEmailAllowed(user.getId(), category);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isEmailAllowed(Long userId, String category) {
        if (userId == null) return false;
        UserPreference pref = userPreferenceService.getOrCreateUserPreference(userId);
        if (!pref.isEmailEnabled()) {
            return false;
        }
        if (category == null || category.isBlank()) {
            return true;
        }
        String cat = category.toUpperCase();
        if (cat.contains("APPLICATION_STATUS")) return pref.isApplicationStatusEmailEnabled();
        if (cat.contains("APPLICATION")) return pref.isApplicationEmailEnabled();
        if (cat.contains("REMINDER")) return pref.isInterviewReminderEmailEnabled();
        if (cat.contains("INTERVIEW")) return pref.isInterviewEmailEnabled();
        return pref.isGeneralEmailEnabled();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isRealtimeAllowed(User user) {
        if (user == null) return false;
        return isRealtimeAllowed(user.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isRealtimeAllowed(Long userId) {
        if (userId == null) return false;
        UserPreference pref = userPreferenceService.getOrCreateUserPreference(userId);
        return pref.isRealtimeEnabled();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isCalendarSyncAllowed(User user) {
        if (user == null) return false;
        return isCalendarSyncAllowed(user.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isCalendarSyncAllowed(Long userId) {
        if (userId == null) return false;
        UserPreference pref = userPreferenceService.getOrCreateUserPreference(userId);
        return pref.isCalendarSyncEnabled();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isWithinQuietHours(User user, Instant now) {
        if (user == null) return false;
        return isWithinQuietHours(user.getId(), now);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isWithinQuietHours(Long userId, Instant now) {
        if (userId == null) return false;
        UserPreference pref = userPreferenceService.getOrCreateUserPreference(userId);
        if (!pref.isQuietHoursEnabled() || pref.getQuietHoursStart() == null || pref.getQuietHoursEnd() == null) {
            return false;
        }

        Instant checkInstant = now != null ? now : Instant.now();
        ZoneId zoneId;
        try {
            zoneId = ZoneId.of(pref.getTimezone());
        } catch (Exception ex) {
            zoneId = ZoneId.of("UTC");
        }

        ZonedDateTime userTime = checkInstant.atZone(zoneId);
        LocalTime current = userTime.toLocalTime();
        LocalTime start = pref.getQuietHoursStart();
        LocalTime end = pref.getQuietHoursEnd();

        if (start.isBefore(end)) {
            return !current.isBefore(start) && current.isBefore(end);
        } else {
            return !current.isBefore(start) || current.isBefore(end);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PreferenceDecision evaluateNotification(Long userId, NotificationType type, Instant now) {
        if (!isNotificationAllowed(userId, type)) {
            return PreferenceDecision.deny("NOTIFICATION_DISABLED_BY_PREFERENCE");
        }
        if (isWithinQuietHours(userId, now)) {
            return PreferenceDecision.deny("QUIET_HOURS_ACTIVE");
        }
        return PreferenceDecision.allow();
    }

    @Override
    @Transactional(readOnly = true)
    public PreferenceDecision evaluateEmail(Long userId, String category, Instant now) {
        if (!isEmailAllowed(userId, category)) {
            return PreferenceDecision.deny("EMAIL_DISABLED_BY_PREFERENCE");
        }
        if (isWithinQuietHours(userId, now)) {
            return PreferenceDecision.deny("QUIET_HOURS_ACTIVE");
        }
        return PreferenceDecision.allow();
    }
}
