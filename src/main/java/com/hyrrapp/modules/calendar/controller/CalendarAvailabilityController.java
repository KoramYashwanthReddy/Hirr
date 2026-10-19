package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.service.CalendarAvailabilityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/availability")
@RequiredArgsConstructor
public class CalendarAvailabilityController {

    private final CalendarAvailabilityService availabilityService;

    @GetMapping("/working-hours")
    public ResponseEntity<ApiResponse<WorkingHoursDto>> getMyWorkingHours(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        WorkingHoursDto result = availabilityService.getWorkingHours(null, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Working hours retrieved successfully", result));
    }

    @GetMapping("/working-hours/{userId}")
    public ResponseEntity<ApiResponse<WorkingHoursDto>> getUserWorkingHours(
            @PathVariable Long userId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        WorkingHoursDto result = availabilityService.getWorkingHours(userId, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("User working hours retrieved successfully", result));
    }

    @PutMapping("/working-hours")
    public ResponseEntity<ApiResponse<WorkingHoursDto>> updateMyWorkingHours(
            @Valid @RequestBody UpdateWorkingHoursRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        WorkingHoursDto result = availabilityService.updateWorkingHours(null, request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Working hours updated successfully", result));
    }

    @PutMapping("/working-hours/{userId}")
    public ResponseEntity<ApiResponse<WorkingHoursDto>> updateUserWorkingHours(
            @PathVariable Long userId,
            @Valid @RequestBody UpdateWorkingHoursRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        WorkingHoursDto result = availabilityService.updateWorkingHours(userId, request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("User working hours updated successfully", result));
    }

    @GetMapping("/exceptions")
    public ResponseEntity<ApiResponse<List<UserAvailabilityExceptionDto>>> getMyExceptions(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<UserAvailabilityExceptionDto> list = availabilityService.getExceptions(null, fromDate, toDate, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Availability exceptions retrieved successfully", list));
    }

    @GetMapping("/exceptions/{userId}")
    public ResponseEntity<ApiResponse<List<UserAvailabilityExceptionDto>>> getUserExceptions(
            @PathVariable Long userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<UserAvailabilityExceptionDto> list = availabilityService.getExceptions(userId, fromDate, toDate, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("User availability exceptions retrieved successfully", list));
    }

    @PostMapping("/exceptions")
    public ResponseEntity<ApiResponse<UserAvailabilityExceptionDto>> createMyException(
            @Valid @RequestBody CreateAvailabilityExceptionRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        UserAvailabilityExceptionDto result = availabilityService.createException(null, request, userDetails.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Availability exception created successfully", result));
    }

    @PostMapping("/exceptions/{userId}")
    public ResponseEntity<ApiResponse<UserAvailabilityExceptionDto>> createUserException(
            @PathVariable Long userId,
            @Valid @RequestBody CreateAvailabilityExceptionRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        UserAvailabilityExceptionDto result = availabilityService.createException(userId, request, userDetails.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("User availability exception created successfully", result));
    }

    @DeleteMapping("/exceptions/{exceptionId}")
    public ResponseEntity<ApiResponse<Void>> deleteException(
            @PathVariable Long exceptionId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        availabilityService.deleteException(exceptionId, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Availability exception deleted successfully", null));
    }

    @PostMapping("/conflicts/check")
    public ResponseEntity<ApiResponse<ConflictCheckResultDto>> checkConflicts(
            @Valid @RequestBody CheckConflictRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        ConflictCheckResultDto result = availabilityService.checkConflicts(request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Conflict check completed", result));
    }

    @PostMapping("/query")
    public ResponseEntity<ApiResponse<List<UserAvailabilityScheduleDto>>> queryAvailability(
            @Valid @RequestBody QueryAvailabilityRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<UserAvailabilityScheduleDto> schedules = availabilityService.queryAvailability(request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Availability schedules retrieved successfully", schedules));
    }

    @PostMapping("/slots/search")
    public ResponseEntity<ApiResponse<List<AvailabilityIntervalDto>>> searchAvailableSlots(
            @Valid @RequestBody QueryAvailabilityRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<AvailabilityIntervalDto> slots = availabilityService.findAvailableSlots(request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Available slots retrieved successfully", slots));
    }
}
