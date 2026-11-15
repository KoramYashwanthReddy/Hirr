package com.hyrrapp.modules.support.businesshours.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.businesshours.dto.*;
import com.hyrrapp.modules.support.businesshours.service.BusinessScheduleService;
import com.hyrrapp.modules.support.businesshours.service.BusinessTimeCalculationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/business-hours")
@RequiredArgsConstructor
public class BusinessHoursController {

    private final BusinessScheduleService businessScheduleService;
    private final BusinessTimeCalculationService businessTimeCalculationService;

    // --- Schedules ---

    @GetMapping("/schedules")
    @PreAuthorize("@supportSecurityEvaluator.canViewBusinessHours()")
    public ResponseEntity<List<BusinessScheduleDto>> listSchedules(
            @RequestParam(required = false) String tenantId) {
        return ResponseEntity.ok(businessScheduleService.listSchedules(tenantId));
    }

    @GetMapping("/schedules/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewBusinessHours()")
    public ResponseEntity<BusinessScheduleDto> getScheduleById(@PathVariable String id) {
        return businessScheduleService.getScheduleById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/schedules")
    @PreAuthorize("@supportSecurityEvaluator.canManageBusinessHours()")
    public ResponseEntity<BusinessScheduleDto> createSchedule(
            @RequestBody CreateScheduleRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        BusinessScheduleDto created = businessScheduleService.createSchedule(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/schedules/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canManageBusinessHours()")
    public ResponseEntity<BusinessScheduleDto> updateSchedule(
            @PathVariable String id,
            @RequestBody UpdateScheduleRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        return ResponseEntity.ok(businessScheduleService.updateSchedule(id, request, actor));
    }

    @PostMapping("/schedules/{id}/activate")
    @PreAuthorize("@supportSecurityEvaluator.canManageBusinessHours()")
    public ResponseEntity<BusinessScheduleDto> activateSchedule(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        return ResponseEntity.ok(businessScheduleService.activateSchedule(id, actor));
    }

    @PostMapping("/schedules/{id}/deactivate")
    @PreAuthorize("@supportSecurityEvaluator.canManageBusinessHours()")
    public ResponseEntity<BusinessScheduleDto> deactivateSchedule(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        return ResponseEntity.ok(businessScheduleService.deactivateSchedule(id, actor));
    }

    // --- Holiday Calendars ---

    @GetMapping("/calendars")
    @PreAuthorize("@supportSecurityEvaluator.canViewBusinessHours()")
    public ResponseEntity<List<HolidayCalendarDto>> listHolidayCalendars(
            @RequestParam(required = false) String tenantId) {
        return ResponseEntity.ok(businessScheduleService.listHolidayCalendars(tenantId));
    }

    @GetMapping("/calendars/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewBusinessHours()")
    public ResponseEntity<HolidayCalendarDto> getHolidayCalendarById(@PathVariable String id) {
        return businessScheduleService.getHolidayCalendarById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/calendars")
    @PreAuthorize("@supportSecurityEvaluator.canManageBusinessHours()")
    public ResponseEntity<HolidayCalendarDto> createHolidayCalendar(
            @RequestBody CreateCalendarRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        HolidayCalendarDto created = businessScheduleService.createHolidayCalendar(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/calendars/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canManageBusinessHours()")
    public ResponseEntity<HolidayCalendarDto> updateHolidayCalendar(
            @PathVariable String id,
            @RequestBody UpdateCalendarRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        return ResponseEntity.ok(businessScheduleService.updateHolidayCalendar(id, request, actor));
    }

    @PostMapping("/calendars/{id}/holidays")
    @PreAuthorize("@supportSecurityEvaluator.canManageBusinessHours()")
    public ResponseEntity<HolidayCalendarDto> addHoliday(
            @PathVariable String id,
            @RequestBody AddHolidayRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        return ResponseEntity.ok(businessScheduleService.addHoliday(id, request, actor));
    }

    @DeleteMapping("/calendars/{id}/holidays/{holidayId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageBusinessHours()")
    public ResponseEntity<HolidayCalendarDto> removeHoliday(
            @PathVariable String id,
            @PathVariable String holidayId,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        return ResponseEntity.ok(businessScheduleService.removeHoliday(id, holidayId, actor));
    }

    // --- Business Time Calculations ---

    @PostMapping("/calculate/preview")
    @PreAuthorize("@supportSecurityEvaluator.canViewBusinessHours()")
    public ResponseEntity<BusinessTimeCalculationResultDto> previewCalculation(
            @RequestBody BusinessTimeCalculationRequest request) {
        return ResponseEntity.ok(businessTimeCalculationService.previewCalculation(request));
    }
}
