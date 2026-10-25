package com.hyrrapp.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.recommendation.dto.UserInterestProfileDto;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;
import com.hyrrapp.recommendation.service.UserInterestProfilingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/recommendations/profile")
@RequiredArgsConstructor
@Slf4j
public class UserInterestProfileController {

    private final UserInterestProfilingService profilingService;

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<UserInterestProfileDto>> getMyProfile(
            @AuthenticationPrincipal RecommendationPrincipal principal
    ) {
        UserInterestProfileDto profile = profilingService.getEffectiveProfile(principal);
        return ResponseEntity.ok(ApiResponse.success(profile));
    }

    @GetMapping("/intent")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getMyBehavioralIntent(
            @AuthenticationPrincipal RecommendationPrincipal principal
    ) {
        Map<String, Object> intent = profilingService.getBehavioralIntent(principal);
        return ResponseEntity.ok(ApiResponse.success(intent));
    }

    @PostMapping("/refresh")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<UserInterestProfileDto>> refreshProfile(
            @AuthenticationPrincipal RecommendationPrincipal principal
    ) {
        UserInterestProfileDto response = profilingService.rebuildProfile(principal);
        return ResponseEntity.ok(ApiResponse.success("User interest profile successfully recomputed and refreshed", response));
    }
}
