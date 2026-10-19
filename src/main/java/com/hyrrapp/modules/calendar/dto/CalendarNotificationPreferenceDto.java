package com.hyrrapp.modules.calendar.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CalendarNotificationPreferenceDto {

    private boolean calendarEventNotificationsEnabled;
    private boolean calendarReminderNotificationsEnabled;
    private int calendarReminderLeadTimeMinutes;
    private boolean emailNotificationsEnabled;
    private boolean inAppNotificationsEnabled;
}
