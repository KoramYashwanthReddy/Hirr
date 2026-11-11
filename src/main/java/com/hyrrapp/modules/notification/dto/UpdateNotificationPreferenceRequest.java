package com.hyrrapp.modules.notification.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateNotificationPreferenceRequest {

    @NotNull(message = "enabled is required")
    private Boolean enabled;

    @NotNull(message = "applicationNotificationsEnabled is required")
    private Boolean applicationNotificationsEnabled;

    @NotNull(message = "applicationStatusNotificationsEnabled is required")
    private Boolean applicationStatusNotificationsEnabled;

    @NotNull(message = "interviewNotificationsEnabled is required")
    private Boolean interviewNotificationsEnabled;

    @NotNull(message = "interviewReminderNotificationsEnabled is required")
    private Boolean interviewReminderNotificationsEnabled;

    @NotNull(message = "generalNotificationsEnabled is required")
    private Boolean generalNotificationsEnabled;

    private Boolean emailNotificationsEnabled;

    private Boolean inAppNotificationsEnabled;

    private Boolean verificationNotificationsEnabled;

    private Boolean deadlineReminderNotificationsEnabled;

    private Boolean calendarEventNotificationsEnabled;

    private Boolean calendarReminderNotificationsEnabled;

    private Integer calendarReminderLeadTimeMinutes;

    private Boolean referralNotificationsEnabled;

    private Boolean creditRewardNotificationsEnabled;
}
