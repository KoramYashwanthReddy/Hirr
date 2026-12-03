package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.modules.billing.usage.OverageCalculationService;
import com.hyrrapp.modules.billing.usage.UsagePeriodSummaryService;
import com.hyrrapp.modules.billing.usage.UsageReconciliationService;
import com.hyrrapp.modules.billing.usage.UsageRolloverService;
import com.hyrrapp.modules.billing.usage.dto.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/billing/admin/usage", "/api/super-admin/billing/usage"})
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
public class SuperAdminUsagePeriodController {

    private final UsagePeriodSummaryService periodSummaryService;
    private final UsageRolloverService rolloverService;
    private final OverageCalculationService overageCalculationService;
    private final UsageReconciliationService reconciliationService;

    @PostMapping("/periods/close")
    public ResponseEntity<UsagePeriodSummaryDto> closePeriod(
            @RequestBody PeriodCloseRequest request,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "admin";
        UsagePeriodSummaryDto summary = periodSummaryService.closePeriod(request, actor);
        return ResponseEntity.ok(summary);
    }

    @PostMapping("/periods/{periodId}/recalculate")
    public ResponseEntity<UsagePeriodSummaryDto> recalculatePeriod(
            @PathVariable Long periodId,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "admin";
        UsagePeriodSummaryDto summary = periodSummaryService.recalculatePeriod(periodId, actor);
        return ResponseEntity.ok(summary);
    }

    @GetMapping("/periods/{periodId}/preview")
    public ResponseEntity<PeriodRecalculationPreviewDto> previewRecalculation(
            @PathVariable Long periodId
    ) {
        return ResponseEntity.ok(periodSummaryService.previewRecalculation(periodId));
    }

    @GetMapping("/periods/{periodId}")
    public ResponseEntity<UsagePeriodSummaryDto> getPeriodDetails(@PathVariable Long periodId) {
        return ResponseEntity.ok(periodSummaryService.getPeriodSummary(periodId));
    }

    @GetMapping("/accounts/{billingAccountId}/periods")
    public ResponseEntity<Page<UsagePeriodSummaryDto>> getPeriodsForAccount(
            @PathVariable Long billingAccountId,
            Pageable pageable
    ) {
        return ResponseEntity.ok(periodSummaryService.getPeriodsForAccount(billingAccountId, pageable));
    }

    @GetMapping("/overages")
    public ResponseEntity<Page<UsageOverageDto>> getAllOverages(Pageable pageable) {
        return ResponseEntity.ok(overageCalculationService.getAllOverages(pageable));
    }

    @PostMapping("/overages/{overageId}/approve")
    public ResponseEntity<UsageOverageDto> approveOverage(
            @PathVariable Long overageId,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "admin";
        return ResponseEntity.ok(overageCalculationService.approveOverage(overageId, actor));
    }

    @PostMapping("/overages/{overageId}/invoice")
    public ResponseEntity<UsageOverageDto> invoiceOverage(
            @PathVariable Long overageId,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "admin";
        return ResponseEntity.ok(overageCalculationService.invoiceOverage(overageId, actor));
    }

    @GetMapping("/accounts/{billingAccountId}/rollovers")
    public ResponseEntity<List<UsageRolloverDto>> getRolloversForAccount(@PathVariable Long billingAccountId) {
        return ResponseEntity.ok(rolloverService.getActiveRolloversForAccount(billingAccountId));
    }

    @PostMapping("/reconciliation/inspect")
    public ResponseEntity<List<UsageReconciliationLogDto>> inspectDiscrepancies(
            @RequestParam Long billingAccountId,
            @RequestParam String metricKey
    ) {
        return ResponseEntity.ok(reconciliationService.inspectPeriodDiscrepancies(billingAccountId, metricKey));
    }

    @PostMapping("/reconciliation/{logId}/resolve")
    public ResponseEntity<UsageReconciliationLogDto> resolveDiscrepancy(
            @PathVariable Long logId,
            @RequestParam(defaultValue = "RECALCULATE") String action,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "admin";
        return ResponseEntity.ok(reconciliationService.resolveDiscrepancy(logId, action, actor));
    }

    @GetMapping("/reconciliation")
    public ResponseEntity<Page<UsageReconciliationLogDto>> getAllReconciliationLogs(Pageable pageable) {
        return ResponseEntity.ok(reconciliationService.getAllReconciliationLogs(pageable));
    }

    @GetMapping("/policies")
    public ResponseEntity<OveragePolicyDto> getPolicy(
            @RequestParam(required = false) Long billingAccountId,
            @RequestParam(required = false) Long planId,
            @RequestParam String metricKey
    ) {
        return ResponseEntity.ok(overageCalculationService.getEffectivePolicy(billingAccountId, planId, metricKey));
    }

    @PostMapping("/policies")
    public ResponseEntity<OveragePolicyDto> savePolicy(@RequestBody OveragePolicyDto policyDto) {
        return ResponseEntity.ok(overageCalculationService.savePolicy(policyDto));
    }
}
