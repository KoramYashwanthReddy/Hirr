package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.modules.calendar.dto.CalendarConnectionResponse;
import com.hyrrapp.modules.calendar.dto.CalendarInfoResponse;
import com.hyrrapp.modules.calendar.dto.CalendarSyncResponse;
import com.hyrrapp.modules.calendar.dto.SelectCalendarRequest;
import com.hyrrapp.modules.interview.entity.Interview;

import java.util.List;

public interface CalendarIntegrationService {

    List<CalendarConnectionResponse> getConnections(String userEmail);

    void disconnect(Long connectionId, String userEmail);

    List<CalendarInfoResponse> listCalendars(Long connectionId, String userEmail);

    CalendarConnectionResponse selectCalendar(Long connectionId, SelectCalendarRequest request, String userEmail);

    CalendarSyncResponse syncInterview(Long interviewId, String userEmail);

    CalendarSyncResponse getInterviewSyncStatus(Long interviewId, String userEmail);

    String generateIcs(Long interviewId, String userEmail);

    void updateInterviewEvent(Interview interview);

    void cancelInterviewEvent(Interview interview);
}
