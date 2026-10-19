package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.service.CalendarAnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@RestController
@RequestMapping({"/api/v1/calendar/analytics", "/api/calendar/analytics"})
@RequiredArgsConstructor
public class CalendarAnalyticsController {

    private final CalendarAnalyticsService calendarAnalyticsService;

    @GetMapping({"/overview", "/summary"})
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
    public ResponseEntity<ApiResponse<CalendarBiOverviewDto>> getOverview(
            @ModelAttribute CalendarAnalyticsFilter filter,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        CalendarBiOverviewDto overview = calendarAnalyticsService.getBiOverview(filter, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar BI overview retrieved successfully", overview));
    }

    @GetMapping("/trends")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
    public ResponseEntity<ApiResponse<List<CalendarTrendPointDto>>> getTrends(
            @ModelAttribute CalendarAnalyticsFilter filter,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        List<CalendarTrendPointDto> trends = calendarAnalyticsService.getTrends(filter, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar trends retrieved successfully", trends));
    }

    @GetMapping("/workload")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
    public ResponseEntity<ApiResponse<List<InterviewerWorkloadDto>>> getInterviewerWorkload(
            @ModelAttribute CalendarAnalyticsFilter filter,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        List<InterviewerWorkloadDto> workload = calendarAnalyticsService.getInterviewerWorkload(filter, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interviewer workload analytics retrieved successfully", workload));
    }

    @GetMapping("/efficiency")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
    public ResponseEntity<ApiResponse<CalendarEfficiencyMetricsDto>> getEfficiencyMetrics(
            @ModelAttribute CalendarAnalyticsFilter filter,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        CalendarEfficiencyMetricsDto efficiency = calendarAnalyticsService.getEfficiencyMetrics(filter, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar scheduling efficiency metrics retrieved successfully", efficiency));
    }

    @GetMapping("/operations")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<CalendarOperationalHealthDto>> getOperationalHealth(
            @ModelAttribute CalendarAnalyticsFilter filter,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        CalendarOperationalHealthDto health = calendarAnalyticsService.getOperationalHealth(filter, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar operational health retrieved successfully", health));
    }

    @GetMapping("/reports")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
    public ResponseEntity<ApiResponse<PageResponse<CalendarDetailedReportRowDto>>> getDetailedReport(
            @ModelAttribute CalendarAnalyticsFilter filter,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        PageResponse<CalendarDetailedReportRowDto> report = calendarAnalyticsService.getDetailedReport(filter, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar detailed report retrieved successfully", report));
    }

    @GetMapping("/export")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<byte[]> exportReportCsv(
            @ModelAttribute CalendarAnalyticsFilter filter,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        byte[] csvData = calendarAnalyticsService.exportReportCsv(filter, userPrincipal.getUsername());
        String filename = "calendar-analytics-report-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".csv";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csvData);
    }

    @GetMapping("/metadata")
    public ResponseEntity<ApiResponse<List<CalendarMetricDefinitionDto>>> getMetricDefinitions() {
        List<CalendarMetricDefinitionDto> definitions = calendarAnalyticsService.getMetricDefinitions();
        return ResponseEntity.ok(ApiResponse.success("Calendar metric definitions retrieved successfully", definitions));
    }
}
