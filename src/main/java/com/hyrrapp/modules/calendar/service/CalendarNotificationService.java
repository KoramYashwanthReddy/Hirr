package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.calendar.dto.CalendarNotificationPreferenceDto;
import com.hyrrapp.modules.calendar.dto.CalendarReminderDto;
import com.hyrrapp.modules.calendar.dto.UpdateCalendarNotificationPreferenceRequest;
import com.hyrrapp.modules.calendar.entity.AttendanceStatus;
import com.hyrrapp.modules.calendar.entity.CalendarEvent;
import com.hyrrapp.modules.calendar.entity.CalendarParticipant;
import com.hyrrapp.modules.calendar.entity.CalendarParticipantStatus;
import com.hyrrapp.modules.interview.entity.Interview;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;

public interface CalendarNotificationService {

    void notifyEventCreated(CalendarEvent event);

    void notifyEventUpdated(CalendarEvent event);

    void notifyEventRescheduled(CalendarEvent event, LocalDateTime oldStart, LocalDateTime oldEnd, String reason);

    void notifyEventCancelled(CalendarEvent event, String reason);

    void notifyParticipantInvited(CalendarParticipant participant);

    void notifyInvitationResponse(CalendarParticipant participant, CalendarParticipantStatus status);

    void notifyAttendanceRecorded(CalendarParticipant participant, AttendanceStatus status);

    void notifyInterviewScheduled(Interview interview);

    void notifyInterviewRescheduled(Interview interview, LocalDateTime oldScheduledAt);

    void notifyInterviewCancelled(Interview interview, String reason);

    void scheduleDefaultReminders(CalendarEvent event);

    void scheduleInterviewReminders(Interview interview);

    void invalidateRemindersForEvent(Long eventId);

    void invalidateRemindersForUserAndEvent(Long userId, Long eventId);

    void invalidateRemindersForInterview(Long interviewId);

    PageResponse<CalendarReminderDto> getUserReminders(String userEmail, Pageable pageable);

    void cancelReminder(Long reminderId, String userEmail);

    CalendarNotificationPreferenceDto getNotificationPreferences(String userEmail);

    CalendarNotificationPreferenceDto updateNotificationPreferences(String userEmail, UpdateCalendarNotificationPreferenceRequest request);
}
