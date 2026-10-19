package com.hyrrapp.modules.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.response.BehavioralIntentSummaryDto;
import com.hyrrapp.modules.recommendation.dto.response.ProfileRebuildResponseDto;
import com.hyrrapp.modules.recommendation.dto.response.UserInterestProfileDto;
import com.hyrrapp.modules.recommendation.service.UserInterestProfilingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing user interest profiling and behavioral intent inspection endpoints.
 * Administrative accounts (ADMIN / SUPER_ADMIN) are strictly excluded from personal candidate profiling.
 */
@RestController
@RequestMapping("/api/v1/recommendations/profile")
@RequiredArgsConstructor
@Slf4j
public class UserInterestProfileController {

    private final UserInterestProfilingService profilingService;

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<UserInterestProfileDto>> getMyProfile(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        UserInterestProfileDto profile = profilingService.getEffectiveProfile(principal);
        return ResponseEntity.ok(ApiResponse.success(profile));
    }

    @GetMapping("/intent")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<BehavioralIntentSummaryDto>> getMyBehavioralIntent(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        BehavioralIntentSummaryDto intent = profilingService.getBehavioralIntent(principal);
        return ResponseEntity.ok(ApiResponse.success(intent));
    }

    @PostMapping("/refresh")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ProfileRebuildResponseDto>> refreshProfile(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        ProfileRebuildResponseDto response = profilingService.rebuildProfile(principal);
        return ResponseEntity.ok(ApiResponse.success("User interest profile successfully recomputed and refreshed", response));
    }
}
