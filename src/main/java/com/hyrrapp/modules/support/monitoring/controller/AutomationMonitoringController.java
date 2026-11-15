package com.hyrrapp.modules.support.monitoring.controller;

import com.hyrrapp.modules.support.monitoring.dto.*;
import com.hyrrapp.modules.support.monitoring.service.AutomationMonitoringService;
import com.hyrrapp.modules.support.monitoring.service.DelegatedRecoveryService;
import com.hyrrapp.modules.support.monitoring.service.FailureInvestigationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/monitoring")
@RequiredArgsConstructor
public class AutomationMonitoringController {

    private final AutomationMonitoringService monitoringService;
    private final FailureInvestigationService investigationService;
    private final DelegatedRecoveryService recoveryService;

    // --- Monitoring & Unified Executions ---

    @GetMapping("/dashboard")
    @PreAuthorize("@supportSecurityEvaluator.canViewMonitoring()")
    public ResponseEntity<MonitoringDashboardMetricsDto> getDashboardMetrics(
            @RequestParam(required = false) String source,
            @RequestParam(required = false) Long tenantId) {
        MonitoringQueryFilter filter = MonitoringQueryFilter.builder()
                .source(source)
                .tenantId(tenantId)
                .build();
        return ResponseEntity.ok(monitoringService.getDashboardMetrics(filter));
    }

    @GetMapping("/executions")
    @PreAuthorize("@supportSecurityEvaluator.canViewMonitoring()")
    public ResponseEntity<List<UnifiedExecutionDto>> getUnifiedExecutions(
            @RequestParam(required = false) String source,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String failureCategory,
            @RequestParam(required = false) String correlationId,
            @RequestParam(required = false) Long tenantId,
            @RequestParam(defaultValue = "50") Integer size) {
        MonitoringQueryFilter filter = MonitoringQueryFilter.builder()
                .source(source)
                .status(status)
                .failureCategory(failureCategory)
                .correlationId(correlationId)
                .tenantId(tenantId)
                .size(size)
                .build();
        return ResponseEntity.ok(monitoringService.getUnifiedExecutions(filter));
    }

    @GetMapping("/executions/{source}/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewMonitoring()")
    public ResponseEntity<UnifiedExecutionDto> getExecutionById(
            @PathVariable String source,
            @PathVariable String id) {
        return monitoringService.getExecutionById(source, id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/timeline")
    @PreAuthorize("@supportSecurityEvaluator.canViewMonitoring()")
    public ResponseEntity<List<ExecutionTimelineEventDto>> getExecutionTimeline(
            @RequestParam(required = false) String correlationId,
            @RequestParam(required = false) String source,
            @RequestParam(required = false) String recordId) {
        return ResponseEntity.ok(monitoringService.getExecutionTimeline(correlationId, source, recordId));
    }

    // --- Failure Investigations ---

    @PostMapping("/investigations")
    @PreAuthorize("@supportSecurityEvaluator.canManageInvestigations()")
    public ResponseEntity<InvestigationDto> createInvestigation(
            @Valid @RequestBody CreateInvestigationRequest request,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : "anonymous";
        return ResponseEntity.ok(investigationService.createInvestigation(request, username));
    }

    @GetMapping("/investigations")
    @PreAuthorize("@supportSecurityEvaluator.canViewMonitoring()")
    public ResponseEntity<Page<InvestigationDto>> getInvestigations(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String failureCategory,
            @RequestParam(required = false) Long tenantId,
            Pageable pageable) {
        return ResponseEntity.ok(investigationService.getInvestigations(status, failureCategory, tenantId, pageable));
    }

    @GetMapping("/investigations/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewMonitoring()")
    public ResponseEntity<InvestigationDto> getInvestigationById(@PathVariable String id) {
        return investigationService.getInvestigationById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/investigations/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canManageInvestigations()")
    public ResponseEntity<InvestigationDto> updateInvestigation(
            @PathVariable String id,
            @RequestBody UpdateInvestigationRequest request,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : "anonymous";
        return ResponseEntity.ok(investigationService.updateInvestigation(id, request, username));
    }

    @PostMapping("/investigations/{id}/notes")
    @PreAuthorize("@supportSecurityEvaluator.canManageInvestigations()")
    public ResponseEntity<InvestigationNoteDto> addNote(
            @PathVariable String id,
            @Valid @RequestBody AddInvestigationNoteRequest request,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : "anonymous";
        return ResponseEntity.ok(investigationService.addNote(id, request, username));
    }

    @PostMapping("/investigations/{id}/resolve")
    @PreAuthorize("@supportSecurityEvaluator.canManageInvestigations()")
    public ResponseEntity<InvestigationDto> resolveInvestigation(
            @PathVariable String id,
            @Valid @RequestBody ResolveInvestigationRequest request,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : "anonymous";
        return ResponseEntity.ok(investigationService.resolveInvestigation(id, request, username));
    }

    @PostMapping("/investigations/{id}/reopen")
    @PreAuthorize("@supportSecurityEvaluator.canManageInvestigations()")
    public ResponseEntity<InvestigationDto> reopenInvestigation(
            @PathVariable String id,
            @RequestParam(defaultValue = "Requires further investigation") String reason,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : "anonymous";
        return ResponseEntity.ok(investigationService.reopenInvestigation(id, reason, username));
    }

    // --- Delegated Recovery ---

    @PostMapping("/recovery")
    @PreAuthorize("@supportSecurityEvaluator.canPerformRecovery()")
    public ResponseEntity<RecoveryResultDto> executeRecovery(
            @Valid @RequestBody RecoveryRequestDto request,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : "anonymous";
        return ResponseEntity.ok(recoveryService.executeRecovery(request, username));
    }
}

