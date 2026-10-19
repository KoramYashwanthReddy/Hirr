package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.calendar.dto.CalendarEventDto;
import com.hyrrapp.modules.calendar.dto.CalendarEventFilterRequest;
import com.hyrrapp.modules.calendar.dto.TeamWorkloadResponse;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

public interface CalendarViewService {

    List<CalendarEventDto> getUnifiedEvents(CalendarEventFilterRequest filterRequest, String userEmail);

    PageResponse<CalendarEventDto> searchEvents(String query, CalendarEventFilterRequest filterRequest, Pageable pageable, String userEmail);

    TeamWorkloadResponse getTeamWorkload(LocalDateTime start, LocalDateTime end, Long companyId, String userEmail);
}
