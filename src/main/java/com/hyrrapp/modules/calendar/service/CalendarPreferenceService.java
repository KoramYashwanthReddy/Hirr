package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.modules.calendar.dto.CalendarUserPreferenceDto;
import com.hyrrapp.modules.calendar.dto.UpdateCalendarPreferenceRequest;

public interface CalendarPreferenceService {

    CalendarUserPreferenceDto getPreferences(String userEmail);

    CalendarUserPreferenceDto updatePreferences(String userEmail, UpdateCalendarPreferenceRequest request);

    CalendarUserPreferenceDto patchPreferences(String userEmail, UpdateCalendarPreferenceRequest request);

    CalendarUserPreferenceDto resetPreferences(String userEmail);
}
