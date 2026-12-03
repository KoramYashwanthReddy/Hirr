package com.hyrrapp.modules.superadmin.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.saga.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Super Admin Operational Controller for Distributed Saga Orchestration (Module 17).
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/admin/sagas", "/api/super-admin/sagas"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
public class SuperAdminSagaController {

    private final SagaInstanceRepository sagaInstanceRepository;
    private final SagaStepExecutionRepository stepExecutionRepository;
    private final SagaExecutionEventRepository eventRepository;
    private final SagaCoordinator sagaCoordinator;

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getSagaMetrics() {
        long pending = sagaInstanceRepository.countByStatus(SagaStatus.PENDING);
        long running = sagaInstanceRepository.countByStatus(SagaStatus.RUNNING);
        long completed = sagaInstanceRepository.countByStatus(SagaStatus.COMPLETED);
        long compensating = sagaInstanceRepository.countByStatus(SagaStatus.COMPENSATING);
        long compensated = sagaInstanceRepository.countByStatus(SagaStatus.COMPENSATED);
        long failed = sagaInstanceRepository.countByStatus(SagaStatus.FAILED);
        long manualIntervention = sagaInstanceRepository.countByStatus(SagaStatus.MANUAL_INTERVENTION_REQUIRED);
        long cancelled = sagaInstanceRepository.countByStatus(SagaStatus.CANCELLED);

        Map<String, Object> metrics = new HashMap<>();
        metrics.put("pendingCount", pending);
        metrics.put("runningCount", running);
        metrics.put("completedCount", completed);
        metrics.put("compensatingCount", compensating);
        metrics.put("compensatedCount", compensated);
        metrics.put("failedCount", failed);
        metrics.put("manualInterventionCount", manualIntervention);
        metrics.put("cancelledCount", cancelled);

        if (sagaCoordinator instanceof DefaultSagaCoordinator def) {
            metrics.put("totalStarted", def.getSagaStartedCount());
            metrics.put("totalCompleted", def.getSagaCompletedCount());
            metrics.put("totalCompensated", def.getSagaCompensatedCount());
            metrics.put("totalFailed", def.getSagaFailedCount());
            metrics.put("totalRecovered", def.getSagaRecoveredCount());
        }

        return ResponseEntity.ok(ApiResponse.success("Saga metrics retrieved successfully", metrics));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<SagaInstance>>> listSagas(
            @RequestParam(required = false) SagaStatus status,
            @RequestParam(required = false) String sagaType,
            @RequestParam(required = false) String tenantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageRequest pageRequest = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<SagaInstance> result;

        if (tenantId != null && !tenantId.isBlank() && status != null) {
            result = sagaInstanceRepository.findByTenantIdAndStatusOrderByCreatedAtDesc(tenantId, status, pageRequest);
        } else if (tenantId != null && !tenantId.isBlank()) {
            result = sagaInstanceRepository.findByTenantIdOrderByCreatedAtDesc(tenantId, pageRequest);
        } else if (status != null) {
            result = sagaInstanceRepository.findByStatusOrderByCreatedAtDesc(status, pageRequest);
        } else if (sagaType != null && !sagaType.isBlank()) {
            result = sagaInstanceRepository.findBySagaTypeOrderByCreatedAtDesc(sagaType, pageRequest);
        } else {
            result = sagaInstanceRepository.findAll(pageRequest);
        }

        return ResponseEntity.ok(ApiResponse.success("Sagas retrieved successfully", result));
    }

    @GetMapping("/{sagaId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getSagaDetail(@PathVariable String sagaId) {
        SagaInstance instance = sagaInstanceRepository.findBySagaId(sagaId)
                .orElseThrow(() -> new IllegalArgumentException("Saga not found: " + sagaId));

        List<SagaStepExecution> steps = stepExecutionRepository.findBySagaIdOrderByStepSequenceAsc(sagaId);
        List<SagaExecutionEvent> events = eventRepository.findBySagaIdOrderByCreatedAtAsc(sagaId);

        Map<String, Object> data = new HashMap<>();
        data.put("saga", instance);
        data.put("steps", steps);
        data.put("events", events);

        return ResponseEntity.ok(ApiResponse.success("Saga details retrieved successfully", data));
    }

    @PostMapping("/{sagaId}/retry")
    public ResponseEntity<ApiResponse<SagaInstance>> retrySaga(
            @PathVariable String sagaId,
            Authentication auth
    ) {
        String operator = auth != null ? auth.getName() : "superadmin";
        SagaInstance updated = sagaCoordinator.retrySaga(sagaId, operator);
        return ResponseEntity.ok(ApiResponse.success("Saga retry initiated successfully", updated));
    }

    @PostMapping("/{sagaId}/cancel")
    public ResponseEntity<ApiResponse<SagaInstance>> cancelSaga(
            @PathVariable String sagaId,
            @RequestParam(defaultValue = "Manual cancellation by super admin") String reason,
            Authentication auth
    ) {
        String operator = auth != null ? auth.getName() : "superadmin";
        SagaInstance updated = sagaCoordinator.cancelSaga(sagaId, operator, reason);
        return ResponseEntity.ok(ApiResponse.success("Saga cancelled successfully", updated));
    }

    @PostMapping("/{sagaId}/compensate")
    public ResponseEntity<ApiResponse<SagaInstance>> compensateSaga(
            @PathVariable String sagaId,
            @RequestParam(defaultValue = "Manual compensation triggered by super admin") String reason,
            Authentication auth
    ) {
        String operator = auth != null ? auth.getName() : "superadmin";
        log.warn("Super admin {} manually initiated compensation for sagaId={}: {}", operator, sagaId, reason);
        SagaInstance updated = sagaCoordinator.compensateSaga(sagaId, reason);
        return ResponseEntity.ok(ApiResponse.success("Saga compensation initiated successfully", updated));
    }
}
