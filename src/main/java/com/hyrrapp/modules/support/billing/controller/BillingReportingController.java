package com.hyrrapp.modules.support.billing.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.*;
import com.hyrrapp.modules.support.billing.service.BillingReportingService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/support/billing/reports")
@RequiredArgsConstructor
public class BillingReportingController {

    private final BillingReportingService reportingService;

    @GetMapping("/operational-summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewBillingReports()")
    public ResponseEntity<OperationalCaseSummaryDto> getOperationalCaseSummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(required = false) String caseCategory,
            @RequestParam(required = false) String status,
            @AuthenticationPrincipal UserPrincipal principal) {
        ReportFilterDto filter = ReportFilterDto.builder()
                .startDate(startDate)
                .endDate(endDate)
                .caseCategory(caseCategory)
                .status(status)
                .build();
        return ResponseEntity.ok(reportingService.getOperationalCaseSummary(filter, principal));
    }

    @GetMapping("/resolution-performance")
    @PreAuthorize("@supportSecurityEvaluator.canViewBillingReports()")
    public ResponseEntity<ResolutionPerformanceDto> getResolutionPerformance(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @AuthenticationPrincipal UserPrincipal principal) {
        ReportFilterDto filter = ReportFilterDto.builder()
                .startDate(startDate)
                .endDate(endDate)
                .build();
        return ResponseEntity.ok(reportingService.getResolutionPerformanceMetrics(filter, principal));
    }

    @GetMapping("/financial-outcomes")
    @PreAuthorize("@supportSecurityEvaluator.canViewBillingReports()")
    public ResponseEntity<FinancialCaseOutcomesDto> getFinancialCaseOutcomes(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @AuthenticationPrincipal UserPrincipal principal) {
        ReportFilterDto filter = ReportFilterDto.builder()
                .startDate(startDate)
                .endDate(endDate)
                .build();
        return ResponseEntity.ok(reportingService.getFinancialCaseOutcomes(filter, principal));
    }

    @GetMapping("/financial-amounts")
    @PreAuthorize("@supportSecurityEvaluator.canViewBillingReports()")
    public ResponseEntity<List<FinancialAmountSummaryDto>> getFinancialAmountSummaries(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @AuthenticationPrincipal UserPrincipal principal) {
        ReportFilterDto filter = ReportFilterDto.builder()
                .startDate(startDate)
                .endDate(endDate)
                .build();
        return ResponseEntity.ok(reportingService.getFinancialAmountSummaries(filter, principal));
    }

    @GetMapping("/export")
    @PreAuthorize("@supportSecurityEvaluator.canExportBillingReports()")
    public ResponseEntity<byte[]> exportReport(
            @RequestParam(defaultValue = "OPERATIONAL_SUMMARY") String reportType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @AuthenticationPrincipal UserPrincipal principal) {
        ReportFilterDto filter = ReportFilterDto.builder()
                .startDate(startDate)
                .endDate(endDate)
                .build();
        byte[] csv = reportingService.exportReportToCsv(filter, reportType, principal);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv; charset=UTF-8"));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("billing-" + reportType.toLowerCase() + "-" + System.currentTimeMillis() + ".csv")
                .build());

        return new ResponseEntity<>(csv, headers, HttpStatus.OK);
    }
}
