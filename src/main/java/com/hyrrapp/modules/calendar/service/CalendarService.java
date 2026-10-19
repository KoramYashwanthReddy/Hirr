package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.entity.CalendarScope;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

public interface CalendarService {

    CalendarDto getOrCreatePrimaryCalendar(String userEmail);

    List<CalendarDto> listAccessibleCalendars(String userEmail);

    PageResponse<CalendarDto> listCalendars(CalendarScope scope, Boolean active, Pageable pageable, String userEmail);

    CalendarDto getCalendar(Long calendarId, String userEmail);

    CalendarDto createCalendar(CreateCalendarRequest request, String userEmail);

    CalendarDto updateCalendar(Long calendarId, UpdateCalendarRequest request, String userEmail);

    void deleteCalendar(Long calendarId, String userEmail);

    List<CalendarEventDto> listEvents(Long calendarId, LocalDateTime start, LocalDateTime end, String userEmail);

    List<CalendarEventDto> listUnifiedEvents(LocalDateTime start, LocalDateTime end, String userEmail);

    CalendarEventDto getEvent(Long eventId, String userEmail);

    CalendarEventDto createEvent(Long calendarId, CreateCalendarEventRequest request, String userEmail);

    CalendarEventDto updateEvent(Long eventId, UpdateCalendarEventRequest request, String userEmail);

    void deleteEvent(Long eventId, String userEmail);

    CalendarParticipantDto rsvpEvent(Long eventId, EventRsvpRequest request, String userEmail);

    CalendarOverviewResponse getOverview(String userEmail);

    List<CalendarPermissionDto> getCalendarPermissions(Long calendarId, String userEmail);

    CalendarPermissionDto grantCalendarPermission(Long calendarId, GrantCalendarPermissionRequest request, String userEmail);

    void revokeCalendarPermission(Long calendarId, Long permissionId, String userEmail);
}
