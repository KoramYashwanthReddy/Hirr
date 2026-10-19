package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.calendar.dto.CalendarNotificationPreferenceDto;
import com.hyrrapp.modules.calendar.dto.CalendarReminderDto;
import com.hyrrapp.modules.calendar.dto.UpdateCalendarNotificationPreferenceRequest;
import com.hyrrapp.modules.calendar.service.CalendarNotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/v1/calendar", "/api/calendar"})
@RequiredArgsConstructor
@Slf4j
public class CalendarNotificationController {

    private final CalendarNotificationService calendarNotificationService;

    @GetMapping("/reminders")
    public ResponseEntity<ApiResponse<PageResponse<CalendarReminderDto>>> getUserReminders(
            @AuthenticationPrincipal UserPrincipal principal,
            @PageableDefault(size = 20) Pageable pageable) {
        PageResponse<CalendarReminderDto> reminders = calendarNotificationService.getUserReminders(principal.getUsername(), pageable);
        return ResponseEntity.ok(ApiResponse.success("User reminders retrieved successfully", reminders));
    }

    @DeleteMapping("/reminders/{id}")
    public ResponseEntity<ApiResponse<Void>> cancelReminder(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        calendarNotificationService.cancelReminder(id, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Reminder cancelled successfully", null));
    }

    @GetMapping("/preferences/notifications")
    public ResponseEntity<ApiResponse<CalendarNotificationPreferenceDto>> getNotificationPreferences(
            @AuthenticationPrincipal UserPrincipal principal) {
        CalendarNotificationPreferenceDto preferences = calendarNotificationService.getNotificationPreferences(principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar notification preferences retrieved", preferences));
    }

    @PutMapping("/preferences/notifications")
    public ResponseEntity<ApiResponse<CalendarNotificationPreferenceDto>> updateNotificationPreferences(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UpdateCalendarNotificationPreferenceRequest request) {
        CalendarNotificationPreferenceDto updated = calendarNotificationService.updateNotificationPreferences(principal.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("Calendar notification preferences updated", updated));
    }
}
