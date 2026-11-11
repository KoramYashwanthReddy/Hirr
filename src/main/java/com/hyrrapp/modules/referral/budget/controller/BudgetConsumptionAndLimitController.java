package com.hyrrapp.modules.referral.budget.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.budget.dto.*;
import com.hyrrapp.modules.referral.budget.service.BudgetConsumptionAndLimitService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/companies/{companyId}")
@RequiredArgsConstructor
public class BudgetConsumptionAndLimitController {

    private final BudgetConsumptionAndLimitService consumptionService;

    @GetMapping("/financial-limits")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralFinancialLimitsDto>> getCompanyFinancialLimits(
            @PathVariable Long companyId,
            Authentication authentication) {

        ReferralFinancialLimitsDto limits = consumptionService.getFinancialLimits(companyId, null, authentication);
        return ResponseEntity.ok(ApiResponse.success("Company financial limits retrieved", limits));
    }

    @GetMapping("/referral-campaigns/{campaignId}/financial-limits")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralFinancialLimitsDto>> getCampaignFinancialLimits(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            Authentication authentication) {

        ReferralFinancialLimitsDto limits = consumptionService.getFinancialLimits(companyId, campaignId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Campaign financial limits retrieved", limits));
    }

    @PutMapping("/financial-limits")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralFinancialLimitsDto>> configureCompanyFinancialLimits(
            @PathVariable Long companyId,
            @Valid @RequestBody ConfigureFinancialLimitsRequest request,
            Authentication authentication) {

        ReferralFinancialLimitsDto configured = consumptionService.configureFinancialLimits(companyId, null, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Company financial limits updated successfully", configured));
    }

    @PutMapping("/referral-campaigns/{campaignId}/financial-limits")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralFinancialLimitsDto>> configureCampaignFinancialLimits(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @Valid @RequestBody ConfigureFinancialLimitsRequest request,
            Authentication authentication) {

        ReferralFinancialLimitsDto configured = consumptionService.configureFinancialLimits(companyId, campaignId, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Campaign financial limits updated successfully", configured));
    }

    @PostMapping("/financial-limits/lock")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralFinancialLimitsDto>> setCompanyFinancialLock(
            @PathVariable Long companyId,
            @Valid @RequestBody FinancialLockRequest request,
            Authentication authentication) {

        ReferralFinancialLimitsDto result = consumptionService.setFinancialLock(companyId, null, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Company financial lock updated successfully", result));
    }

    @PostMapping("/referral-campaigns/{campaignId}/financial-limits/lock")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralFinancialLimitsDto>> setCampaignFinancialLock(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @Valid @RequestBody FinancialLockRequest request,
            Authentication authentication) {

        ReferralFinancialLimitsDto result = consumptionService.setFinancialLock(companyId, campaignId, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Campaign financial lock updated successfully", result));
    }

    @PostMapping("/reservations/expire-stale")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ExpiredReservationsSummaryDto>> expireStaleReservations(
            @PathVariable Long companyId,
            Authentication authentication) {

        ExpiredReservationsSummaryDto summary = consumptionService.expireStaleReservations(companyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Stale reservations expired successfully", summary));
    }

    @GetMapping("/consumptions")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<Page<ReferralBudgetConsumptionDto>>> getCompanyConsumptions(
            @PathVariable Long companyId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication) {

        Page<ReferralBudgetConsumptionDto> page = consumptionService.getConsumptions(companyId, null, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Company budget consumptions retrieved", page));
    }

    @GetMapping("/referral-campaigns/{campaignId}/consumptions")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<Page<ReferralBudgetConsumptionDto>>> getCampaignConsumptions(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication) {

        Page<ReferralBudgetConsumptionDto> page = consumptionService.getConsumptions(companyId, campaignId, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Campaign budget consumptions retrieved", page));
    }
}

