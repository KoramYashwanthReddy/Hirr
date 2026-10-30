package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.modules.calendar.dto.CalendarConnectionResponse;
import com.hyrrapp.modules.calendar.dto.CalendarInfoResponse;
import com.hyrrapp.modules.calendar.dto.CalendarSyncHistoryDto;
import com.hyrrapp.modules.calendar.dto.CalendarSyncResponse;
import com.hyrrapp.modules.calendar.dto.SelectCalendarRequest;
import com.hyrrapp.modules.calendar.dto.UpdateConnectionSettingsRequest;
import com.hyrrapp.modules.calendar.entity.CalendarEvent;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import com.hyrrapp.modules.interview.entity.Interview;

import java.util.List;
import java.util.Map;

public interface CalendarIntegrationService {

    List<CalendarConnectionResponse> getConnections(String userEmail);

    void disconnect(Long connectionId, String userEmail);

    List<CalendarInfoResponse> listCalendars(Long connectionId, String userEmail);

    CalendarConnectionResponse selectCalendar(Long connectionId, SelectCalendarRequest request, String userEmail);

    CalendarConnectionResponse updateConnectionSettings(Long connectionId, UpdateConnectionSettingsRequest request, String userEmail);

    CalendarSyncResponse syncInterview(Long interviewId, String userEmail);

    CalendarSyncResponse getInterviewSyncStatus(Long interviewId, String userEmail);

    CalendarSyncResponse syncEvent(Long eventId, String userEmail);

    CalendarSyncResponse getEventSyncStatus(Long eventId, String userEmail);

    String generateIcs(Long interviewId, String userEmail);

    String generateEventIcs(Long eventId, String userEmail);

    void updateInterviewEvent(Interview interview);

    void updateInterviewEvent(Long interviewId);

    void cancelInterviewEvent(Interview interview);

    void cancelInterviewEvent(Long interviewId);

    void updateCalendarEvent(CalendarEvent event);

    void cancelCalendarEvent(CalendarEvent event);

    CalendarSyncHistoryDto triggerSync(Long connectionId, String userEmail);

    List<CalendarSyncHistoryDto> getSyncHistory(Long connectionId, String userEmail);

    List<CalendarSyncHistoryDto> getUserSyncHistory(String userEmail);

    com.hyrrapp.modules.calendar.dto.RetryFailedSyncResponse retryFailedSyncs(String userEmail);

    void handleInboundWebhook(CalendarProvider provider, String payload, Map<String, String> headers);
}
