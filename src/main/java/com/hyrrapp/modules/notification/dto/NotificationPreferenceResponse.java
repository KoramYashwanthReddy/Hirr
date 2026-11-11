package com.hyrrapp.modules.notification.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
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

    private boolean referralNotificationsEnabled;
    private boolean creditRewardNotificationsEnabled;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updatedAt;
}
