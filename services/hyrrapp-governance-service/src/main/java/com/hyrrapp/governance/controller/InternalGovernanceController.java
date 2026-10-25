package com.hyrrapp.governance.controller;

import com.hyrrapp.governance.dto.AuditLogResponse;
import com.hyrrapp.governance.dto.CreateAuditLogRequest;
import com.hyrrapp.governance.dto.FeatureFlagDto;
import com.hyrrapp.governance.service.AuditLogService;
import com.hyrrapp.governance.service.FeatureFlagService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/internal/v1/governance")
@RequiredArgsConstructor
public class InternalGovernanceController {

    private final AuditLogService auditLogService;
    private final FeatureFlagService featureFlagService;

    @PostMapping("/audit")
    @PreAuthorize("hasRole('INTERNAL_SERVICE')")
    public ResponseEntity<AuditLogResponse> ingestInternalAuditLog(@Valid @RequestBody CreateAuditLogRequest request) {
        AuditLogResponse recorded = auditLogService.recordAuditLog(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(recorded);
    }

    @GetMapping("/features/active")
    @PreAuthorize("hasRole('INTERNAL_SERVICE')")
    public ResponseEntity<List<FeatureFlagDto>> getActiveFeatures(@RequestParam(required = false) String environment) {
        return ResponseEntity.ok(featureFlagService.getAllActiveFlags(environment));
    }
}
