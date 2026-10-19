package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.calendar.dto.CreateCalendarRequest;
import com.hyrrapp.modules.calendar.entity.Calendar;
import com.hyrrapp.modules.calendar.entity.CalendarAccessLevel;
import com.hyrrapp.modules.calendar.entity.CalendarEvent;

public interface CalendarAuthorizationService {

    boolean canViewCalendar(Calendar calendar, User user);

    boolean canEditCalendar(Calendar calendar, User user);

    boolean canDeleteCalendar(Calendar calendar, User user);

    boolean canCreateCalendar(CreateCalendarRequest request, User user);

    boolean canCreateEvent(Calendar calendar, User user);

    boolean canViewEvent(CalendarEvent event, User user);

    boolean canEditEvent(CalendarEvent event, User user);

    boolean canDeleteEvent(CalendarEvent event, User user);

    boolean canManagePermissions(Calendar calendar, User user);

    CalendarAccessLevel resolveCalendarAccessLevel(Calendar calendar, User user);

    void enforceViewCalendar(Calendar calendar, User user);

    void enforceEditCalendar(Calendar calendar, User user);

    void enforceDeleteCalendar(Calendar calendar, User user);

    void enforceCreateCalendar(CreateCalendarRequest request, User user);

    void enforceCreateEvent(Calendar calendar, User user);

    void enforceViewEvent(CalendarEvent event, User user);

    void enforceEditEvent(CalendarEvent event, User user);

    void enforceDeleteEvent(CalendarEvent event, User user);

    void enforceManagePermissions(Calendar calendar, User user);

    void validateEventBelongsToCalendar(CalendarEvent event, Long calendarId);
}
