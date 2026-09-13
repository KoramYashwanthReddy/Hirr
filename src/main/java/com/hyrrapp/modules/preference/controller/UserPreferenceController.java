package com.hyrrapp.modules.preference.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.preference.dto.UserPreferenceRequest;
import com.hyrrapp.modules.preference.dto.UserPreferenceResponse;
import com.hyrrapp.modules.preference.service.UserPreferenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/preferences")
@RequiredArgsConstructor
public class UserPreferenceController {

    private final UserPreferenceService preferenceService;

    @GetMapping
    public ResponseEntity<ApiResponse<UserPreferenceResponse>> getPreferences(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        UserPreferenceResponse response = preferenceService.getPreferences(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("User preferences retrieved successfully", response));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<UserPreferenceResponse>> updatePreferences(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody UserPreferenceRequest request
    ) {
        UserPreferenceResponse response = preferenceService.updatePreferences(userDetails.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("User preferences updated successfully", response));
    }

    @PatchMapping
    public ResponseEntity<ApiResponse<UserPreferenceResponse>> patchPreferences(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody UserPreferenceRequest request
    ) {
        UserPreferenceResponse response = preferenceService.patchPreferences(userDetails.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("User preferences patched successfully", response));
    }

    @PostMapping("/reset")
    public ResponseEntity<ApiResponse<UserPreferenceResponse>> resetPreferences(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        UserPreferenceResponse response = preferenceService.resetPreferences(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("User preferences reset to default successfully", response));
    }
}
