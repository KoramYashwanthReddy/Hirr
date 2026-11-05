package com.hyrrapp.search.export.controller;

import com.hyrrapp.search.export.dto.SearchExportDtos.*;
import com.hyrrapp.search.export.enums.ExportAuditAction;
import com.hyrrapp.search.export.service.SearchExportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/search/reports")
@RequiredArgsConstructor
@Tag(name = "Search Report Management", description = "Secure search report downloads, management, and audit records (Module 74)")
public class SearchReportController {

    private final SearchExportService exportService;

    @GetMapping
    @Operation(summary = "List generated reports for authenticated user")
    public ResponseEntity<Page<SearchReportResponse>> listReports(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(exportService.listUserReports(userId, search, pageRequest));
    }

    @GetMapping("/{reportId}")
    @Operation(summary = "Get report details and metadata")
    public ResponseEntity<SearchReportResponse> getReportDetails(
            @PathVariable String reportId,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        return ResponseEntity.ok(exportService.getReportDetails(userId, reportId));
    }

    @GetMapping("/{reportId}/download")
    @Operation(summary = "Protected download of completed report file")
    public ResponseEntity<byte[]> downloadReport(
            @PathVariable String reportId,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        SearchReportResponse meta = exportService.getReportDetails(userId, reportId);
        byte[] content = exportService.downloadReportFile(userId, reportId);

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
    @Operation(summary = "Delete report and purge physical file")
    public ResponseEntity<Void> deleteReport(
            @PathVariable String reportId,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        exportService.deleteReport(userId, reportId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/audit")
    @Operation(summary = "List user's export audit logs")
    public ResponseEntity<Page<ExportAuditRecordResponse>> listAudit(
            @RequestParam(required = false) ExportAuditAction actionType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(exportService.listUserAuditRecords(userId, actionType, pageRequest));
    }
}

