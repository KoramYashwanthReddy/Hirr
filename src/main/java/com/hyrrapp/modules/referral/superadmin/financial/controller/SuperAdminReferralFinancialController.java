package com.hyrrapp.modules.referral.superadmin.financial.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.enums.CreditReconciliationCategory;
import com.hyrrapp.modules.referral.credits.enums.CreditReconciliationFindingStatus;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditTransactionType;
import com.hyrrapp.modules.referral.superadmin.financial.dto.*;
import com.hyrrapp.modules.referral.superadmin.financial.service.SuperAdminReferralFinancialService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

/**
 * Super Admin REST Controller for Module 86:
 * Cross-Tenant Financial Funding, Credit Liability & Reconciliation Dashboard.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/superadmin/referrals/financial", "/api/superadmin/referrals/financial"})
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('SYSTEM_ADMIN') or hasRole('ADMIN') or hasAuthority('FINANCIAL_RECONCILIATION_VIEW') or hasAuthority('FINANCIAL_AUDIT_MANAGE') or hasAuthority('REFERRAL_FINANCIAL_MANAGE')")
public class SuperAdminReferralFinancialController {

    private final SuperAdminReferralFinancialService financialService;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<PlatformFinancialOverviewDto>> getPlatformOverview(
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate
    ) {
        log.debug("SuperAdmin getPlatformOverview requested: preset={}, startDate={}, endDate={}", preset, startDate, endDate);
        PlatformFinancialOverviewDto overview = financialService.getPlatformOverview(preset, startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success("Platform financial overview retrieved successfully", overview));
    }

    @GetMapping("/exposure")
    public ResponseEntity<ApiResponse<CreditExposureBreakdownDto>> getCreditExposureBreakdown() {
        log.debug("SuperAdmin getCreditExposureBreakdown requested");
        CreditExposureBreakdownDto exposure = financialService.getCreditExposureBreakdown();
        return ResponseEntity.ok(ApiResponse.success("Credit exposure breakdown retrieved successfully", exposure));
    }

    @GetMapping("/tenants")
    public ResponseEntity<ApiResponse<Page<TenantCreditSummaryDto>>> getTenantSummaries(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @PageableDefault(size = 15, sort = "name", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        log.debug("SuperAdmin getTenantSummaries requested: search={}, pageable={}", search, pageable);
        Page<TenantCreditSummaryDto> tenants = financialService.getTenantSummaries(search, pageable, startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success("Tenant credit summaries retrieved successfully", tenants));
    }

    @GetMapping("/tenants/{companyId}")
    public ResponseEntity<ApiResponse<TenantCreditSummaryDto>> getTenantDetail(
            @PathVariable Long companyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate
    ) {
        log.debug("SuperAdmin getTenantDetail requested: companyId={}", companyId);
        TenantCreditSummaryDto detail = financialService.getTenantDetail(companyId, startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success("Tenant credit detail retrieved successfully", detail));
    }

    @GetMapping("/campaigns")
    public ResponseEntity<ApiResponse<Page<CampaignAllocationSummaryDto>>> getCampaignAllocations(
            @RequestParam(required = false) Long companyId,
            @PageableDefault(size = 15, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        log.debug("SuperAdmin getCampaignAllocations requested: companyId={}, pageable={}", companyId, pageable);
        Page<CampaignAllocationSummaryDto> campaigns = financialService.getCampaignAllocations(companyId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Campaign budget allocations retrieved successfully", campaigns));
    }

    @GetMapping("/reconciliation/summary")
    public ResponseEntity<ApiResponse<FinancialReconciliationSummaryDto>> getLatestReconciliationSummary() {
        log.debug("SuperAdmin getLatestReconciliationSummary requested");
        FinancialReconciliationSummaryDto summary = financialService.getLatestReconciliationSummary();
        return ResponseEntity.ok(ApiResponse.success("Reconciliation summary retrieved successfully", summary));
    }

    @GetMapping("/reconciliation/runs")
    public ResponseEntity<ApiResponse<Page<FinancialReconciliationRunDto>>> getReconciliationRuns(
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        log.debug("SuperAdmin getReconciliationRuns requested: pageable={}", pageable);
        Page<FinancialReconciliationRunDto> runs = financialService.getReconciliationRuns(pageable);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation runs retrieved successfully", runs));
    }

    @GetMapping("/reconciliation/findings")
    public ResponseEntity<ApiResponse<Page<FinancialReconciliationFindingDto>>> getReconciliationFindings(
            @RequestParam(required = false) CreditReconciliationCategory category,
            @RequestParam(required = false) CreditReconciliationFindingStatus status,
            @RequestParam(required = false) Long companyId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        log.debug("SuperAdmin getReconciliationFindings requested: category={}, status={}, companyId={}", category, status, companyId);
        Page<FinancialReconciliationFindingDto> findings = financialService.getReconciliationFindings(category, status, companyId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation findings retrieved successfully", findings));
    }

    @PostMapping("/reconciliation/execute")
    public ResponseEntity<ApiResponse<FinancialReconciliationRunDto>> executeReadOnlyReconciliation(
            @RequestBody(required = false) ExecuteFinancialReconciliationRequest request,
            Authentication authentication
    ) {
        Long userId = extractUserId(authentication);
        log.warn("SuperAdmin requesting read-only financial reconciliation: scope={}, companyId={}, initiatedBy={}",
                request != null ? request.getScope() : "ALL",
                request != null ? request.getCompanyId() : "ALL",
                userId);

        FinancialReconciliationRunDto run = financialService.executeReadOnlyReconciliation(request, userId);
        return ResponseEntity.ok(ApiResponse.success("Read-only financial reconciliation executed successfully", run));
    }

    @GetMapping("/drilldown/transactions")
    public ResponseEntity<ApiResponse<Page<FinancialDrilldownTransactionDto>>> getTransactionDrilldown(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long accountPositionId,
            @RequestParam(required = false) HirrCreditTransactionType transactionType,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        log.debug("SuperAdmin getTransactionDrilldown requested: companyId={}, accountPositionId={}, txType={}",
                companyId, accountPositionId, transactionType);
        Page<FinancialDrilldownTransactionDto> transactions = financialService.getTransactionDrilldown(companyId, accountPositionId, transactionType, pageable);
        return ResponseEntity.ok(ApiResponse.success("Financial drilldown transactions retrieved successfully", transactions));
    }

    private Long extractUserId(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal p) {
            return p.getId();
        }
        return 1L; // Super Admin default fallback
    }
}

