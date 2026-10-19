package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.security.VerificationPermission;
import com.hyrrapp.modules.company.security.VerificationSecurityService;
import com.hyrrapp.modules.company.service.VerificationReportingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping({"/api/v1/company-verification/reports", "/api/company-verification/reports"})
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'MODERATOR', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
@RequiredArgsConstructor
public class VerificationReportController {

    private final VerificationReportingService reportingService;
    private final VerificationSecurityService verificationSecurity;

    @GetMapping("/analytics")
    public ResponseEntity<ApiResponse<VerificationAnalyticsResponse>> getAnalytics(
            @ModelAttribute VerificationReportFilter filter) {
        User caller = verificationSecurity.resolveCurrentUser();
        VerificationAnalyticsResponse analytics = reportingService.getAnalytics(filter, caller);
        return ResponseEntity.ok(ApiResponse.success("Verification analytics retrieved", analytics));
    }

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<VerificationOverviewReportDto>> getOverview(
            @ModelAttribute VerificationReportFilter filter) {
        User caller = verificationSecurity.resolveCurrentUser();
        VerificationOverviewReportDto overview = reportingService.getOverview(filter, caller);
        return ResponseEntity.ok(ApiResponse.success("Verification overview metrics retrieved", overview));
    }

    @GetMapping("/time-series")
    public ResponseEntity<ApiResponse<List<VerificationTimeSeriesPointDto>>> getTimeSeries(
            @ModelAttribute VerificationReportFilter filter) {
        User caller = verificationSecurity.resolveCurrentUser();
        List<VerificationTimeSeriesPointDto> timeSeries = reportingService.getTimeSeries(filter, caller);
        return ResponseEntity.ok(ApiResponse.success("Verification time-series trends retrieved", timeSeries));
    }

    @GetMapping("/status-distribution")
    public ResponseEntity<ApiResponse<List<VerificationStatusDistributionDto>>> getStatusDistribution(
            @ModelAttribute VerificationReportFilter filter) {
        User caller = verificationSecurity.resolveCurrentUser();
        List<VerificationStatusDistributionDto> distribution = reportingService.getStatusDistribution(filter, caller);
        return ResponseEntity.ok(ApiResponse.success("Verification status distribution retrieved", distribution));
    }

