package com.hyrrapp.modules.referral.budget.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.budget.dto.*;
import com.hyrrapp.modules.referral.budget.enums.BountyReservationStatus;
import com.hyrrapp.modules.referral.budget.service.CampaignBudgetReservationService;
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
@RequestMapping("/api/v1/companies/{companyId}/referral-campaigns/{campaignId}")
@RequiredArgsConstructor
public class CampaignBudgetReservationController {

    private final CampaignBudgetReservationService budgetService;

    @GetMapping("/budget")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<CampaignBudgetDto>> getCampaignBudget(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @RequestParam(required = false) String currency,
            Authentication authentication) {

        CampaignBudgetDto budget = budgetService.getOrCreateCampaignBudget(companyId, campaignId, currency, authentication);
        return ResponseEntity.ok(ApiResponse.success("Campaign referral budget retrieved successfully", budget));
    }

    @PostMapping("/budget/allocations")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CampaignBudgetAllocationDto>> allocateBudget(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @Valid @RequestBody AllocateCampaignBudgetRequest request,
            Authentication authentication) {

        CampaignBudgetAllocationDto allocation = budgetService.allocateBudget(companyId, campaignId, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Budget allocated from company referral funding successfully", allocation));
    }

    @PatchMapping("/budget")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CampaignBudgetDto>> modifyBudget(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @Valid @RequestBody ModifyCampaignBudgetRequest request,
            Authentication authentication) {

        CampaignBudgetDto updated = budgetService.modifyBudget(companyId, campaignId, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Campaign budget modified successfully", updated));
    }

    @GetMapping("/budget/allocations")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<Page<CampaignBudgetAllocationDto>>> getAllocations(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication) {

        Page<CampaignBudgetAllocationDto> page = budgetService.getAllocations(companyId, campaignId, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Campaign budget allocation history retrieved", page));
    }

    @PostMapping("/reservations")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CampaignBountyReservationDto>> reserveBounty(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @Valid @RequestBody CreateBountyReservationRequest request,
            Authentication authentication) {

        CampaignBountyReservationDto reservation = budgetService.reserveBounty(companyId, campaignId, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Bounty obligation reserved against campaign budget", reservation));
    }

    @PostMapping("/reservations/{reservationReference}/release")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CampaignBountyReservationDto>> releaseReservation(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @PathVariable String reservationReference,
            @Valid @RequestBody ReleaseBountyReservationRequest request,
            Authentication authentication) {

        CampaignBountyReservationDto released = budgetService.releaseBountyReservation(companyId, campaignId, reservationReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Bounty reservation released back to available budget", released));
    }

    @PostMapping("/reservations/{reservationReference}/consume")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CampaignBountyReservationDto>> consumeReservation(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @PathVariable String reservationReference,
            @Valid @RequestBody ConsumeBountyReservationRequest request,
            Authentication authentication) {

        CampaignBountyReservationDto consumed = budgetService.consumeBountyReservation(companyId, campaignId, reservationReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Bounty reservation transitioned to consumed", consumed));
    }

    @GetMapping("/reservations/{reservationReference}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<CampaignBountyReservationDto>> getReservation(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @PathVariable String reservationReference,
            Authentication authentication) {

        CampaignBountyReservationDto reservation = budgetService.getReservation(companyId, campaignId, reservationReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Bounty reservation retrieved", reservation));
    }

    @GetMapping("/reservations")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<Page<CampaignBountyReservationDto>>> getReservations(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @RequestParam(required = false) BountyReservationStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication) {

        Page<CampaignBountyReservationDto> page = budgetService.getReservations(companyId, campaignId, status, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Campaign bounty reservations retrieved", page));
    }

    @GetMapping("/budget/audit-logs")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<Page<CampaignBudgetAuditLogDto>>> getAuditLogs(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication) {

        Page<CampaignBudgetAuditLogDto> page = budgetService.getAuditLogs(companyId, campaignId, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Campaign budget audit logs retrieved", page));
    }
}

