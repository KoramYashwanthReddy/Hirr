package com.hyrrapp.search.personalization.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.personalization.dto.*;
import com.hyrrapp.search.personalization.model.PreferenceCategory;
import com.hyrrapp.search.personalization.service.SearchPreferencesService;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Locale;

/**
 * REST API Controller for Module 71: Personalized Search Preferences and Relevance Optimization.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/preferences")
@RequiredArgsConstructor
public class SearchPreferencesController {

    private final SearchPreferencesService preferencesService;

    /**
     * Retrieves the current search personalization preferences for the authenticated user.
     */
    @GetMapping
    public ResponseEntity<ApiResponse<SearchPreferencesDto>> getPreferences(
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        SearchPreferencesDto dto = preferencesService.getPreferences(principal);
        return ResponseEntity.ok(ApiResponse.success("Search preferences retrieved successfully", dto));
    }

    /**
     * Saves or updates complete search preferences for the authenticated user.
     */
    @PutMapping
    public ResponseEntity<ApiResponse<SearchPreferencesDto>> savePreferences(
            @RequestBody SearchPreferencesDto request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        try {
            SearchPreferencesDto updated = preferencesService.savePreferences(request, principal);
            return ResponseEntity.ok(ApiResponse.success("Search preferences updated successfully", updated));
        } catch (IllegalArgumentException e) {
            log.warn("Invalid search preferences payload: {}", e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage(), "INVALID_PREFERENCES"));
        }
    }

    /**
     * Updates an individual preference category (e.g. LOCATION, SKILLS, EXPERIENCE, PRESENTATION).
     */
    @PatchMapping("/category/{category}")
    public ResponseEntity<ApiResponse<SearchPreferencesDto>> updateCategory(
            @PathVariable("category") String categoryStr,
            @RequestBody UpdatePreferenceCategoryRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        try {
            PreferenceCategory cat = PreferenceCategory.valueOf(categoryStr.toUpperCase(Locale.ROOT));
            SearchPreferencesDto updated = preferencesService.updateCategory(cat, request, principal);
            return ResponseEntity.ok(ApiResponse.success("Preference category updated successfully", updated));
        } catch (IllegalArgumentException e) {
            log.warn("Invalid preference category [{}]: {}", categoryStr, e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error("Invalid preference category: " + e.getMessage(), "INVALID_CATEGORY"));
        }
    }

    /**
     * Resets preferences to system defaults for the authenticated user.
     */
    @DeleteMapping
    public ResponseEntity<ApiResponse<SearchPreferencesDto>> resetPreferences(
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        SearchPreferencesDto resetDto = preferencesService.resetPreferences(principal);
        return ResponseEntity.ok(ApiResponse.success("Search preferences reset to default values", resetDto));
    }

    /**
     * Toggles personalization enabled/disabled state without clearing saved preferences.
     */
    @PostMapping("/toggle")
    public ResponseEntity<ApiResponse<SearchPreferencesDto>> togglePersonalization(
            @RequestParam(name = "enabled", defaultValue = "true") boolean enabled,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        SearchPreferencesDto updated = preferencesService.togglePersonalization(enabled, principal);
        return ResponseEntity.ok(ApiResponse.success("Personalization toggled successfully", updated));
    }

    /**
     * Previews how the user's active preferences apply to search results.
     */
    @PostMapping("/preview")
    public ResponseEntity<ApiResponse<PersonalizationPreviewDto>> previewPersonalization(
            @RequestParam(required = false, name = "query") String query,
            @RequestParam(required = false, name = "sampleJobId") Long sampleJobId,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        PersonalizationPreviewDto preview = preferencesService.previewPersonalization(query, sampleJobId, principal);
        return ResponseEntity.ok(ApiResponse.success("Personalization preview generated successfully", preview));
    }

    /**
     * Returns resolved effective preferences, highlighting any preferences overridden by active search query criteria.
     */
    @GetMapping("/effective")
    public ResponseEntity<ApiResponse<EffectivePreferencesDto>> getEffectivePreferences(
            @RequestParam(required = false, name = "location") String location,
            @RequestParam(required = false, name = "workMode") String workMode,
            @RequestParam(required = false, name = "employmentType") String employmentType,
            @RequestParam(required = false, name = "skills") String skills,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        EffectivePreferencesDto effective = preferencesService.getEffectivePreferences(
                location, workMode, employmentType, skills, principal
        );
        return ResponseEntity.ok(ApiResponse.success("Effective preferences resolved successfully", effective));
    }
}

