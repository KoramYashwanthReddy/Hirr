package com.hyrrapp.modules.calendar.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateCalendarNotificationPreferenceRequest {

    private Boolean calendarEventNotificationsEnabled;
    private Boolean calendarReminderNotificationsEnabled;

    @Min(value = 5, message = "Reminder lead time must be at least 5 minutes")
    @Max(value = 10080, message = "Reminder lead time cannot exceed 7 days (10080 minutes)")
    private Integer calendarReminderLeadTimeMinutes;

    private Boolean emailNotificationsEnabled;
    private Boolean inAppNotificationsEnabled;
}
