package com.hyrrapp.modules.featureflag.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.service.FeatureAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping({"/api/v1/system-roles/feature-audit", "/api/system-admin/feature-audit", "/api/super-admin/feature-audit"})
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
@RequiredArgsConstructor
public class SuperAdminFeatureAuditController {

    private final FeatureAuditService featureAuditService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<FeatureAuditResponse>>> getAuditLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String outcome,
            @RequestParam(required = false) String resourceType,
            @RequestParam(required = false) String featureKey,
            @RequestParam(required = false) String environmentKey,
            @RequestParam(required = false) String actorEmail,
            @RequestParam(required = false) String correlationId,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate
    ) {
        AuditCategory categoryEnum = parseEnum(AuditCategory.class, category);
        AuditOutcome outcomeEnum = parseEnum(AuditOutcome.class, outcome);
        AuditResourceType resourceTypeEnum = parseEnum(AuditResourceType.class, resourceType);

        PageResponse<FeatureAuditResponse> response = featureAuditService.searchLogs(
                page, size, search, categoryEnum, action, outcomeEnum, resourceTypeEnum,
                featureKey, environmentKey, actorEmail, correlationId, companyId, startDate, endDate
        );

        return ResponseEntity.ok(ApiResponse.success("Feature audit logs retrieved successfully", response));
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<FeatureAuditStatsResponse>> getAuditStats() {
        FeatureAuditStatsResponse stats = featureAuditService.getStats();
        return ResponseEntity.ok(ApiResponse.success("Feature audit statistics retrieved successfully", stats));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<FeatureAuditDetailResponse>> getLogDetail(@PathVariable Long id) {
        FeatureAuditDetailResponse detail = featureAuditService.getLogDetail(id);
        return ResponseEntity.ok(ApiResponse.success("Feature audit log detail retrieved successfully", detail));
    }

    @GetMapping("/security-events")
    public ResponseEntity<ApiResponse<PageResponse<FeatureAuditResponse>>> getSecurityEvents(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate
    ) {
        PageResponse<FeatureAuditResponse> response = featureAuditService.searchLogs(
                page, size, search, AuditCategory.SECURITY, null, null, null,
                null, null, null, null, null, startDate, endDate
        );
        return ResponseEntity.ok(ApiResponse.success("Security audit events retrieved successfully", response));
    }

    @GetMapping("/feature/{featureKey}")
    public ResponseEntity<ApiResponse<PageResponse<FeatureAuditResponse>>> getFeatureHistory(
            @PathVariable String featureKey,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageResponse<FeatureAuditResponse> history = featureAuditService.getFeatureAuditHistory(
                featureKey,
                org.springframework.data.domain.PageRequest.of(page, size)
        );
        return ResponseEntity.ok(ApiResponse.success("Feature audit history retrieved successfully", history));
    }

    @PostMapping("/verify-integrity")
    public ResponseEntity<ApiResponse<AuditIntegrityReportResponse>> verifyIntegrity(
            @RequestBody(required = false) Map<String, Object> body,
            @AuthenticationPrincipal UserPrincipal admin
    ) {
        Instant since = null;
        if (body != null && body.containsKey("since") && body.get("since") != null) {
            try {
                since = Instant.parse(String.valueOf(body.get("since")));
            } catch (Exception ignored) {}
        }

        log.info("Tamper-evident audit chain verification triggered by super admin: {}",
                admin != null ? admin.getUsername() : "SYSTEM");

        AuditIntegrityReportResponse report = featureAuditService.verifyIntegrity(since);
        return ResponseEntity.ok(ApiResponse.success("Cryptographic integrity verification completed", report));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String outcome,
            @RequestParam(required = false) String resourceType,
            @RequestParam(required = false) String featureKey,
            @RequestParam(required = false) String environmentKey,
            @RequestParam(required = false) String actorEmail,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @RequestParam(defaultValue = "1000") int limit
    ) {
        AuditCategory categoryEnum = parseEnum(AuditCategory.class, category);
        AuditOutcome outcomeEnum = parseEnum(AuditOutcome.class, outcome);
        AuditResourceType resourceTypeEnum = parseEnum(AuditResourceType.class, resourceType);

        byte[] csv = featureAuditService.exportCsv(
                search, categoryEnum, action, outcomeEnum, resourceTypeEnum,
                featureKey, environmentKey, actorEmail, startDate, endDate, limit
        );

        String filename = "feature-audit-trail-" + Instant.now().toEpochMilli() + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }

    private <E extends Enum<E>> E parseEnum(Class<E> enumClass, String value) {
        if (value == null || value.isBlank() || "ALL".equalsIgnoreCase(value.trim())) {
            return null;
        }
        try {
            return Enum.valueOf(enumClass, value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
