package com.hyrrapp.modules.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationPreferencesDto;
import com.hyrrapp.modules.recommendation.service.RecommendationPreferenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST API endpoints for user recommendation preference customization.
 */
@RestController
@RequestMapping("/api/v1/recommendations/preferences")
@RequiredArgsConstructor
@Slf4j
public class RecommendationPreferenceController {

    private final RecommendationPreferenceService preferenceService;

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecommendationPreferencesDto>> getPreferences(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        RecommendationPreferencesDto preferences = preferenceService.getPreferences(principal);
        return ResponseEntity.ok(ApiResponse.success(preferences));
    }

    @PutMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecommendationPreferencesDto>> updatePreferences(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody RecommendationPreferencesDto dto
    ) {
        RecommendationPreferencesDto updated = preferenceService.updatePreferences(principal, dto);
        return ResponseEntity.ok(ApiResponse.success("Recommendation preferences updated successfully", updated));
    }

    @PatchMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecommendationPreferencesDto>> patchPreferences(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody RecommendationPreferencesDto dto
    ) {
        RecommendationPreferencesDto updated = preferenceService.patchPreferences(principal, dto);
        return ResponseEntity.ok(ApiResponse.success("Recommendation preferences updated successfully", updated));
    }

    @DeleteMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> resetPreferences(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        preferenceService.resetPreferences(principal);
        return ResponseEntity.ok(ApiResponse.success("Recommendation preferences reset to enterprise defaults", null));
    }

    @GetMapping("/options")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getOptions() {
        Map<String, Object> options = Map.of(
                "supportedCategories", preferenceService.getSupportedCategories(),
                "discoveryPaces", List.of("EXPLORATORY", "BALANCED", "STRICT"),
                "defaultThreshold", 70,
                "minThreshold", 50,
                "maxThreshold", 95,
                "defaults", preferenceService.getDefaultPreferences()
        );
        return ResponseEntity.ok(ApiResponse.success(options));
    }
}
