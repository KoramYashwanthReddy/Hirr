package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.entity.CalendarEventStatus;
import com.hyrrapp.modules.calendar.entity.CalendarEventType;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

public interface CalendarEventService {

    PageResponse<CalendarEventDto> listEvents(
            Long calendarId,
            LocalDateTime start,
            LocalDateTime end,
            CalendarEventType type,
            CalendarEventStatus status,
            Pageable pageable,
            String userEmail
    );

    List<CalendarEventDto> listEvents(Long calendarId, LocalDateTime start, LocalDateTime end, String userEmail);

    List<CalendarEventDto> listUnifiedEvents(LocalDateTime start, LocalDateTime end, String userEmail);

    PageResponse<CalendarEventDto> listUnifiedEvents(
            LocalDateTime start,
            LocalDateTime end,
            CalendarEventType type,
            CalendarEventStatus status,
            Pageable pageable,
            String userEmail
    );

    CalendarEventDto getEvent(Long eventId, String userEmail);

    CalendarEventDto createEvent(Long calendarId, CreateCalendarEventRequest request, String userEmail);

    CalendarEventDto updateEvent(Long eventId, UpdateCalendarEventRequest request, String userEmail);

    CalendarEventDto cancelEvent(Long eventId, CancelCalendarEventRequest request, String userEmail);

    void deleteEvent(Long eventId, String scope, String userEmail);

    void deleteEvent(Long eventId, String userEmail);

    CalendarParticipantDto rsvpEvent(Long eventId, EventRsvpRequest request, String userEmail);

    List<CalendarParticipantDto> getEventParticipants(Long eventId, String userEmail);

    EventParticipantSummaryDto getEventParticipantSummary(Long eventId, String userEmail);

    CalendarEventDto rescheduleEvent(Long eventId, RescheduleCalendarEventRequest request, String userEmail);

    List<CalendarEventRescheduleHistoryDto> getRescheduleHistory(Long eventId, String userEmail);

    List<EventAttendanceDto> getEventAttendance(Long eventId, String userEmail);

    EventAttendanceDto recordAttendance(Long eventId, Long participantId, RecordAttendanceRequest request, String userEmail);

    List<EventAttendanceDto> batchRecordAttendance(Long eventId, BatchRecordAttendanceRequest request, String userEmail);

    List<EventAttendanceHistoryDto> getAttendanceHistory(Long eventId, String userEmail);

    CalendarParticipantDto addParticipant(Long eventId, CalendarParticipantRequest request, String userEmail);

    void removeParticipant(Long eventId, Long participantId, String userEmail);
}