    @GetMapping("/reviewer-workload")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'MODERATOR')")
    public ResponseEntity<ApiResponse<List<ReviewerWorkloadReportDto>>> getReviewerWorkload(
            @ModelAttribute VerificationReportFilter filter) {
        User caller = verificationSecurity.resolveCurrentUser();
        List<ReviewerWorkloadReportDto> workload = reportingService.getReviewerWorkload(filter, caller);
        return ResponseEntity.ok(ApiResponse.success("Reviewer workload report retrieved", workload));
    }

    @GetMapping("/sla")
    public ResponseEntity<ApiResponse<VerificationSlaReportDto>> getSlaReport(
            @ModelAttribute VerificationReportFilter filter) {
        User caller = verificationSecurity.resolveCurrentUser();
        VerificationSlaReportDto sla = reportingService.getSlaReport(filter, caller);
        return ResponseEntity.ok(ApiResponse.success("Verification SLA report retrieved", sla));
    }

    @GetMapping("/documents")
    public ResponseEntity<ApiResponse<DocumentCompletenessReportDto>> getDocumentCompleteness(
            @ModelAttribute VerificationReportFilter filter) {
        User caller = verificationSecurity.resolveCurrentUser();
        DocumentCompletenessReportDto docs = reportingService.getDocumentCompleteness(filter, caller);
        return ResponseEntity.ok(ApiResponse.success("Document completeness report retrieved", docs));
    }

    private static final java.util.Set<String> ALLOWED_SORT_PROPERTIES = java.util.Set.of(
            "submittedAt", "createdAt", "updatedAt", "status", "caseNumber", "finalDecisionAt", "priority"
    );

    private String sanitizeSortBy(String sortBy) {
        if (sortBy == null || !ALLOWED_SORT_PROPERTIES.contains(sortBy)) {
            return "submittedAt";
        }
        return sortBy;
    }

    private HttpHeaders createSecureDownloadHeaders(String filename) {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"");
        headers.set("X-Content-Type-Options", "nosniff");
        headers.set(HttpHeaders.CACHE_CONTROL, "no-cache, no-store, max-age=0, must-revalidate");
        headers.set(HttpHeaders.PRAGMA, "no-cache");
        headers.set(HttpHeaders.EXPIRES, "0");
        return headers;
    }

    @GetMapping("/cases")
    public ResponseEntity<ApiResponse<PageResponse<VerificationCaseReportItemDto>>> getDetailedReport(
            @ModelAttribute VerificationReportFilter filter,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "submittedAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {

        filter.validateFilter();
        User caller = verificationSecurity.resolveCurrentUser();
        String safeSort = sanitizeSortBy(sortBy);
        Sort sort = sortDir.equalsIgnoreCase("ASC") ? Sort.by(safeSort).ascending() : Sort.by(safeSort).descending();
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), sort);

        PageResponse<VerificationCaseReportItemDto> result = reportingService.getDetailedReport(filter, pageable, caller);
        return ResponseEntity.ok(ApiResponse.success("Detailed verification report retrieved", result));
    }

    @GetMapping("/export/cases")
    public ResponseEntity<Resource> exportCasesCsv(
            @ModelAttribute VerificationReportFilter filter) {
        filter.validateFilter();
        User caller = verificationSecurity.resolveCurrentUser();
        byte[] csvData = reportingService.exportCasesCsv(filter, caller);

        HttpHeaders headers = createSecureDownloadHeaders("verification_cases_report.csv");
        headers.setContentType(MediaType.parseMediaType("text/csv; charset=UTF-8"));
        headers.setContentLength(csvData.length);

        return ResponseEntity.ok()
                .headers(headers)
                .body(new ByteArrayResource(csvData));
    }

    @GetMapping("/export/sla")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<Resource> exportSlaCsv(
            @ModelAttribute VerificationReportFilter filter) {
        filter.validateFilter();
        User caller = verificationSecurity.resolveCurrentUser();
        byte[] csvData = reportingService.exportSlaCsv(filter, caller);

        HttpHeaders headers = createSecureDownloadHeaders("verification_sla_report.csv");
        headers.setContentType(MediaType.parseMediaType("text/csv; charset=UTF-8"));
        headers.setContentLength(csvData.length);

        return ResponseEntity.ok()
                .headers(headers)
                .body(new ByteArrayResource(csvData));
    }

    @GetMapping("/export/reviewers")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<Resource> exportReviewersCsv(
            @ModelAttribute VerificationReportFilter filter) {
        filter.validateFilter();
        User caller = verificationSecurity.resolveCurrentUser();
        byte[] csvData = reportingService.exportReviewersCsv(filter, caller);

        HttpHeaders headers = createSecureDownloadHeaders("verification_reviewers_report.csv");
        headers.setContentType(MediaType.parseMediaType("text/csv; charset=UTF-8"));
        headers.setContentLength(csvData.length);

        return ResponseEntity.ok()
                .headers(headers)
                .body(new ByteArrayResource(csvData));
    }

    @PostMapping("/export/async")
    public ResponseEntity<ApiResponse<ReportExportResponseDto>> requestAsyncExport(
            @Valid @RequestBody AsyncReportExportRequest request) {
        if (request.getFilter() != null) {
            request.getFilter().validateFilter();
        }
        User caller = verificationSecurity.resolveCurrentUser();
        ReportExportResponseDto response = reportingService.requestAsyncExport(request, caller);
        return ResponseEntity.ok(ApiResponse.success("Background export request accepted", response));
    }

    @GetMapping("/exports")
    public ResponseEntity<ApiResponse<PageResponse<ReportExportResponseDto>>> listUserExports(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        User caller = verificationSecurity.resolveCurrentUser();
        Pageable pageable = PageRequest.of(page, Math.min(size, 50));
        PageResponse<ReportExportResponseDto> exports = reportingService.listUserExports(caller, pageable);
        return ResponseEntity.ok(ApiResponse.success("Export history retrieved", exports));
    }

    @GetMapping("/exports/{exportId}/download")
    public ResponseEntity<Resource> downloadExport(
            @PathVariable String exportId) {
        User caller = verificationSecurity.resolveCurrentUser();
        byte[] fileBytes = reportingService.downloadExportArtifact(exportId, caller);

        HttpHeaders headers = createSecureDownloadHeaders(exportId + ".csv");
        headers.setContentType(MediaType.parseMediaType("text/csv; charset=UTF-8"));
        headers.setContentLength(fileBytes.length);

        return ResponseEntity.ok()
                .headers(headers)
                .body(new ByteArrayResource(fileBytes));
    }
}
