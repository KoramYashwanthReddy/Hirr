package com.hyrrapp.modules.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.export.dto.SearchExportDtos.*;
import com.hyrrapp.modules.search.export.enums.ExportAuditAction;
import com.hyrrapp.modules.search.export.service.SearchExportService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/search/reports")
@RequiredArgsConstructor
@Slf4j
public class SearchReportController {

    private final SearchExportService exportService;

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<SearchReportResponse>>> listReports(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        Page<SearchReportResponse> page = exportService.listUserReports(principal, search, pageable);
        return ResponseEntity.ok(ApiResponse.success(PageResponse.of(page)));
    }

    @GetMapping("/{reportId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<SearchReportResponse>> getReportDetails(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String reportId
    ) {
        SearchReportResponse report = exportService.getReportDetails(principal, reportId);
        return ResponseEntity.ok(ApiResponse.success(report));
    }

    @GetMapping("/{reportId}/download")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> downloadReport(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String reportId
    ) {
        SearchReportResponse meta = exportService.getReportDetails(principal, reportId);
        byte[] content = exportService.downloadReportFile(principal, reportId);

        String ext = meta.getFileFormat().getFileExtension();
        String sanitizedName = meta.getReportName().replaceAll("[^a-zA-Z0-9_-]", "_");
        String filename = sanitizedName + ext;

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(meta.getFileFormat().getContentType()));
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
        headers.setContentLength(content.length);
        headers.set("X-Content-Type-Options", "nosniff");

        return new ResponseEntity<>(content, headers, HttpStatus.OK);
    }

    @DeleteMapping("/{reportId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> deleteReport(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String reportId
    ) {
        exportService.deleteReport(principal, reportId);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @GetMapping("/audit")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<ExportAuditRecordResponse>>> listAuditRecords(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) ExportAuditAction actionType,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        Page<ExportAuditRecordResponse> page = exportService.listUserAuditRecords(principal, actionType, pageable);
        return ResponseEntity.ok(ApiResponse.success(PageResponse.of(page)));
    }
}
