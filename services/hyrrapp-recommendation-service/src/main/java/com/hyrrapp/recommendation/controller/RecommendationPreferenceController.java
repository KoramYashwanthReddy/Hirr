package com.hyrrapp.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.recommendation.dto.UserRecommendationPreferenceDto;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;
import com.hyrrapp.recommendation.service.RecommendationPreferenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/recommendations/preferences")
@RequiredArgsConstructor
@Slf4j
public class RecommendationPreferenceController {

    private final RecommendationPreferenceService preferenceService;

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<UserRecommendationPreferenceDto>> getPreferences(
            @AuthenticationPrincipal RecommendationPrincipal principal
    ) {
        UserRecommendationPreferenceDto preferences = preferenceService.getPreferences(principal);
        return ResponseEntity.ok(ApiResponse.success(preferences));
    }

    @PutMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<UserRecommendationPreferenceDto>> updatePreferences(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @Valid @RequestBody UserRecommendationPreferenceDto dto
    ) {
        UserRecommendationPreferenceDto updated = preferenceService.updatePreferences(principal, dto);
        return ResponseEntity.ok(ApiResponse.success("Recommendation preferences updated successfully", updated));
    }

    @PatchMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<UserRecommendationPreferenceDto>> patchPreferences(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @RequestBody UserRecommendationPreferenceDto dto
    ) {
        UserRecommendationPreferenceDto updated = preferenceService.patchPreferences(principal, dto);
        return ResponseEntity.ok(ApiResponse.success("Recommendation preferences updated successfully", updated));
    }

    @DeleteMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> resetPreferences(
            @AuthenticationPrincipal RecommendationPrincipal principal
    ) {
        preferenceService.resetPreferences(principal);
        return ResponseEntity.ok(ApiResponse.success("Recommendation preferences reset to enterprise defaults", null));
    }

    @GetMapping("/options")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getOptions() {
        Map<String, Object> options = Map.of(
                "supportedCategories", preferenceService.getSupportedCategories(),
                "discoveryPaces", java.util.List.of("EXPLORATORY", "BALANCED", "STRICT"),
                "defaultThreshold", 70,
                "minThreshold", 50,
                "maxThreshold", 95,
                "defaults", preferenceService.getDefaultPreferences()
        );
        return ResponseEntity.ok(ApiResponse.success(options));
    }
}
