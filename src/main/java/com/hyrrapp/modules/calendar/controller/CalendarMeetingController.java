package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.calendar.dto.GenerateMeetingRequest;
import com.hyrrapp.modules.calendar.dto.MeetingDetailsDto;
import com.hyrrapp.modules.calendar.dto.MeetingProviderStatusDto;
import com.hyrrapp.modules.calendar.dto.UpdateMeetingRequest;
import com.hyrrapp.modules.calendar.dto.ValidateMeetingUrlRequest;
import com.hyrrapp.modules.calendar.dto.ValidateMeetingUrlResponse;
import com.hyrrapp.modules.calendar.service.CalendarMeetingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class CalendarMeetingController {

    private final CalendarMeetingService calendarMeetingService;

    @GetMapping("/api/v1/calendar/meetings/providers")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<MeetingProviderStatusDto>>> getMeetingProviders(
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        List<MeetingProviderStatusDto> providers = calendarMeetingService.getMeetingProviders(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Meeting providers retrieved successfully", providers));
    }

    @PostMapping("/api/v1/calendar/meetings/generate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<MeetingDetailsDto>> generateMeeting(
            @Valid @RequestBody GenerateMeetingRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        MeetingDetailsDto meeting = calendarMeetingService.generateMeeting(request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Meeting generated successfully", meeting));
    }

    @PostMapping("/api/v1/calendar/meetings/validate-url")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ValidateMeetingUrlResponse>> validateMeetingUrl(
            @Valid @RequestBody ValidateMeetingUrlRequest request
    ) {
        ValidateMeetingUrlResponse result = calendarMeetingService.validateMeetingUrl(request.getUrl());
        return ResponseEntity.ok(ApiResponse.success("URL validation evaluated", result));
    }

    @GetMapping("/api/v1/calendar/events/{eventId}/meeting")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<MeetingDetailsDto>> getEventMeetingDetails(
            @PathVariable Long eventId,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        MeetingDetailsDto details = calendarMeetingService.getEventMeetingDetails(eventId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Event meeting details retrieved successfully", details));
    }

    @PutMapping("/api/v1/calendar/events/{eventId}/meeting")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<MeetingDetailsDto>> updateEventMeetingDetails(
            @PathVariable Long eventId,
            @Valid @RequestBody UpdateMeetingRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        MeetingDetailsDto details = calendarMeetingService.updateEventMeetingDetails(eventId, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Event meeting details updated successfully", details));
    }

    @GetMapping({"/api/v1/calendar/interviews/{interviewId}/meeting", "/api/interviews/{interviewId}/meeting"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<MeetingDetailsDto>> getInterviewMeetingDetails(
            @PathVariable Long interviewId,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        MeetingDetailsDto details = calendarMeetingService.getInterviewMeetingDetails(interviewId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interview meeting details retrieved successfully", details));
    }

    @PutMapping({"/api/v1/calendar/interviews/{interviewId}/meeting", "/api/interviews/{interviewId}/meeting"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<MeetingDetailsDto>> updateInterviewMeetingDetails(
            @PathVariable Long interviewId,
            @Valid @RequestBody UpdateMeetingRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        MeetingDetailsDto details = calendarMeetingService.updateInterviewMeetingDetails(interviewId, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interview meeting details updated successfully", details));
    }
}
