package com.hyrrapp.modules.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.export.dto.SearchExportDtos.*;
import com.hyrrapp.modules.search.export.enums.ExportJobStatus;
import com.hyrrapp.modules.search.export.service.SearchExportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/search/exports")
@RequiredArgsConstructor
@Slf4j
public class SearchExportController {

    private final SearchExportService exportService;

    @GetMapping("/fields")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<ExportFieldDefinitionDto>>> getAvailableFields(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<ExportFieldDefinitionDto> fields = exportService.getAvailableFieldDefinitions(principal);
        return ResponseEntity.ok(ApiResponse.success(fields));
    }

    @PostMapping("/preview")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ExportPreviewResponse>> previewExport(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateExportJobRequest request
    ) {
        ExportPreviewResponse preview = exportService.previewExport(principal, request);
        return ResponseEntity.ok(ApiResponse.success(preview));
    }

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ExportJobResponse>> submitExportJob(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateExportJobRequest request
    ) {
        ExportJobResponse job = exportService.submitExportJob(principal, request);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.success(job));
    }

    @GetMapping("/{jobId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ExportJobResponse>> getExportJob(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String jobId
    ) {
        ExportJobResponse job = exportService.getExportJob(principal, jobId);
        return ResponseEntity.ok(ApiResponse.success(job));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<ExportJobResponse>>> listUserExportJobs(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) ExportJobStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        Page<ExportJobResponse> page = exportService.listUserExportJobs(principal, status, pageable);
        return ResponseEntity.ok(ApiResponse.success(PageResponse.of(page)));
    }

    @PostMapping("/{jobId}/cancel")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ExportJobResponse>> cancelExportJob(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String jobId
    ) {
        ExportJobResponse job = exportService.cancelExportJob(principal, jobId);
        return ResponseEntity.ok(ApiResponse.success(job));
    }
}
