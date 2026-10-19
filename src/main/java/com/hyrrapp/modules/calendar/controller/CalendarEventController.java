package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.service.CalendarEventService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/calendar-events")
@RequiredArgsConstructor
public class CalendarEventController {

    private final CalendarEventService calendarEventService;

    @GetMapping("/{eventId}")
    public ResponseEntity<ApiResponse<CalendarEventDto>> getEvent(
            @PathVariable Long eventId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarEventDto event = calendarEventService.getEvent(eventId, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar event retrieved successfully", event));
    }

    @PatchMapping("/{eventId}")
    public ResponseEntity<ApiResponse<CalendarEventDto>> patchEvent(
            @PathVariable Long eventId,
            @Valid @RequestBody UpdateCalendarEventRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarEventDto updated = calendarEventService.updateEvent(eventId, request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar event updated successfully", updated));
    }

    @PutMapping("/{eventId}")
    public ResponseEntity<ApiResponse<CalendarEventDto>> updateEvent(
            @PathVariable Long eventId,
            @Valid @RequestBody UpdateCalendarEventRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarEventDto updated = calendarEventService.updateEvent(eventId, request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar event updated successfully", updated));
    }

    @DeleteMapping("/{eventId}")
    public ResponseEntity<ApiResponse<Void>> deleteEvent(
            @PathVariable Long eventId,
            @RequestParam(required = false, defaultValue = "THIS_EVENT") String scope,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        calendarEventService.deleteEvent(eventId, scope, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar event deleted or cancelled successfully", null));
    }

    @PostMapping("/{eventId}/cancel")
    public ResponseEntity<ApiResponse<CalendarEventDto>> cancelEvent(
            @PathVariable Long eventId,
            @Valid @RequestBody(required = false) CancelCalendarEventRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CancelCalendarEventRequest effective = request != null ? request : new CancelCalendarEventRequest();
        CalendarEventDto cancelled = calendarEventService.cancelEvent(eventId, effective, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar event cancelled successfully", cancelled));
    }

    @PostMapping("/{eventId}/reschedule")
    public ResponseEntity<ApiResponse<CalendarEventDto>> rescheduleEvent(
            @PathVariable Long eventId,
            @Valid @RequestBody RescheduleCalendarEventRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarEventDto rescheduled = calendarEventService.rescheduleEvent(eventId, request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar event rescheduled successfully", rescheduled));
    }

    @GetMapping("/{eventId}/reschedule-history")
    public ResponseEntity<ApiResponse<List<CalendarEventRescheduleHistoryDto>>> getRescheduleHistory(
            @PathVariable Long eventId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<CalendarEventRescheduleHistoryDto> history = calendarEventService.getRescheduleHistory(eventId, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Reschedule history retrieved successfully", history));
    }

    @GetMapping("/{eventId}/attendance")
    public ResponseEntity<ApiResponse<List<EventAttendanceDto>>> getEventAttendance(
            @PathVariable Long eventId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<EventAttendanceDto> attendance = calendarEventService.getEventAttendance(eventId, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Event attendance retrieved successfully", attendance));
    }

    @PostMapping("/{eventId}/attendance/{participantId}")
    public ResponseEntity<ApiResponse<EventAttendanceDto>> recordAttendancePost(
            @PathVariable Long eventId,
            @PathVariable Long participantId,
            @Valid @RequestBody RecordAttendanceRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        EventAttendanceDto attendance = calendarEventService.recordAttendance(eventId, participantId, request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Attendance recorded successfully", attendance));
    }

    @PutMapping("/{eventId}/attendance/{participantId}")
    public ResponseEntity<ApiResponse<EventAttendanceDto>> recordAttendancePut(
            @PathVariable Long eventId,
            @PathVariable Long participantId,
            @Valid @RequestBody RecordAttendanceRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        EventAttendanceDto attendance = calendarEventService.recordAttendance(eventId, participantId, request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Attendance recorded successfully", attendance));
    }

    @PostMapping("/{eventId}/attendance/batch")
    public ResponseEntity<ApiResponse<List<EventAttendanceDto>>> batchRecordAttendance(
            @PathVariable Long eventId,
            @Valid @RequestBody BatchRecordAttendanceRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<EventAttendanceDto> attendance = calendarEventService.batchRecordAttendance(eventId, request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Batch attendance recorded successfully", attendance));
    }

    @GetMapping("/{eventId}/attendance/history")
    public ResponseEntity<ApiResponse<List<EventAttendanceHistoryDto>>> getAttendanceHistory(
            @PathVariable Long eventId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<EventAttendanceHistoryDto> history = calendarEventService.getAttendanceHistory(eventId, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Attendance history retrieved successfully", history));
    }

    @PostMapping("/{eventId}/rsvp")
    public ResponseEntity<ApiResponse<CalendarParticipantDto>> rsvpEvent(
            @PathVariable Long eventId,
            @Valid @RequestBody EventRsvpRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarParticipantDto response = calendarEventService.rsvpEvent(eventId, request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Event RSVP updated successfully", response));
    }

    @GetMapping("/{eventId}/participants")
    public ResponseEntity<ApiResponse<List<CalendarParticipantDto>>> getParticipants(
            @PathVariable Long eventId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<CalendarParticipantDto> participants = calendarEventService.getEventParticipants(eventId, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Event participants retrieved successfully", participants));
    }

    @GetMapping("/{eventId}/participants/summary")
    public ResponseEntity<ApiResponse<EventParticipantSummaryDto>> getParticipantSummary(
            @PathVariable Long eventId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        EventParticipantSummaryDto summary = calendarEventService.getEventParticipantSummary(eventId, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Event participant summary retrieved successfully", summary));
    }

    @PostMapping("/{eventId}/participants")
    public ResponseEntity<ApiResponse<CalendarParticipantDto>> addParticipant(
            @PathVariable Long eventId,
            @Valid @RequestBody CalendarParticipantRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarParticipantDto created = calendarEventService.addParticipant(eventId, request, userDetails.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Participant added successfully", created));
    }

    @DeleteMapping("/{eventId}/participants/{participantId}")
    public ResponseEntity<ApiResponse<Void>> removeParticipant(
            @PathVariable Long eventId,
            @PathVariable Long participantId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        calendarEventService.removeParticipant(eventId, participantId, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Participant removed successfully", null));
    }
}

