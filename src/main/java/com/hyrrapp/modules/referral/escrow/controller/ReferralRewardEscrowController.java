package com.hyrrapp.modules.referral.escrow.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.escrow.dto.*;
import com.hyrrapp.modules.referral.escrow.enums.EscrowAllocationStatus;
import com.hyrrapp.modules.referral.escrow.enums.PendingPayableStatus;
import com.hyrrapp.modules.referral.escrow.service.ReferralRewardEscrowService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/companies/{companyId}/referral/escrow")
@RequiredArgsConstructor
@Slf4j
public class ReferralRewardEscrowController {

    private final ReferralRewardEscrowService escrowService;

    @PostMapping("/allocate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralRewardEscrowAllocationDto>> allocateRewardEscrow(
            @PathVariable Long companyId,
            @Valid @RequestBody AllocateRewardEscrowRequest request,
            Authentication authentication
    ) {
        ReferralRewardEscrowAllocationDto result = escrowService.allocateRewardEscrow(companyId, request, authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Referral reward allocated to escrow successfully", result));
    }

    @GetMapping("/allocations/{allocationId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralRewardEscrowAllocationDto>> getEscrowAllocationById(
            @PathVariable Long companyId,
            @PathVariable Long allocationId,
            Authentication authentication
    ) {
        ReferralRewardEscrowAllocationDto result = escrowService.getEscrowAllocationById(companyId, allocationId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Escrow allocation retrieved successfully", result));
    }

    @GetMapping("/allocations/ref/{reference}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralRewardEscrowAllocationDto>> getEscrowAllocationByReference(
            @PathVariable Long companyId,
            @PathVariable String reference,
            Authentication authentication
    ) {
        ReferralRewardEscrowAllocationDto result = escrowService.getEscrowAllocationByReference(companyId, reference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Escrow allocation retrieved successfully", result));
    }

    @GetMapping("/allocations")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
    public ResponseEntity<ApiResponse<Page<ReferralRewardEscrowAllocationDto>>> searchEscrowAllocations(
            @PathVariable Long companyId,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) Long beneficiaryUserId,
            @RequestParam(required = false) EscrowAllocationStatus status,
            @PageableDefault(size = 20) Pageable pageable,
            Authentication authentication
    ) {
        Page<ReferralRewardEscrowAllocationDto> result = escrowService.searchEscrowAllocations(
                companyId, campaignId, beneficiaryUserId, status, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Escrow allocations retrieved successfully", result));
    }

    @GetMapping("/payables/{payableId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralPendingPayableDto>> getPendingPayableById(
            @PathVariable Long companyId,
            @PathVariable Long payableId,
            Authentication authentication
    ) {
        ReferralPendingPayableDto result = escrowService.getPendingPayableById(companyId, payableId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Pending payable retrieved successfully", result));
    }

    @GetMapping("/payables/ref/{reference}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralPendingPayableDto>> getPendingPayableByReference(
            @PathVariable Long companyId,
            @PathVariable String reference,
            Authentication authentication
    ) {
        ReferralPendingPayableDto result = escrowService.getPendingPayableByReference(companyId, reference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Pending payable retrieved successfully", result));
    }

    @GetMapping("/payables")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
    public ResponseEntity<ApiResponse<Page<ReferralPendingPayableDto>>> searchPendingPayables(
            @PathVariable Long companyId,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) Long beneficiaryUserId,
            @RequestParam(required = false) PendingPayableStatus status,
            @PageableDefault(size = 20) Pageable pageable,
            Authentication authentication
    ) {
        Page<ReferralPendingPayableDto> result = escrowService.searchPendingPayables(
                companyId, campaignId, beneficiaryUserId, status, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Pending payables retrieved successfully", result));
    }

    @GetMapping("/audit-logs")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
    public ResponseEntity<ApiResponse<Page<EscrowAuditLogDto>>> getEscrowAuditLogs(
            @PathVariable Long companyId,
            @RequestParam(required = false) Long allocationId,
            @PageableDefault(size = 50) Pageable pageable,
            Authentication authentication
    ) {
        Page<EscrowAuditLogDto> result = escrowService.getEscrowAuditLogs(companyId, allocationId, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Escrow audit logs retrieved successfully", result));
    }
}

