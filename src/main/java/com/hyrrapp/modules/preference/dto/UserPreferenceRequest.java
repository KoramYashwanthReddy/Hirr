package com.hyrrapp.modules.preference.dto;

import com.hyrrapp.modules.preference.entity.DateFormat;
import com.hyrrapp.modules.preference.entity.DigestFrequency;
import com.hyrrapp.modules.preference.entity.TimeFormat;
import com.hyrrapp.modules.preference.entity.WeekStartDay;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserPreferenceRequest {

    private String timezone;
    private String locale;
    private DateFormat dateFormat;
    private TimeFormat timeFormat;
    private WeekStartDay weekStartDay;

    private Boolean notificationsEnabled;
    private Boolean applicationNotificationsEnabled;
    private Boolean applicationStatusNotificationsEnabled;
    private Boolean interviewNotificationsEnabled;
    private Boolean interviewReminderNotificationsEnabled;
    private Boolean generalNotificationsEnabled;

    private Boolean emailEnabled;
    private Boolean applicationEmailEnabled;
    private Boolean applicationStatusEmailEnabled;
    private Boolean interviewEmailEnabled;
    private Boolean interviewReminderEmailEnabled;
    private Boolean generalEmailEnabled;

    private Boolean realtimeEnabled;

    private Boolean calendarSyncEnabled;
    private Boolean interviewCalendarSyncEnabled;

    private Boolean quietHoursEnabled;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime quietHoursStart;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime quietHoursEnd;

    private Boolean interviewRemindersEnabled;

    @Min(value = 5, message = "Reminder lead time must be at least 5 minutes")
    @Max(value = 10080, message = "Reminder lead time cannot exceed 10080 minutes (7 days)")
    private Integer reminderLeadMinutes;

    private Boolean digestEnabled;
    private DigestFrequency digestFrequency;

    private String demoGender;
    private String demoDisability;
    private Boolean identityVerified;
    private Boolean workEmailVerified;
    private String themeMode;
    private Boolean soundEffectsEnabled;
    private String profilePhotoVisibility;
    private String preferredFeedView;
    private String unfollowedPeople;
    private Boolean contactsSyncEnabled;
    private String subscriptionType;
    private Boolean microsoftConnected;
    private Boolean hibernated;
    private String hibernateReason;
    private String hibernateFeedback;
}

