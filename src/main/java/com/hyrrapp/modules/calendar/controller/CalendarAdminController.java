package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.service.CalendarAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/v1/calendar/admin")
@RequiredArgsConstructor
public class CalendarAdminController {

    private final CalendarAdminService calendarAdminService;

    @GetMapping("/analytics")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<CalendarAnalyticsSummaryDto>> getCalendarAnalytics(
            @RequestParam(required = false, defaultValue = "LAST_30_DAYS") String timeRange,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        CalendarAnalyticsSummaryDto summary = calendarAdminService.getCalendarAnalytics(
                timeRange, startDate, endDate, companyId, userPrincipal.getUsername()
        );
        return ResponseEntity.ok(ApiResponse.success("Calendar analytics retrieved successfully", summary));
    }

    @GetMapping("/audit-logs")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<CalendarAuditLogDto>>> searchAuditLogs(
            @ModelAttribute CalendarAuditFilterRequest filter,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        PageResponse<CalendarAuditLogDto> page = calendarAdminService.searchAuditLogs(filter, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar audit logs retrieved successfully", page));
    }

    @GetMapping("/audit-logs/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CalendarAuditLogDto>> getAuditLogDetail(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        CalendarAuditLogDto logDto = calendarAdminService.getAuditLogDetail(id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Audit log detail retrieved successfully", logDto));
    }

    @GetMapping("/health")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CalendarIntegrationHealthDto>> getIntegrationHealth(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        CalendarIntegrationHealthDto health = calendarAdminService.getIntegrationHealth(companyId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar integration health retrieved successfully", health));
    }

    @GetMapping("/export/analytics")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<byte[]> exportAnalyticsCsv(
            @RequestParam(required = false, defaultValue = "LAST_30_DAYS") String timeRange,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        byte[] csvData = calendarAdminService.exportAnalyticsCsv(
                timeRange, startDate, endDate, companyId, userPrincipal.getUsername()
        );

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"calendar-analytics-export.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csvData);
    }

    @GetMapping("/export/audit-logs")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<byte[]> exportAuditLogsCsv(
            @ModelAttribute CalendarAuditFilterRequest filter,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        byte[] csvData = calendarAdminService.exportAuditLogsCsv(filter, userPrincipal.getUsername());

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"calendar-audit-logs-export.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csvData);
    }
}
