package com.hyrrapp.governance.controller;

import com.hyrrapp.governance.dto.AuditIntegrityVerificationResultDto;
import com.hyrrapp.governance.dto.AuditLogResponse;
import com.hyrrapp.governance.dto.AuditLogStatsResponse;
import com.hyrrapp.governance.dto.CreateAuditLogRequest;
import com.hyrrapp.governance.service.AuditLogService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@Slf4j
@RestController
@RequestMapping("/api/v1/audit/events")
@RequiredArgsConstructor
public class CanonicalAuditController {

    private final AuditLogService auditLogService;

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'INTERNAL_SERVICE')")
    public ResponseEntity<Page<AuditLogResponse>> getAuditEvents(
            @RequestParam(required = false) String actorEmail,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String outcome,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        int boundedSize = Math.min(Math.max(size, 1), 200);
        Pageable pageable = PageRequest.of(page, boundedSize, Sort.by(Sort.Direction.DESC, "timestamp"));
        Page<AuditLogResponse> logs = auditLogService.getAuditLogs(actorEmail, action, outcome, severity, tenantId, startDate, endDate, pageable);
        return ResponseEntity.ok(logs);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'INTERNAL_SERVICE')")
    public ResponseEntity<AuditLogResponse> getAuditLogById(@PathVariable Long id) {
        return ResponseEntity.ok(auditLogService.getAuditLogById(id));
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'INTERNAL_SERVICE')")
    public ResponseEntity<AuditLogStatsResponse> getAuditStats() {
        return ResponseEntity.ok(auditLogService.getAuditStats());
    }

    @GetMapping("/integrity-check")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'INTERNAL_SERVICE')")
    public ResponseEntity<AuditIntegrityVerificationResultDto> verifyIntegrity() {
        return ResponseEntity.ok(auditLogService.verifyChainIntegrity());
    }

    @GetMapping("/export")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<byte[]> exportCsv() {
        byte[] csvBytes = auditLogService.exportAuditLogsCsv();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"audit_logs_export.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csvBytes);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'INTERNAL_SERVICE')")
    public ResponseEntity<AuditLogResponse> recordAuditEvent(
            @Valid @RequestBody CreateAuditLogRequest request,
            @AuthenticationPrincipal UserDetails principal,
            HttpServletRequest servletRequest
    ) {
        if (request.getActorEmail() == null || request.getActorEmail().isBlank()) {
            if (principal != null) {
                request.setActorEmail(principal.getUsername());
            } else {
                request.setActorEmail("anonymous@hyrrapp.com");
            }
        }
        if (request.getIpAddress() == null || request.getIpAddress().isBlank()) {
            request.setIpAddress(servletRequest.getRemoteAddr());
        }

        AuditLogResponse recorded = auditLogService.recordAuditLog(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(recorded);
    }
}
