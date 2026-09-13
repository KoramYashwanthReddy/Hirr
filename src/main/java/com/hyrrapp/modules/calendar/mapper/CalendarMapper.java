package com.hyrrapp.modules.calendar.mapper;

import com.hyrrapp.modules.calendar.dto.CalendarConnectionResponse;
import com.hyrrapp.modules.calendar.dto.CalendarSyncResponse;
import com.hyrrapp.modules.calendar.entity.CalendarConnection;
import com.hyrrapp.modules.calendar.entity.ExternalCalendarEvent;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public final class CalendarMapper {

    private CalendarMapper() {
    }

    public static CalendarConnectionResponse toConnectionResponse(CalendarConnection connection) {
        if (connection == null) {
            return null;
        }

        return CalendarConnectionResponse.builder()
                .id(connection.getId())
                .provider(connection.getProvider())
                .providerAccountId(connection.getProviderAccountId())
                .status(connection.getStatus())
                .selectedCalendarId(connection.getSelectedCalendarId())
                .selectedCalendarName(connection.getSelectedCalendarName())
                .tokenExpiresAt(connection.getTokenExpiresAt())
                .lastSyncedAt(connection.getLastSyncedAt())
                .createdAt(connection.getCreatedAt())
                .build();
    }

    public static List<CalendarConnectionResponse> toConnectionResponseList(List<CalendarConnection> connections) {
        if (connections == null || connections.isEmpty()) {
            return Collections.emptyList();
        }

        return connections.stream()
                .map(CalendarMapper::toConnectionResponse)
                .collect(Collectors.toList());
    }

    public static CalendarSyncResponse toSyncResponse(ExternalCalendarEvent event) {
        if (event == null) {
            return null;
        }

        return CalendarSyncResponse.builder()
                .interviewId(event.getInterview() != null ? event.getInterview().getId() : null)
                .provider(event.getProvider())
                .externalEventId(event.getExternalEventId())
                .syncStatus(event.getSyncStatus())
                .lastSyncedAt(event.getLastSyncedAt())
                .failureReason(event.getFailureReason())
                .build();
    }
}
