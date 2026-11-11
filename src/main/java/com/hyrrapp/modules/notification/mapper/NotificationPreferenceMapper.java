package com.hyrrapp.modules.notification.mapper;

import com.hyrrapp.modules.notification.dto.NotificationPreferenceResponse;
import com.hyrrapp.modules.notification.entity.NotificationPreference;

public final class NotificationPreferenceMapper {

    private NotificationPreferenceMapper() {
    }

    public static NotificationPreferenceResponse toResponse(NotificationPreference preference) {
        if (preference == null) {
            return NotificationPreferenceResponse.builder()
                    .enabled(true)
                    .applicationNotificationsEnabled(true)
                    .applicationStatusNotificationsEnabled(true)
                    .interviewNotificationsEnabled(true)
                    .interviewReminderNotificationsEnabled(true)
                    .generalNotificationsEnabled(true)
                    .emailNotificationsEnabled(true)
                    .inAppNotificationsEnabled(true)
                    .verificationNotificationsEnabled(true)
                    .deadlineReminderNotificationsEnabled(true)
                    .calendarEventNotificationsEnabled(true)
                    .calendarReminderNotificationsEnabled(true)
                    .calendarReminderLeadTimeMinutes(15)
                    .referralNotificationsEnabled(true)
                    .creditRewardNotificationsEnabled(true)
                    .build();
        }

        return NotificationPreferenceResponse.builder()
                .enabled(preference.isEnabled())
                .applicationNotificationsEnabled(preference.isApplicationNotificationsEnabled())
                .applicationStatusNotificationsEnabled(preference.isApplicationStatusNotificationsEnabled())
                .interviewNotificationsEnabled(preference.isInterviewNotificationsEnabled())
                .interviewReminderNotificationsEnabled(preference.isInterviewReminderNotificationsEnabled())
                .generalNotificationsEnabled(preference.isGeneralNotificationsEnabled())
                .emailNotificationsEnabled(preference.isEmailNotificationsEnabled())
                .inAppNotificationsEnabled(preference.isInAppNotificationsEnabled())
                .verificationNotificationsEnabled(preference.isVerificationNotificationsEnabled())
                .deadlineReminderNotificationsEnabled(preference.isDeadlineReminderNotificationsEnabled())
                .calendarEventNotificationsEnabled(preference.isCalendarEventNotificationsEnabled())
                .calendarReminderNotificationsEnabled(preference.isCalendarReminderNotificationsEnabled())
                .calendarReminderLeadTimeMinutes(preference.getCalendarReminderLeadTimeMinutes())
                .referralNotificationsEnabled(preference.isReferralNotificationsEnabled())
                .creditRewardNotificationsEnabled(preference.isCreditRewardNotificationsEnabled())
                .createdAt(preference.getCreatedAt())
                .updatedAt(preference.getUpdatedAt())
                .build();
    }
}
