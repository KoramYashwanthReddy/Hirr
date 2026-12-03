package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.renewal.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/super-admin/billing/renewals")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
public class RenewalAdminController {

    private final SubscriptionRenewalService renewalService;
    private final SubscriptionRenewalRepository renewalRepository;

    @GetMapping("/queue")
    public ResponseEntity<ApiResponse<Page<SubscriptionRenewalDto>>> getRenewalQueue(
            @RequestParam(value = "status", required = false) RenewalStatus status,
            @RequestParam(value = "subscriptionId", required = false) Long subscriptionId,
            @RequestParam(value = "billingAccountId", required = false) Long billingAccountId,
            Pageable pageable
    ) {
        Page<SubscriptionRenewalEntity> page = renewalService.filterRenewals(status, subscriptionId, billingAccountId, pageable);
        Page<SubscriptionRenewalDto> dtoPage = page.map(SubscriptionRenewalDto::fromEntity);
        return ResponseEntity.ok(ApiResponse.success("Renewal queue retrieved successfully", dtoPage));
    }

    @GetMapping("/{renewalId}")
    public ResponseEntity<ApiResponse<SubscriptionRenewalDto>> getRenewalDetails(@PathVariable Long renewalId) {
        SubscriptionRenewalEntity entity = renewalRepository.findById(renewalId)
                .orElseThrow(() -> new IllegalArgumentException("Renewal record not found: " + renewalId));
        return ResponseEntity.ok(ApiResponse.success("Renewal details retrieved", SubscriptionRenewalDto.fromEntity(entity)));
    }

    @PostMapping("/trigger-job")
    public ResponseEntity<ApiResponse<RenewalExecutionSummaryDto>> triggerAutomatedRenewalJob(Authentication auth) {
        String actor = auth != null ? auth.getName() : "ADMIN_TRIGGER";
        log.info("Super Admin {} triggered automated renewal job manually", actor);
        RenewalExecutionSummaryDto summary = renewalService.processAllDueRenewals(actor);
        return ResponseEntity.ok(ApiResponse.success("Automated renewal job executed successfully", summary));
    }

    @PostMapping("/{renewalId}/retry")
    public ResponseEntity<ApiResponse<SubscriptionRenewalDto>> retryRenewal(
            @PathVariable Long renewalId,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        log.info("Super Admin {} requested manual retry of renewal {}", actor, renewalId);
        SubscriptionRenewalEntity result = renewalService.retryFailedRenewal(renewalId, actor);
        return ResponseEntity.ok(ApiResponse.success("Renewal retried successfully", SubscriptionRenewalDto.fromEntity(result)));
    }

    @PostMapping("/{renewalId}/reconcile")
    public ResponseEntity<ApiResponse<SubscriptionRenewalDto>> reconcileRenewal(
            @PathVariable Long renewalId,
            @Valid @RequestBody RenewalManualReconcileRequest request,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        log.info("Super Admin {} reconciling renewal {}: action {}", actor, renewalId, request.getAction());
        SubscriptionRenewalEntity result = renewalService.manualReconcile(renewalId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Renewal reconciled successfully", SubscriptionRenewalDto.fromEntity(result)));
    }

    @PostMapping("/reclaim-leases")
    public ResponseEntity<ApiResponse<Map<String, Object>>> reclaimAbandonedLeases(Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        log.info("Super Admin {} requested reclamation of abandoned renewal worker leases", actor);
        int reclaimed = renewalService.reclaimAbandonedLeases();
        return ResponseEntity.ok(ApiResponse.success("Abandoned renewal leases reclaimed", Map.of("reclaimedCount", reclaimed)));
    }
}
