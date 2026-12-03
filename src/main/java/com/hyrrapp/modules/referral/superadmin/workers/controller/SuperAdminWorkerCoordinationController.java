package com.hyrrapp.modules.referral.superadmin.workers.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.CreditLifecycleSweepRequest;
import com.hyrrapp.modules.referral.workers.entity.WorkerTaskLeaseEntity;
import com.hyrrapp.modules.referral.workers.enums.WorkerTaskStatus;
import com.hyrrapp.modules.referral.workers.enums.WorkerType;
import com.hyrrapp.modules.referral.workers.model.WorkerExecutionSummaryDto;
import com.hyrrapp.modules.referral.workers.model.WorkerLeaseMetricsDto;
import com.hyrrapp.modules.referral.workers.service.ReliableCreditLifecycleWorkerService;
import com.hyrrapp.modules.referral.workers.service.WorkerLeaseCoordinator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Super Admin REST Controller for background worker telemetry, lease inspection,
 * on-demand recovery, and manual coordinated sweeps (Module 93).
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/superadmin/referrals/workers", "/api/superadmin/referrals/workers"})
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('SYSTEM_ADMIN') or hasRole('ADMIN') or hasAuthority('REFERRAL_SYSTEM_MANAGE')")
public class SuperAdminWorkerCoordinationController {

    private final WorkerLeaseCoordinator leaseCoordinator;
    private final ReliableCreditLifecycleWorkerService workerService;

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<WorkerLeaseMetricsDto>> getWorkerMetrics() {
        WorkerLeaseMetricsDto metrics = leaseCoordinator.getMetrics();
        return ResponseEntity.ok(ApiResponse.success("Worker coordination metrics retrieved successfully", metrics));
    }

    @GetMapping("/leases")
    public ResponseEntity<ApiResponse<Page<WorkerTaskLeaseEntity>>> getWorkerLeases(
            @RequestParam(required = false) WorkerTaskStatus status,
            @RequestParam(required = false) WorkerType workerType,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        Page<WorkerTaskLeaseEntity> leases = leaseCoordinator.getLeases(status, workerType, pageable);
        return ResponseEntity.ok(ApiResponse.success("Worker task leases retrieved successfully", leases));
    }

    @PostMapping("/recover")
    public ResponseEntity<ApiResponse<Map<String, Object>>> triggerManualRecovery() {
        log.info("SuperAdmin manually triggered expired worker lease recovery");
        int recovered = leaseCoordinator.recoverExpiredLeases();
        return ResponseEntity.ok(ApiResponse.success("Manual recovery completed", Map.of("recoveredCount", recovered)));
    }

    @PostMapping("/sweeps/maturation")
    public ResponseEntity<ApiResponse<WorkerExecutionSummaryDto>> triggerManualMaturationSweep(
            @RequestBody(required = false) CreditLifecycleSweepRequest request
    ) {
        log.info("SuperAdmin manually triggered coordinated credit maturation sweep");
        WorkerExecutionSummaryDto summary = workerService.executeCoordinatedMaturationSweep(request);
        return ResponseEntity.ok(ApiResponse.success("Coordinated maturation sweep executed", summary));
    }

    @PostMapping("/sweeps/expiration")
    public ResponseEntity<ApiResponse<WorkerExecutionSummaryDto>> triggerManualExpirationSweep(
            @RequestBody(required = false) CreditLifecycleSweepRequest request
    ) {
        log.info("SuperAdmin manually triggered coordinated credit expiration sweep");
        WorkerExecutionSummaryDto summary = workerService.executeCoordinatedExpirationSweep(request);
        return ResponseEntity.ok(ApiResponse.success("Coordinated expiration sweep executed", summary));
    }
}

