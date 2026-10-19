package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.calendar.dto.CalendarUserPreferenceDto;
import com.hyrrapp.modules.calendar.dto.UpdateCalendarPreferenceRequest;
import com.hyrrapp.modules.calendar.service.CalendarPreferenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/calendars/preferences")
@RequiredArgsConstructor
public class CalendarPreferenceController {

    private final CalendarPreferenceService calendarPreferenceService;

    @GetMapping
    public ResponseEntity<ApiResponse<CalendarUserPreferenceDto>> getPreferences(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarUserPreferenceDto preferences = calendarPreferenceService.getPreferences(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar preferences retrieved successfully", preferences));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<CalendarUserPreferenceDto>> updatePreferences(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody UpdateCalendarPreferenceRequest request
    ) {
        CalendarUserPreferenceDto updated = calendarPreferenceService.updatePreferences(userDetails.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("Calendar preferences updated successfully", updated));
    }

    @PatchMapping
    public ResponseEntity<ApiResponse<CalendarUserPreferenceDto>> patchPreferences(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody UpdateCalendarPreferenceRequest request
    ) {
        CalendarUserPreferenceDto updated = calendarPreferenceService.patchPreferences(userDetails.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("Calendar preferences patched successfully", updated));
    }

    @PostMapping("/reset")
    public ResponseEntity<ApiResponse<CalendarUserPreferenceDto>> resetPreferences(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarUserPreferenceDto reset = calendarPreferenceService.resetPreferences(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar preferences reset to default successfully", reset));
    }
}
