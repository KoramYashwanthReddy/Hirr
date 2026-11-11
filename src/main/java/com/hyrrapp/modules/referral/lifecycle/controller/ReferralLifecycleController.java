package com.hyrrapp.modules.referral.lifecycle.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.lifecycle.dto.*;
import com.hyrrapp.modules.referral.lifecycle.service.ReferralLifecycleService;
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

import java.util.List;

/**
 * Controller for Module 31: Referral Lifecycle State Machine & Transition Validation.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/referral/lifecycle")
@RequiredArgsConstructor
public class ReferralLifecycleController {

    private final ReferralLifecycleService lifecycleService;

    @GetMapping("/{submissionId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralLifecycleStateDto>> getLifecycleState(
            @PathVariable Long submissionId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("User {} fetching lifecycle state for referral submission ID {}",
                principal != null ? principal.getId() : "anonymous", submissionId);
        ReferralLifecycleStateDto result = lifecycleService.getLifecycleState(submissionId, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/{submissionId}/available-transitions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<AvailableTransitionDto>>> getAvailableTransitions(
            @PathVariable Long submissionId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("User {} fetching available transitions for referral submission ID {}",
                principal != null ? principal.getId() : "anonymous", submissionId);
        List<AvailableTransitionDto> result = lifecycleService.getAvailableTransitions(submissionId, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/{submissionId}/transition")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralTransitionResultDto>> executeTransition(
            @PathVariable Long submissionId,
            @Valid @RequestBody ExecuteTransitionRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("User {} executing lifecycle transition {} for referral submission ID {}",
                principal != null ? principal.getId() : "anonymous", request.getTransitionId(), submissionId);
        ReferralTransitionResultDto result = lifecycleService.executeTransition(submissionId, request, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/{submissionId}/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<ReferralLifecycleHistoryDto>>> getTransitionHistory(
            @PathVariable Long submissionId,
            @PageableDefault(size = 20) Pageable pageable,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("User {} fetching lifecycle history for referral submission ID {}",
                principal != null ? principal.getId() : "anonymous", submissionId);
        Page<ReferralLifecycleHistoryDto> result = lifecycleService.getTransitionHistory(submissionId, pageable, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}
