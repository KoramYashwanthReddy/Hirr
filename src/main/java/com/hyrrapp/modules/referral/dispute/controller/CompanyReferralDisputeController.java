package com.hyrrapp.modules.referral.dispute.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dispute.dto.ReferralDisputeDetailDto;
import com.hyrrapp.modules.referral.dispute.dto.ReferralDisputeSummaryDto;
import com.hyrrapp.modules.referral.dispute.enums.DisputeStatus;
import com.hyrrapp.modules.referral.dispute.service.ReferralDisputeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/**
 * Company-scoped Referral Dispute Oversight Controller (Module 87).
 * Strictly enforces tenant boundaries: company owners/admins/recruiters can only access disputes within their company.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/company/{companyId}/referrals/disputes", "/api/company/{companyId}/referrals/disputes"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
public class CompanyReferralDisputeController {

    private final ReferralDisputeService disputeService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<ReferralDisputeSummaryDto>>> getCompanyDisputes(
            @PathVariable Long companyId,
            @RequestParam(required = false) DisputeStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication
    ) {
        log.debug("Get company disputes for companyId={}, status={}", companyId, status);
        Page<ReferralDisputeSummaryDto> page = disputeService.getCompanyDisputes(companyId, status, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Company referral disputes retrieved successfully", page));
    }

    @GetMapping("/{disputeReference}")
    public ResponseEntity<ApiResponse<ReferralDisputeDetailDto>> getCompanyDisputeDetail(
            @PathVariable Long companyId,
            @PathVariable String disputeReference,
            Authentication authentication
    ) {
        log.debug("Get company dispute detail companyId={}, ref={}", companyId, disputeReference);
        ReferralDisputeDetailDto detail = disputeService.getDisputeDetail(disputeReference, authentication);
        if (!detail.getCompanyId().equals(companyId)) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error("Dispute does not belong to specified company"));
        }
        return ResponseEntity.ok(ApiResponse.success("Dispute details retrieved successfully", detail));
    }
}

