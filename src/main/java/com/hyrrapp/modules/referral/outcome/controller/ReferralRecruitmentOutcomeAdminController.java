package com.hyrrapp.modules.referral.outcome.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.outcome.dto.EarlyTerminationDto;
import com.hyrrapp.modules.referral.outcome.dto.ResolveEarlyTerminationRequest;
import com.hyrrapp.modules.referral.outcome.service.RecruitmentOutcomeManagementService;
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
 * Admin operations controller for Module 35: Candidate Rejection, Withdrawal, Cancellation & Early Termination Handling.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/admin/referral/outcomes")
@RequiredArgsConstructor
public class ReferralRecruitmentOutcomeAdminController {

    private final RecruitmentOutcomeManagementService outcomeManagementService;

    @GetMapping("/early-termination/pending-review")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<Page<EarlyTerminationDto>>> listPendingEarlyTerminations(
            @RequestParam(required = false) Long companyId,
            @PageableDefault(size = 20) Pageable pageable,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Page<EarlyTerminationDto> result =
                outcomeManagementService.listPendingEarlyTerminations(companyId, pageable, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/early-termination/{earlyTerminationId}/resolve")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<EarlyTerminationDto>> resolveEarlyTermination(
            @PathVariable Long earlyTerminationId,
            @Valid @RequestBody ResolveEarlyTerminationRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("Admin {} resolving early termination record {} with decision {}",
                principal != null ? principal.getId() : "anonymous", earlyTerminationId,
                request != null ? request.getDecision() : "null");
        EarlyTerminationDto result =
                outcomeManagementService.resolveEarlyTermination(earlyTerminationId, request, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}

