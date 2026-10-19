package com.hyrrapp.modules.calendar.mapper;

import com.hyrrapp.modules.calendar.dto.CalendarConnectionResponse;
import com.hyrrapp.modules.calendar.dto.CalendarSyncResponse;
import com.hyrrapp.modules.calendar.entity.CalendarConnection;
import com.hyrrapp.modules.calendar.entity.CalendarConnectionStatus;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import com.hyrrapp.modules.calendar.entity.CalendarSyncStatus;
import com.hyrrapp.modules.calendar.entity.ExternalCalendarEvent;
import com.hyrrapp.modules.interview.entity.Interview;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CalendarMapperTest {

    @Test
    @DisplayName("CalendarMapper: should map CalendarConnection entity to CalendarConnectionResponse DTO")
    void testToConnectionResponse() {
        LocalDateTime now = LocalDateTime.now();
        CalendarConnection connection = CalendarConnection.builder()
                .id(1L)
                .provider(CalendarProvider.GOOGLE)
                .providerAccountId("user@gmail.com")
                .status(CalendarConnectionStatus.CONNECTED)
                .selectedCalendarId("primary")
                .selectedCalendarName("Primary Calendar")
                .tokenExpiresAt(now.plusHours(1))
                .lastSyncedAt(now)
                .createdAt(now)
                .build();

        CalendarConnectionResponse response = CalendarMapper.toConnectionResponse(connection);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getProvider()).isEqualTo(CalendarProvider.GOOGLE);
        assertThat(response.getProviderAccountId()).isEqualTo("user@gmail.com");
        assertThat(response.getStatus()).isEqualTo(CalendarConnectionStatus.CONNECTED);
        assertThat(response.getSelectedCalendarId()).isEqualTo("primary");
        assertThat(response.getSelectedCalendarName()).isEqualTo("Primary Calendar");
    }

    @Test
    @DisplayName("CalendarMapper: should handle null and empty lists")
    void testNullAndEmptyList() {
        assertThat(CalendarMapper.toConnectionResponse(null)).isNull();
        assertThat(CalendarMapper.toConnectionResponseList(null)).isEmpty();
        assertThat(CalendarMapper.toConnectionResponseList(Collections.emptyList())).isEmpty();
    }

    @Test
    @DisplayName("CalendarMapper: should map ExternalCalendarEvent entity to CalendarSyncResponse DTO")
    void testToSyncResponse() {
        LocalDateTime now = LocalDateTime.now();
        Interview interview = Interview.builder().id(25L).build();
        ExternalCalendarEvent event = ExternalCalendarEvent.builder()
                .id(100L)
                .interview(interview)
                .provider(CalendarProvider.MICROSOFT)
                .externalEventId("ms-event-999")
                .syncStatus(CalendarSyncStatus.SYNCED)
                .lastSyncedAt(now)
                .failureReason(null)
                .build();

        CalendarSyncResponse response = CalendarMapper.toSyncResponse(event);

        assertThat(response).isNotNull();
        assertThat(response.getInterviewId()).isEqualTo(25L);
        assertThat(response.getProvider()).isEqualTo(CalendarProvider.MICROSOFT);
        assertThat(response.getExternalEventId()).isEqualTo("ms-event-999");
        assertThat(response.getSyncStatus()).isEqualTo(CalendarSyncStatus.SYNCED);
        assertThat(response.getLastSyncedAt()).isEqualTo(now);
    }

    @Test
    @DisplayName("CalendarMapper: should map CalendarEvent with Interview recruitment details to CalendarEventDto")
    void testToEventDtoWithRecruitmentInterview() {
        LocalDateTime start = LocalDateTime.now().plusDays(1);
        LocalDateTime end = start.plusHours(1);

        com.hyrrapp.modules.auth.entity.User candidate = com.hyrrapp.modules.auth.entity.User.builder()
                .id(42L)
                .name("Alice Wonder")
                .email("alice@wonder.org")
                .build();

        com.hyrrapp.modules.application.entity.JobApplication application = com.hyrrapp.modules.application.entity.JobApplication.builder()
                .id(101L)
                .user(candidate)
                .jobTitle("Principal Cloud Engineer")
                .companyName("Cloud Corp")
                .build();

        Interview interview = Interview.builder()
                .id(202L)
                .application(application)
                .round(com.hyrrapp.modules.interview.entity.InterviewRound.TECHNICAL)
                .interviewType(com.hyrrapp.modules.interview.entity.InterviewType.VIDEO)
                .scheduledAt(start)
                .durationMinutes(60)
                .location("Online")
                .meetingLink("https://meet.google.com/test-link")
                .build();

        com.hyrrapp.modules.calendar.entity.Calendar calendar = com.hyrrapp.modules.calendar.entity.Calendar.builder()
                .id(5L)
                .name("Interviews")
                .color("#4F46E5")
                .build();

        com.hyrrapp.modules.calendar.entity.CalendarEvent event = com.hyrrapp.modules.calendar.entity.CalendarEvent.builder()
                .id(303L)
                .calendar(calendar)
                .title("Interview: Alice Wonder - Principal Cloud Engineer")
                .eventType(com.hyrrapp.modules.calendar.entity.CalendarEventType.INTERVIEW)
                .startTime(start)
                .endTime(end)
                .interview(interview)
                .location("Online")
                .meetingLink("https://meet.google.com/test-link")
                .build();

        com.hyrrapp.modules.calendar.dto.CalendarEventDto dto = CalendarMapper.toEventDto(event);

        assertThat(dto).isNotNull();
        assertThat(dto.getId()).isEqualTo(303L);
        assertThat(dto.getInterviewId()).isEqualTo(202L);
        assertThat(dto.getInterviewRound()).isEqualTo(com.hyrrapp.modules.interview.entity.InterviewRound.TECHNICAL);
        assertThat(dto.getApplicationId()).isEqualTo(101L);
        assertThat(dto.getJobTitle()).isEqualTo("Principal Cloud Engineer");
        assertThat(dto.getCompanyName()).isEqualTo("Cloud Corp");
        assertThat(dto.getCandidateName()).isEqualTo("Alice Wonder");
        assertThat(dto.getCandidateEmail()).isEqualTo("alice@wonder.org");
    }
}
