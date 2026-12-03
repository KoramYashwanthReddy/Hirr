package com.hyrrapp.modules.billing.diagnostics;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.diagnostics.dto.*;
import com.hyrrapp.modules.billing.usage.dto.UsageReconciliationLogDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping({"/api/v1/system-roles/subscription/diagnostics", "/api/system-admin/subscription/diagnostics", "/api/v1/superadmin/subscription/diagnostics", "/api/super-admin/subscription/diagnostics"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
public class SuperAdminSubscriptionDiagnosticsController {

    private final SubscriptionDiagnosticsService diagnosticsService;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<SystemDiagnosticsOverviewDto>> getSystemOverview() {
        SystemDiagnosticsOverviewDto overview = diagnosticsService.getSystemOverview();
        return ResponseEntity.ok(ApiResponse.success("Subscription diagnostics overview retrieved successfully", overview));
    }

    @GetMapping("/plans/{planId}")
    public ResponseEntity<ApiResponse<PlanDiagnosticsDto>> getPlanDiagnostics(@PathVariable Long planId) {
        PlanDiagnosticsDto dto = diagnosticsService.getPlanDiagnostics(planId);
        return ResponseEntity.ok(ApiResponse.success("Plan diagnostics retrieved successfully", dto));
    }

    @GetMapping("/accounts/{accountId}")
    public ResponseEntity<ApiResponse<AccountDiagnosticsDto>> getAccountDiagnostics(@PathVariable Long accountId) {
        AccountDiagnosticsDto dto = diagnosticsService.getAccountDiagnostics(accountId);
        return ResponseEntity.ok(ApiResponse.success("Account diagnostics retrieved successfully", dto));
    }

    @PostMapping("/reconcile/account/{accountId}")
    public ResponseEntity<ApiResponse<UsageReconciliationResultDto>> reconcileAccountUsage(
            @PathVariable Long accountId,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        UsageReconciliationResultDto result = diagnosticsService.reconcileAccountUsage(accountId, actor);
        return ResponseEntity.ok(ApiResponse.success("Account usage reconciled successfully", result));
    }

    @PostMapping("/reconcile/all")
    public ResponseEntity<ApiResponse<UsageReconciliationResultDto>> reconcileAllAccounts(
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        UsageReconciliationResultDto result = diagnosticsService.reconcileAllActiveAccounts(actor);
        return ResponseEntity.ok(ApiResponse.success("Platform-wide usage reconciliation sweep completed", result));
    }

    @GetMapping("/reconciliation-logs")
    public ResponseEntity<ApiResponse<Page<UsageReconciliationLogDto>>> getReconciliationLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<UsageReconciliationLogDto> logs = diagnosticsService.getReconciliationLogs(pageable);
        return ResponseEntity.ok(ApiResponse.success("Usage reconciliation logs retrieved successfully", logs));
    }
}

