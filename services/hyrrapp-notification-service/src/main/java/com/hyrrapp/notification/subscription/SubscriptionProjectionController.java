package com.hyrrapp.notification.subscription;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.communication.InternalTenantContext;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Module 29: REST Controller for Notification-Side Subscription-Derived Eligibility Projections.
 * Allows querying local projections and triggering authoritative reconciliation against the billing service.
 */
@Slf4j
@RestController
@RequestMapping({"/api/subscription-projections", "/api/v1/subscription-projections"})
@RequiredArgsConstructor
public class SubscriptionProjectionController {

    private final CompanySubscriptionProjectionRepository projectionRepository;
    private final SubscriptionStateReconciliationService reconciliationService;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SubscriptionProjectionResponseDto {
        private Long id;
        private Long companyId;
        private Long subscriptionId;
        private String planCode;
        private Integer planVersion;
        private String status;
        private boolean subscriptionActive;
        private LocalDateTime currentPeriodStart;
        private LocalDateTime currentPeriodEnd;
        private LocalDateTime cancelEffectiveAt;
        private String entitledFeatures;
        private String lastAppliedEventId;
        private Long lastAppliedVersion;
        private LocalDateTime lastReconciledAt;
        private String reconciliationStatus;
    }

    @GetMapping("/{companyId}")
    public ResponseEntity<ApiResponse<SubscriptionProjectionResponseDto>> getProjection(
            @PathVariable("companyId") Long companyId
    ) {
        // Enforce tenant boundary if tenant context is bound
        Long activeTenant = InternalTenantContext.getCompanyId();
        if (activeTenant != null && !activeTenant.equals(companyId)) {
            log.warn("Access denied: Tenant {} attempted to read projection for company {}", activeTenant, companyId);
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.<SubscriptionProjectionResponseDto>builder()
                            .success(false)
                            .message("Access denied: Tenant isolation violation")
                            .code("FORBIDDEN")
                            .build());
        }

        Optional<CompanySubscriptionProjection> projectionOpt = projectionRepository.findByCompanyId(companyId);
        if (projectionOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.<SubscriptionProjectionResponseDto>builder()
                            .success(false)
                            .message("Subscription projection not found for company " + companyId)
                            .code("NOT_FOUND")
                            .build());
        }

        CompanySubscriptionProjection proj = projectionOpt.get();
        SubscriptionProjectionResponseDto dto = mapToDto(proj);

        return ResponseEntity.ok(ApiResponse.<SubscriptionProjectionResponseDto>builder()
                .success(true)
                .message("Subscription projection retrieved successfully")
                .data(dto)
                .build());
    }

    @PostMapping("/{companyId}/reconcile")
    public ResponseEntity<ApiResponse<ReconciliationResult>> reconcileCompany(
            @PathVariable("companyId") Long companyId,
            @RequestParam(name = "trigger", defaultValue = "ON_DEMAND") String trigger
    ) {
        // Enforce tenant boundary if tenant context is bound
        Long activeTenant = InternalTenantContext.getCompanyId();
        if (activeTenant != null && !activeTenant.equals(companyId)) {
            log.warn("Access denied: Tenant {} attempted to trigger reconciliation for company {}", activeTenant, companyId);
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.<ReconciliationResult>builder()
                            .success(false)
                            .message("Access denied: Tenant isolation violation")
                            .code("FORBIDDEN")
                            .build());
        }

        ReconciliationResult result = reconciliationService.reconcileCompany(companyId, trigger);
        return ResponseEntity.ok(ApiResponse.<ReconciliationResult>builder()
                .success(true)
                .message("Reconciliation completed with status: " + result.getStatus())
                .data(result)
                .build());
    }

    @PostMapping("/reconcile-stale")
    public ResponseEntity<ApiResponse<ReconciliationBatchSummary>> reconcileStale(
            @RequestParam(name = "batchSize", defaultValue = "50") int batchSize,
            @RequestParam(name = "staleCutoffHours", defaultValue = "24") int staleCutoffHours
    ) {
        // Stale batch reconciliation is a privileged administrative operation
        Long activeTenant = InternalTenantContext.getCompanyId();
        if (activeTenant != null) {
            log.warn("Access denied: Tenant {} attempted to trigger batch reconciliation", activeTenant);
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.<ReconciliationBatchSummary>builder()
                            .success(false)
                            .message("Access denied: Privileged administrative operation")
                            .code("FORBIDDEN")
                            .build());
        }

        ReconciliationBatchSummary summary = reconciliationService.reconcileStaleProjections(batchSize, staleCutoffHours);
        return ResponseEntity.ok(ApiResponse.<ReconciliationBatchSummary>builder()
                .success(true)
                .message("Batch reconciliation completed")
                .data(summary)
                .build());
    }

    private SubscriptionProjectionResponseDto mapToDto(CompanySubscriptionProjection proj) {
        return SubscriptionProjectionResponseDto.builder()
                .id(proj.getId())
                .companyId(proj.getCompanyId())
                .subscriptionId(proj.getSubscriptionId())
                .planCode(proj.getPlanCode())
                .planVersion(proj.getPlanVersion())
                .status(proj.getStatus())
                .subscriptionActive(proj.isSubscriptionActive())
                .currentPeriodStart(proj.getCurrentPeriodStart())
                .currentPeriodEnd(proj.getCurrentPeriodEnd())
                .cancelEffectiveAt(proj.getCancelEffectiveAt())
                .entitledFeatures(proj.getEntitledFeatures())
                .lastAppliedEventId(proj.getLastAppliedEventId())
                .lastAppliedVersion(proj.getLastAppliedVersion())
                .lastReconciledAt(proj.getLastReconciledAt())
                .reconciliationStatus(proj.getReconciliationStatus())
                .build();
    }
}

