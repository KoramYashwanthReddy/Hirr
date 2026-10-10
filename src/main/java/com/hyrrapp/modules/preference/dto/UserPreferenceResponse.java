package com.hyrrapp.modules.preference.dto;

import com.hyrrapp.modules.preference.entity.DateFormat;
import com.hyrrapp.modules.preference.entity.DigestFrequency;
import com.hyrrapp.modules.preference.entity.TimeFormat;
import com.hyrrapp.modules.preference.entity.WeekStartDay;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UserPreferenceResponse {

    private Long id;
    private Long userId;

    private String timezone;
    private String locale;
    private DateFormat dateFormat;
    private TimeFormat timeFormat;
    private WeekStartDay weekStartDay;

    private boolean notificationsEnabled;
    private boolean applicationNotificationsEnabled;
    private boolean applicationStatusNotificationsEnabled;
    private boolean interviewNotificationsEnabled;
    private boolean interviewReminderNotificationsEnabled;
    private boolean generalNotificationsEnabled;

    private boolean emailEnabled;
    private boolean applicationEmailEnabled;
    private boolean applicationStatusEmailEnabled;
    private boolean interviewEmailEnabled;
    private boolean interviewReminderEmailEnabled;
    private boolean generalEmailEnabled;

    private boolean realtimeEnabled;

    private boolean calendarSyncEnabled;
    private boolean interviewCalendarSyncEnabled;

    private boolean quietHoursEnabled;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime quietHoursStart;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime quietHoursEnd;

    private boolean interviewRemindersEnabled;
    private Integer reminderLeadMinutes;

    private boolean digestEnabled;
    private DigestFrequency digestFrequency;

    private String demoGender;
    private String demoDisability;
    private boolean identityVerified;
    private boolean workEmailVerified;
    private String themeMode;
    private boolean soundEffectsEnabled;
    private String profilePhotoVisibility;
    private String preferredFeedView;
    private String unfollowedPeople;
    private boolean contactsSyncEnabled;
    private String subscriptionType;
    private boolean microsoftConnected;
    private boolean hibernated;
    private String hibernateReason;
    private String hibernateFeedback;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")

    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updatedAt;
}
