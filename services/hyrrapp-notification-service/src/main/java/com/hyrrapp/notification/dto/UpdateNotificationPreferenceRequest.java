package com.hyrrapp.notification.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
@JsonIgnoreProperties(ignoreUnknown = true)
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

    @Min(value = 1, message = "calendarReminderLeadTimeMinutes must be at least 1 minute")
    @Max(value = 10080, message = "calendarReminderLeadTimeMinutes must not exceed 10080 minutes")
    private Integer calendarReminderLeadTimeMinutes;

    private Boolean quietHoursEnabled;
    private String quietHoursStart;
    private String quietHoursEnd;
    private String timezone;
    private Boolean digestEnabled;
    private String digestFrequency;
}
