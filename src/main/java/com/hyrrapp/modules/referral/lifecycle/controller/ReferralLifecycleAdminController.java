package com.hyrrapp.modules.referral.lifecycle.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.lifecycle.dto.AdminLifecycleOverrideRequest;
import com.hyrrapp.modules.referral.lifecycle.dto.ReferralTransitionResultDto;
import com.hyrrapp.modules.referral.lifecycle.service.ReferralLifecycleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Administrative controller for Module 31: Referral Lifecycle State Machine & Transition Validation.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/admin/referral-lifecycle")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class ReferralLifecycleAdminController {

    private final ReferralLifecycleService lifecycleService;

    @PostMapping("/{submissionId}/override")
    public ResponseEntity<ApiResponse<ReferralTransitionResultDto>> executeAdminOverride(
            @PathVariable Long submissionId,
            @Valid @RequestBody AdminLifecycleOverrideRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("Administrator {} executing lifecycle override for referral submission ID {} to state {}",
                principal != null ? principal.getId() : "anonymous", submissionId, request.getTargetState());
        ReferralTransitionResultDto result = lifecycleService.executeAdminOverride(submissionId, request, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}
