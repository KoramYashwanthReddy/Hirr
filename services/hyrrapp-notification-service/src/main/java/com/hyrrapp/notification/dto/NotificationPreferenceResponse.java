package com.hyrrapp.notification.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.notification.entity.NotificationPreference;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class NotificationPreferenceResponse {

    private boolean enabled;
    private boolean applicationNotificationsEnabled;
    private boolean applicationStatusNotificationsEnabled;
    private boolean interviewNotificationsEnabled;
    private boolean interviewReminderNotificationsEnabled;
    private boolean generalNotificationsEnabled;
    private boolean emailNotificationsEnabled;
    private boolean inAppNotificationsEnabled;
    private boolean verificationNotificationsEnabled;
    private boolean deadlineReminderNotificationsEnabled;
    private boolean calendarEventNotificationsEnabled;
    private boolean calendarReminderNotificationsEnabled;
    private int calendarReminderLeadTimeMinutes;
    private boolean quietHoursEnabled;
    private String quietHoursStart;
    private String quietHoursEnd;
    private String timezone;
    private boolean digestEnabled;
    private String digestFrequency;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updatedAt;

    public static NotificationPreferenceResponse fromEntity(NotificationPreference entity) {
        if (entity == null) {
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
                    .quietHoursEnabled(false)
                    .quietHoursStart("22:00")
                    .quietHoursEnd("08:00")
                    .timezone("UTC")
                    .digestEnabled(false)
                    .digestFrequency("DAILY")
                    .build();
        }
        return NotificationPreferenceResponse.builder()
                .enabled(entity.isEnabled())
                .applicationNotificationsEnabled(entity.isApplicationNotificationsEnabled())
                .applicationStatusNotificationsEnabled(entity.isApplicationStatusNotificationsEnabled())
                .interviewNotificationsEnabled(entity.isInterviewNotificationsEnabled())
                .interviewReminderNotificationsEnabled(entity.isInterviewReminderNotificationsEnabled())
                .generalNotificationsEnabled(entity.isGeneralNotificationsEnabled())
                .emailNotificationsEnabled(entity.isEmailNotificationsEnabled())
                .inAppNotificationsEnabled(entity.isInAppNotificationsEnabled())
                .verificationNotificationsEnabled(entity.isVerificationNotificationsEnabled())
                .deadlineReminderNotificationsEnabled(entity.isDeadlineReminderNotificationsEnabled())
                .calendarEventNotificationsEnabled(entity.isCalendarEventNotificationsEnabled())
                .calendarReminderNotificationsEnabled(entity.isCalendarReminderNotificationsEnabled())
                .calendarReminderLeadTimeMinutes(entity.getCalendarReminderLeadTimeMinutes())
                .quietHoursEnabled(entity.isQuietHoursEnabled())
                .quietHoursStart(entity.getQuietHoursStart() != null ? entity.getQuietHoursStart() : "22:00")
                .quietHoursEnd(entity.getQuietHoursEnd() != null ? entity.getQuietHoursEnd() : "08:00")
                .timezone(entity.getTimezone() != null ? entity.getTimezone() : "UTC")
                .digestEnabled(entity.isDigestEnabled())
                .digestFrequency(entity.getDigestFrequency() != null ? entity.getDigestFrequency() : "DAILY")
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
