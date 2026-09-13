package com.hyrrapp.modules.analytics.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.analytics.dto.AnalyticsFilterRequest;
import com.hyrrapp.modules.analytics.dto.MonthlyReportResponse;
import com.hyrrapp.modules.analytics.dto.PerformanceReportResponse;
import com.hyrrapp.modules.analytics.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/monthly")
    public ResponseEntity<ApiResponse<MonthlyReportResponse>> getMonthlyReport(
            @RequestParam int year,
            @RequestParam int month,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        MonthlyReportResponse response = reportService.getMonthlyReport(year, month, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Monthly report generated successfully", response));
    }

    @GetMapping("/performance")
    public ResponseEntity<ApiResponse<PerformanceReportResponse>> getPerformanceReport(
            @ModelAttribute AnalyticsFilterRequest filter,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        PerformanceReportResponse response = reportService.getPerformanceReport(filter, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Performance report generated successfully", response));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportApplicationsCsv(
            @ModelAttribute AnalyticsFilterRequest filter,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        byte[] csvData = reportService.exportApplicationsCsv(filter, userDetails.getUsername());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"applications-report.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csvData);
    }
}
