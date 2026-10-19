package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.entity.CalendarEventStatus;
import com.hyrrapp.modules.calendar.entity.CalendarEventType;
import com.hyrrapp.modules.calendar.entity.CalendarScope;
import com.hyrrapp.modules.calendar.entity.MeetingMode;
import com.hyrrapp.modules.calendar.service.CalendarEventService;
import com.hyrrapp.modules.calendar.service.CalendarService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/calendars")
@RequiredArgsConstructor
public class CalendarCoreController {

    private final CalendarService calendarService;
    private final CalendarEventService calendarEventService;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<CalendarOverviewResponse>> getOverview(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarOverviewResponse overview = calendarService.getOverview(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar overview retrieved successfully", overview));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<CalendarDto>>> listCalendars(
            @RequestParam(required = false) CalendarScope scope,
            @RequestParam(required = false) Boolean active,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        PageResponse<CalendarDto> calendars = calendarService.listCalendars(scope, active, pageable, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendars retrieved successfully", calendars));
    }

    @GetMapping("/primary")
    public ResponseEntity<ApiResponse<CalendarDto>> getPrimaryCalendar(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarDto primary = calendarService.getOrCreatePrimaryCalendar(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Primary calendar retrieved successfully", primary));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CalendarDto>> getCalendar(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarDto calendar = calendarService.getCalendar(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar retrieved successfully", calendar));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CalendarDto>> createCalendar(
            @Valid @RequestBody CreateCalendarRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarDto created = calendarService.createCalendar(request, userDetails.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Calendar created successfully", created));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<CalendarDto>> patchCalendar(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCalendarRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarDto updated = calendarService.updateCalendar(id, request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar updated successfully", updated));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<CalendarDto>> updateCalendar(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCalendarRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarDto updated = calendarService.updateCalendar(id, request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar updated successfully", updated));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteCalendar(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        calendarService.deleteCalendar(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar deleted successfully", null));
    }

    @GetMapping("/{id}/events")
    public ResponseEntity<ApiResponse<PageResponse<CalendarEventDto>>> listEvents(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end,
            @RequestParam(required = false) CalendarEventType type,
            @RequestParam(required = false) CalendarEventStatus status,
            @PageableDefault(size = 50, sort = "startTime", direction = Sort.Direction.ASC) Pageable pageable,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        PageResponse<CalendarEventDto> events = calendarEventService.listEvents(
                id, start, end, type, status, pageable, userDetails.getUsername()
        );
        return ResponseEntity.ok(ApiResponse.success("Calendar events retrieved successfully", events));
    }

    @GetMapping("/events")
    public ResponseEntity<ApiResponse<List<CalendarEventDto>>> listUnifiedEvents(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end,
            @RequestParam(required = false) CalendarEventType type,
            @RequestParam(required = false) CalendarEventStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) com.hyrrapp.modules.interview.entity.InterviewRound interviewRound,
            @RequestParam(required = false) Long participantUserId,
            @RequestParam(required = false) MeetingMode meetingMode,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<CalendarEventDto> events = calendarEventService.listUnifiedEvents(start, end, userDetails.getUsername());
        if (type != null) {
            events = events.stream().filter(e -> e.getEventType() == type).toList();
        }
        if (status != null) {
            events = events.stream().filter(e -> e.getStatus() == status).toList();
        }
        if (interviewRound != null) {
            events = events.stream().filter(e -> e.getInterviewRound() == interviewRound).toList();
        }
        if (meetingMode != null) {
            events = events.stream().filter(e -> e.getMeetingMode() == meetingMode).toList();
        }
        if (search != null && !search.trim().isEmpty()) {
            String term = search.trim().toLowerCase();
            events = events.stream().filter(e ->
                    (e.getTitle() != null && e.getTitle().toLowerCase().contains(term)) ||
                    (e.getDescription() != null && e.getDescription().toLowerCase().contains(term)) ||
                    (e.getLocation() != null && e.getLocation().toLowerCase().contains(term)) ||
                    (e.getCandidateName() != null && e.getCandidateName().toLowerCase().contains(term))
            ).toList();
        }
        return ResponseEntity.ok(ApiResponse.success("Unified calendar events retrieved successfully", events));
    }

    @PostMapping("/{id}/events")
    public ResponseEntity<ApiResponse<CalendarEventDto>> createEvent(
            @PathVariable Long id,
            @Valid @RequestBody CreateCalendarEventRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarEventDto event = calendarEventService.createEvent(id, request, userDetails.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Calendar event created successfully", event));
    }

    @GetMapping("/events/{eventId}")
    public ResponseEntity<ApiResponse<CalendarEventDto>> getEvent(
            @PathVariable Long eventId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarEventDto event = calendarEventService.getEvent(eventId, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar event retrieved successfully", event));
    }

    @PatchMapping("/events/{eventId}")
    public ResponseEntity<ApiResponse<CalendarEventDto>> patchEvent(
            @PathVariable Long eventId,
            @Valid @RequestBody UpdateCalendarEventRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarEventDto updated = calendarEventService.updateEvent(eventId, request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar event updated successfully", updated));
    }

    @PutMapping("/events/{eventId}")
    public ResponseEntity<ApiResponse<CalendarEventDto>> updateEvent(
            @PathVariable Long eventId,
            @Valid @RequestBody UpdateCalendarEventRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarEventDto updated = calendarEventService.updateEvent(eventId, request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar event updated successfully", updated));
    }

    @DeleteMapping("/events/{eventId}")
    public ResponseEntity<ApiResponse<Void>> deleteEvent(
            @PathVariable Long eventId,
            @RequestParam(required = false, defaultValue = "THIS_EVENT") String scope,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        calendarEventService.deleteEvent(eventId, scope, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar event deleted or cancelled successfully", null));
    }

    @PostMapping("/events/{eventId}/cancel")
    public ResponseEntity<ApiResponse<CalendarEventDto>> cancelEvent(
            @PathVariable Long eventId,
            @Valid @RequestBody(required = false) com.hyrrapp.modules.calendar.dto.CancelCalendarEventRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        com.hyrrapp.modules.calendar.dto.CancelCalendarEventRequest effective = request != null ? request : new com.hyrrapp.modules.calendar.dto.CancelCalendarEventRequest();
        CalendarEventDto cancelled = calendarEventService.cancelEvent(eventId, effective, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar event cancelled successfully", cancelled));
    }


    @PostMapping("/events/{eventId}/rsvp")
    public ResponseEntity<ApiResponse<CalendarParticipantDto>> rsvpEvent(
            @PathVariable Long eventId,
            @Valid @RequestBody EventRsvpRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarParticipantDto response = calendarEventService.rsvpEvent(eventId, request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("RSVP updated successfully", response));
    }

    @GetMapping("/{id}/permissions")
    public ResponseEntity<ApiResponse<List<CalendarPermissionDto>>> getPermissions(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<CalendarPermissionDto> permissions = calendarService.getCalendarPermissions(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar permissions retrieved successfully", permissions));
    }

    @PostMapping("/{id}/permissions")
    public ResponseEntity<ApiResponse<CalendarPermissionDto>> grantPermission(
            @PathVariable Long id,
            @Valid @RequestBody GrantCalendarPermissionRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarPermissionDto permission = calendarService.grantCalendarPermission(id, request, userDetails.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Calendar permission granted successfully", permission));
    }

    @DeleteMapping("/{id}/permissions/{permissionId}")
    public ResponseEntity<ApiResponse<Void>> revokePermission(
            @PathVariable Long id,
            @PathVariable Long permissionId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        calendarService.revokeCalendarPermission(id, permissionId, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar permission revoked successfully", null));
    }
}
