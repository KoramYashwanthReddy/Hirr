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
}
