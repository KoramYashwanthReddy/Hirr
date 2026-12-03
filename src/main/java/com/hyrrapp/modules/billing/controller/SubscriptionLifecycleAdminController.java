package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.billing.dto.SubscriptionLifecycleStatusDto;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.lifecycle.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping({"/api/super-admin/billing/lifecycle", "/api/v1/system-roles/billing/lifecycle", "/api/system-admin/billing/lifecycle"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN', 'FINANCE_ADMIN', 'BILLING_ADMIN')")
public class SubscriptionLifecycleAdminController {

    private final SubscriptionLifecycleManager lifecycleManager;

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<LifecycleMetricsDto>> getMetrics() {
        return ResponseEntity.ok(ApiResponse.success("Lifecycle metrics retrieved", lifecycleManager.getMetrics()));
    }

    @GetMapping("/subscriptions")
    public ResponseEntity<ApiResponse<PageResponse<SubscriptionLifecycleStatusDto>>> filterSubscriptions(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) SubscriptionStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success("Subscriptions retrieved", lifecycleManager.filterSubscriptions(search, status, page, size)));
    }

    @PostMapping("/subscriptions/{id}/cancel")
    public ResponseEntity<ApiResponse<CancellationResponseDto>> adminCancel(
            @PathVariable Long id,
            @RequestBody(required = false) CancellationRequestDto request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        CancellationRequestDto req = request != null ? request : new CancellationRequestDto(false, "Administrative cancellation", null);
        return ResponseEntity.ok(ApiResponse.success("Subscription cancellation executed", lifecycleManager.adminCancel(id, req, actor)));
    }

    @PostMapping("/subscriptions/{id}/reverse-cancellation")
    public ResponseEntity<ApiResponse<CancellationReversalResponseDto>> adminReverseCancellation(
            @PathVariable Long id,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Cancellation reversed", lifecycleManager.adminReverseCancellation(id, actor)));
    }

    @PostMapping("/subscriptions/{id}/extend-grace-period")
    public ResponseEntity<ApiResponse<SubscriptionEntity>> adminExtendGracePeriod(
            @PathVariable Long id,
            @RequestBody ExtendGracePeriodRequestDto request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Grace period extended", lifecycleManager.adminExtendGracePeriod(id, request, actor)));
    }

    @PostMapping("/subscriptions/{id}/expire")
    public ResponseEntity<ApiResponse<SubscriptionEntity>> adminForceExpire(
            @PathVariable Long id,
            @RequestParam(required = false, defaultValue = "Administrative expiration") String reason,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Subscription expired", lifecycleManager.adminForceExpire(id, reason, actor)));
    }

    @PostMapping("/trigger-sweep")
    public ResponseEntity<ApiResponse<Map<String, Object>>> triggerSweep() {
        Map<String, Object> summary = lifecycleManager.executeLifecycleSweep();
        return ResponseEntity.ok(ApiResponse.success("Lifecycle sweep executed successfully", summary));
    }
}
