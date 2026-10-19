package com.hyrrapp.modules.calendar.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CalendarOverviewResponse {
    private CalendarDto primaryCalendar;
    private int totalCalendars;
    private long upcomingEventCount;
    private String userRole;
    private String userTimezone;
    @Builder.Default
    private List<String> supportedScopes = new ArrayList<>();
    @Builder.Default
    private List<String> connectedProviders = new ArrayList<>();
    @Builder.Default
    private List<CalendarDto> accessibleCalendars = new ArrayList<>();
}
