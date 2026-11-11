package com.hyrrapp.modules.referral.hiring.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.hiring.dto.HiringRewardEligibilityDto;
import com.hyrrapp.modules.referral.hiring.dto.ResolveHiringRewardRequest;
import com.hyrrapp.modules.referral.hiring.service.HiringOutcomeVerificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Admin operations controller for Module 34: Verified Hiring, Offer Acceptance & Joining Confirmation.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/admin/referral/hiring")
@RequiredArgsConstructor
public class ReferralHiringVerificationAdminController {

    private final HiringOutcomeVerificationService hiringVerificationService;

    @GetMapping("/pending-review")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<Page<HiringRewardEligibilityDto>>> getPendingReviewEligibilities(
            @RequestParam(required = false) Long companyId,
            @PageableDefault(size = 20) Pageable pageable,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Page<HiringRewardEligibilityDto> result =
                hiringVerificationService.getPendingRewardEligibilities(companyId, pageable, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/reward/{eligibilityId}/resolve")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<HiringRewardEligibilityDto>> resolvePendingReward(
            @PathVariable Long eligibilityId,
            @Valid @RequestBody ResolveHiringRewardRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("Admin {} resolving pending reward eligibility {} with decision {}",
                principal != null ? principal.getId() : "anonymous", eligibilityId, request.getDecision());
        HiringRewardEligibilityDto result =
                hiringVerificationService.resolvePendingRewardEligibility(eligibilityId, request, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}

