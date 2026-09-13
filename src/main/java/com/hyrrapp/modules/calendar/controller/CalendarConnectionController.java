package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.calendar.dto.CalendarConnectionResponse;
import com.hyrrapp.modules.calendar.dto.CalendarInfoResponse;
import com.hyrrapp.modules.calendar.dto.OAuthConnectResponse;
import com.hyrrapp.modules.calendar.dto.SelectCalendarRequest;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import com.hyrrapp.modules.calendar.service.CalendarIntegrationService;
import com.hyrrapp.modules.calendar.service.CalendarOAuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/calendar")
@RequiredArgsConstructor
public class CalendarConnectionController {

    private final CalendarIntegrationService calendarIntegrationService;
    private final CalendarOAuthService calendarOAuthService;

    @GetMapping("/connections")
    public ResponseEntity<ApiResponse<List<CalendarConnectionResponse>>> getConnections(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<CalendarConnectionResponse> responses = calendarIntegrationService.getConnections(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar connections retrieved successfully", responses));
    }

    @DeleteMapping("/connections/{id}")
    public ResponseEntity<ApiResponse<Void>> disconnect(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        calendarIntegrationService.disconnect(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar connection disconnected successfully", null));
    }

    @GetMapping("/connections/{id}/calendars")
    public ResponseEntity<ApiResponse<List<CalendarInfoResponse>>> listCalendars(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<CalendarInfoResponse> responses = calendarIntegrationService.listCalendars(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Available calendars retrieved successfully", responses));
    }

    @PostMapping("/connections/{id}/select-calendar")
    public ResponseEntity<ApiResponse<CalendarConnectionResponse>> selectCalendar(
            @PathVariable Long id,
            @Valid @RequestBody SelectCalendarRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarConnectionResponse response = calendarIntegrationService.selectCalendar(id, request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar selected successfully", response));
    }

    @GetMapping("/{provider}/connect")
    public ResponseEntity<ApiResponse<OAuthConnectResponse>> initiateConnect(
            @PathVariable CalendarProvider provider,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        OAuthConnectResponse response = calendarOAuthService.initiateOAuth(provider, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("OAuth authorization URL generated", response));
    }

    @GetMapping("/{provider}/callback")
    public ResponseEntity<ApiResponse<CalendarConnectionResponse>> handleCallback(
            @PathVariable CalendarProvider provider,
            @RequestParam String code,
            @RequestParam String state
    ) {
        CalendarConnectionResponse response = calendarOAuthService.handleCallback(provider, code, state);
        return ResponseEntity.ok(ApiResponse.success("Calendar provider connected successfully", response));
    }
}
