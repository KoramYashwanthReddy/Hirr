package com.hyrrapp.search.export.controller;

import com.hyrrapp.search.export.dto.SearchExportDtos.*;
import com.hyrrapp.search.export.enums.ExportJobStatus;
import com.hyrrapp.search.export.service.SearchExportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/search/exports")
@RequiredArgsConstructor
@Tag(name = "Search Result Export", description = "Secure search result export and job processing (Module 74)")
public class SearchExportController {

    private final SearchExportService exportService;

    @GetMapping("/fields")
    @Operation(summary = "List available export fields with authorization status")
    public ResponseEntity<List<ExportFieldDefinitionDto>> getAvailableFields(
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId,
            @RequestHeader(value = "X-User-Role", defaultValue = "USER") String userRole
    ) {
        return ResponseEntity.ok(exportService.getAvailableFieldDefinitions(userId, userRole));
    }

    @PostMapping("/preview")
    @Operation(summary = "Preview export records and authorized columns")
    public ResponseEntity<ExportPreviewResponse> previewExport(
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId,
            @RequestHeader(value = "X-User-Role", defaultValue = "USER") String userRole,
            @Valid @RequestBody CreateExportJobRequest request
    ) {
        return ResponseEntity.ok(exportService.previewExport(userId, userRole, request));
    }

    @PostMapping
    @Operation(summary = "Submit an export job")
    public ResponseEntity<ExportJobResponse> submitExportJob(
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId,
            @RequestHeader(value = "X-User-Role", defaultValue = "USER") String userRole,
            @RequestHeader(value = "X-User-Email", defaultValue = "user@hyrrapp.com") String userEmail,
            @Valid @RequestBody CreateExportJobRequest request
    ) {
        ExportJobResponse job = exportService.submitExportJob(userId, userRole, userEmail, request);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(job);
    }

    @GetMapping("/{jobId}")
    @Operation(summary = "Get export job status and progress")
    public ResponseEntity<ExportJobResponse> getExportJob(
            @PathVariable String jobId,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        return ResponseEntity.ok(exportService.getExportJob(userId, jobId));
    }

    @GetMapping
    @Operation(summary = "List user's export jobs")
    public ResponseEntity<Page<ExportJobResponse>> listJobs(
            @RequestParam(required = false) ExportJobStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(exportService.listUserExportJobs(userId, status, pageRequest));
    }

    @PostMapping("/{jobId}/cancel")
    @Operation(summary = "Cancel an in-flight export job")
    public ResponseEntity<ExportJobResponse> cancelJob(
            @PathVariable String jobId,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        return ResponseEntity.ok(exportService.cancelExportJob(userId, jobId));
    }
}

