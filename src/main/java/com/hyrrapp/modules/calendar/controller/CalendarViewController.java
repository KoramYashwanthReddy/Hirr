package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.calendar.dto.CalendarEventDto;
import com.hyrrapp.modules.calendar.dto.CalendarEventFilterRequest;
import com.hyrrapp.modules.calendar.dto.TeamWorkloadResponse;
import com.hyrrapp.modules.calendar.entity.CalendarEventStatus;
import com.hyrrapp.modules.calendar.entity.CalendarEventType;
import com.hyrrapp.modules.calendar.entity.MeetingMode;
import com.hyrrapp.modules.calendar.service.CalendarViewService;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/calendars/views")
@RequiredArgsConstructor
public class CalendarViewController {

    private final CalendarViewService calendarViewService;

    @GetMapping("/events")
    public ResponseEntity<ApiResponse<List<CalendarEventDto>>> getUnifiedEvents(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end,
            @RequestParam(required = false) CalendarEventType type,
            @RequestParam(required = false) CalendarEventStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) InterviewRound interviewRound,
            @RequestParam(required = false) Long participantUserId,
            @RequestParam(required = false) MeetingMode meetingMode,
            @RequestParam(required = false) Boolean showDeclined,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarEventFilterRequest filterRequest = CalendarEventFilterRequest.builder()
                .start(start)
                .end(end)
                .type(type)
                .status(status)
                .search(search)
                .interviewRound(interviewRound)
                .participantUserId(participantUserId)
                .meetingMode(meetingMode)
                .showDeclined(showDeclined)
                .companyId(companyId)
                .build();

        List<CalendarEventDto> events = calendarViewService.getUnifiedEvents(filterRequest, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar view events retrieved successfully", events));
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<PageResponse<CalendarEventDto>>> searchEvents(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end,
            @RequestParam(required = false) CalendarEventType type,
            @RequestParam(required = false) CalendarEventStatus status,
            @RequestParam(required = false) Long companyId,
            @PageableDefault(size = 20, sort = "startTime", direction = Sort.Direction.ASC) Pageable pageable,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarEventFilterRequest filterRequest = CalendarEventFilterRequest.builder()
                .start(start)
                .end(end)
                .type(type)
                .status(status)
                .companyId(companyId)
                .build();

        PageResponse<CalendarEventDto> results = calendarViewService.searchEvents(
                q, filterRequest, pageable, userDetails.getUsername()
        );
        return ResponseEntity.ok(ApiResponse.success("Calendar events search results retrieved successfully", results));
    }

    @GetMapping("/workload")
    public ResponseEntity<ApiResponse<TeamWorkloadResponse>> getTeamWorkload(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        TeamWorkloadResponse workload = calendarViewService.getTeamWorkload(
                start, end, companyId, userDetails.getUsername()
        );
        return ResponseEntity.ok(ApiResponse.success("Team interview workload retrieved successfully", workload));
    }
}
