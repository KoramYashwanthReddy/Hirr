package com.hyrrapp.modules.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.personalization.dto.SearchPreferencesDtos.*;
import com.hyrrapp.modules.search.personalization.service.SearchPreferencesService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/search/preferences")
@RequiredArgsConstructor
public class SearchPreferencesController {

    private final SearchPreferencesService preferencesService;

    @GetMapping
    public ResponseEntity<ApiResponse<SearchPreferencesDto>> getPreferences(
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        SearchPreferencesDto dto = preferencesService.getPreferences(userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Search preferences retrieved successfully", dto));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<SearchPreferencesDto>> savePreferences(
            @RequestBody SearchPreferencesDto request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        try {
            SearchPreferencesDto updated = preferencesService.savePreferences(request, userPrincipal);
            return ResponseEntity.ok(ApiResponse.success("Search preferences updated successfully", updated));
        } catch (IllegalArgumentException e) {
            log.warn("Invalid search preferences payload: {}", e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @PatchMapping("/category/{category}")
    public ResponseEntity<ApiResponse<SearchPreferencesDto>> updateCategory(
            @PathVariable("category") String category,
            @RequestBody UpdatePreferenceCategoryRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        try {
            SearchPreferencesDto updated = preferencesService.updateCategory(category, request, userPrincipal);
            return ResponseEntity.ok(ApiResponse.success("Preference category updated successfully", updated));
        } catch (IllegalArgumentException e) {
            log.warn("Invalid preference category [{}]: {}", category, e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @DeleteMapping
    public ResponseEntity<ApiResponse<SearchPreferencesDto>> resetPreferences(
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        SearchPreferencesDto resetDto = preferencesService.resetPreferences(userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Search preferences reset to default values", resetDto));
    }

    @PostMapping("/toggle")
    public ResponseEntity<ApiResponse<SearchPreferencesDto>> togglePersonalization(
            @RequestParam(name = "enabled", defaultValue = "true") boolean enabled,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        SearchPreferencesDto updated = preferencesService.togglePersonalization(enabled, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Personalization toggled successfully", updated));
    }

    @PostMapping("/preview")
    public ResponseEntity<ApiResponse<PersonalizationPreviewDto>> previewPersonalization(
            @RequestParam(required = false, name = "query") String query,
            @RequestParam(required = false, name = "sampleJobId") Long sampleJobId,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        PersonalizationPreviewDto preview = preferencesService.previewPersonalization(query, sampleJobId, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Personalization preview generated successfully", preview));
    }

    @GetMapping("/effective")
    public ResponseEntity<ApiResponse<EffectivePreferencesDto>> getEffectivePreferences(
            @RequestParam(required = false, name = "location") String location,
            @RequestParam(required = false, name = "workMode") String workMode,
            @RequestParam(required = false, name = "employmentType") String employmentType,
            @RequestParam(required = false, name = "skills") String skills,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        EffectivePreferencesDto effective = preferencesService.getEffectivePreferences(
                location, workMode, employmentType, skills, userPrincipal
        );
        return ResponseEntity.ok(ApiResponse.success("Effective preferences resolved successfully", effective));
    }
}

