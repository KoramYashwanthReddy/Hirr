package com.hyrrapp.modules.preference.mapper;

import com.hyrrapp.modules.preference.dto.UserPreferenceResponse;
import com.hyrrapp.modules.preference.entity.UserPreference;

public class UserPreferenceMapper {

    public static UserPreferenceResponse toResponse(UserPreference entity) {
        if (entity == null) {
            return null;
        }

        return UserPreferenceResponse.builder()
                .id(entity.getId())
                .userId(entity.getUser() != null ? entity.getUser().getId() : null)
                .timezone(entity.getTimezone())
                .locale(entity.getLocale())
                .dateFormat(entity.getDateFormat())
                .timeFormat(entity.getTimeFormat())
                .weekStartDay(entity.getWeekStartDay())
                .notificationsEnabled(entity.isNotificationsEnabled())
                .applicationNotificationsEnabled(entity.isApplicationNotificationsEnabled())
                .applicationStatusNotificationsEnabled(entity.isApplicationStatusNotificationsEnabled())
                .interviewNotificationsEnabled(entity.isInterviewNotificationsEnabled())
                .interviewReminderNotificationsEnabled(entity.isInterviewReminderNotificationsEnabled())
                .generalNotificationsEnabled(entity.isGeneralNotificationsEnabled())
                .emailEnabled(entity.isEmailEnabled())
                .applicationEmailEnabled(entity.isApplicationEmailEnabled())
                .applicationStatusEmailEnabled(entity.isApplicationStatusEmailEnabled())
                .interviewEmailEnabled(entity.isInterviewEmailEnabled())
                .interviewReminderEmailEnabled(entity.isInterviewReminderEmailEnabled())
                .generalEmailEnabled(entity.isGeneralEmailEnabled())
                .realtimeEnabled(entity.isRealtimeEnabled())
                .calendarSyncEnabled(entity.isCalendarSyncEnabled())
                .interviewCalendarSyncEnabled(entity.isInterviewCalendarSyncEnabled())
                .quietHoursEnabled(entity.isQuietHoursEnabled())
                .quietHoursStart(entity.getQuietHoursStart())
                .quietHoursEnd(entity.getQuietHoursEnd())
                .interviewRemindersEnabled(entity.isInterviewRemindersEnabled())
                .reminderLeadMinutes(entity.getReminderLeadMinutes())
                .digestEnabled(entity.isDigestEnabled())
                .digestFrequency(entity.getDigestFrequency())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
