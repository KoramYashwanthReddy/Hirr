package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.billing.dunning.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/super-admin/billing/recovery")
@PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class DunningAdminController {

    private final PaymentRecoveryService recoveryService;
    private final PaymentRecoveryAttemptRepository attemptRepository;

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<DunningMetricsDto>> getDunningMetrics() {
        return ResponseEntity.ok(ApiResponse.success("Dunning metrics retrieved", recoveryService.getMetrics()));
    }

    @GetMapping("/cases")
    public ResponseEntity<ApiResponse<PageResponse<PaymentRecoveryCaseDto>>> getRecoveryCases(
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "status", required = false) RecoveryStatus status,
            @RequestParam(value = "category", required = false) PaymentFailureCategory category,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size
    ) {
        PageResponse<PaymentRecoveryCaseDto> paged = recoveryService.getCases(search, status, category, page, size);
        return ResponseEntity.ok(ApiResponse.success("Recovery cases retrieved", paged));
    }

    @GetMapping("/cases/{id}")
    public ResponseEntity<ApiResponse<PaymentRecoveryCaseDto>> getCaseDetails(@PathVariable("id") Long caseId) {
        PaymentRecoveryCaseEntity entity = recoveryService.getCaseById(caseId);
        return ResponseEntity.ok(ApiResponse.success("Recovery case details retrieved", PaymentRecoveryCaseDto.fromEntity(entity)));
    }

    @GetMapping("/cases/{id}/history")
    public ResponseEntity<ApiResponse<List<PaymentRecoveryAttemptDto>>> getCaseHistory(@PathVariable("id") Long caseId) {
        List<PaymentRecoveryAttemptEntity> attempts = attemptRepository.findByRecoveryCaseIdOrderByAttemptNumberDesc(caseId);
        List<PaymentRecoveryAttemptDto> dtoList = attempts.stream()
                .map(PaymentRecoveryAttemptDto::fromEntity)
                .toList();
        return ResponseEntity.ok(ApiResponse.success("Recovery attempts retrieved", dtoList));
    }

    @PostMapping("/cases/{id}/retry")
    public ResponseEntity<ApiResponse<PaymentRecoveryCaseDto>> adminRetry(
            @PathVariable("id") Long caseId,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "SUPER_ADMIN";
        log.info("Admin {} initiating manual retry for recovery case: {}", actor, caseId);
        PaymentRecoveryCaseEntity updated = recoveryService.adminRetry(caseId, actor);
        return ResponseEntity.ok(ApiResponse.success("Manual recovery attempt executed", PaymentRecoveryCaseDto.fromEntity(updated)));
    }

    @PostMapping("/cases/{id}/reschedule")
    public ResponseEntity<ApiResponse<PaymentRecoveryCaseDto>> adminReschedule(
            @PathVariable("id") Long caseId,
            @Valid @RequestBody AdminRescheduleRequest req,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "SUPER_ADMIN";
        log.info("Admin {} rescheduling recovery case {} to {}", actor, caseId, req.getNewRetryAt());
        PaymentRecoveryCaseEntity updated = recoveryService.adminReschedule(caseId, req.getNewRetryAt(), actor);
        return ResponseEntity.ok(ApiResponse.success("Recovery case rescheduled", PaymentRecoveryCaseDto.fromEntity(updated)));
    }

    @PostMapping("/cases/{id}/reconcile")
    public ResponseEntity<ApiResponse<PaymentRecoveryCaseDto>> adminReconcile(
            @PathVariable("id") Long caseId,
            @Valid @RequestBody AdminReconcileRequest req,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "SUPER_ADMIN";
        log.info("Admin {} reconciling recovery case {} with action {}", actor, caseId, req.getAction());
        PaymentRecoveryCaseEntity updated = recoveryService.reconcileCase(
                caseId, req.getAction(), req.getProviderPaymentId(), req.getNotes(), actor
        );
        return ResponseEntity.ok(ApiResponse.success("Recovery case reconciled successfully", PaymentRecoveryCaseDto.fromEntity(updated)));
    }

    @PostMapping("/cases/{id}/close")
    public ResponseEntity<ApiResponse<PaymentRecoveryCaseDto>> adminCloseCase(
            @PathVariable("id") Long caseId,
            @Valid @RequestBody AdminCloseCaseRequest req,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "SUPER_ADMIN";
        log.info("Admin {} closing recovery case {} with reason: {}", actor, caseId, req.getReason());
        PaymentRecoveryCaseEntity updated = recoveryService.closeCase(caseId, req.getReason(), actor);
        return ResponseEntity.ok(ApiResponse.success("Recovery case closed", PaymentRecoveryCaseDto.fromEntity(updated)));
    }

    @PostMapping("/trigger-job")
    public ResponseEntity<ApiResponse<Map<String, Object>>> triggerDunningJob() {
        int processed = recoveryService.runDunningBatch(50);
        return ResponseEntity.ok(ApiResponse.success("Dunning batch job triggered", Map.of("processed", processed)));
    }

    @PostMapping("/reclaim-leases")
    public ResponseEntity<ApiResponse<Map<String, Object>>> reclaimStalledLeases() {
        int reclaimed = recoveryService.reclaimStalledLeases();
        return ResponseEntity.ok(ApiResponse.success("Stalled leases reclaimed", Map.of("reclaimed", reclaimed)));
    }
}
