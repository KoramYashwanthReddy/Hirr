package com.hyrrapp.modules.user.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.dto.privacy.ProfilePrivacyResponse;
import com.hyrrapp.modules.user.dto.privacy.UpdateProfilePrivacyRequest;
import com.hyrrapp.modules.user.service.ProfilePrivacyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/profile/privacy", "/api/v1/profile/privacy", "/api/users/me/profile/privacy"})
@RequiredArgsConstructor
public class ProfilePrivacyController {

    private final ProfilePrivacyService privacyService;

    @GetMapping
    public ResponseEntity<ApiResponse<ProfilePrivacyResponse>> getMyPrivacySettings(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        if (userPrincipal == null) {
            throw new UnauthorizedException("Authentication is required to view privacy settings");
        }
        ProfilePrivacyResponse response = privacyService.getPrivacySettings(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Profile privacy settings retrieved successfully", response));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<ProfilePrivacyResponse>> updateMyPrivacySettings(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody UpdateProfilePrivacyRequest request) {
        if (userPrincipal == null) {
            throw new UnauthorizedException("Authentication is required to update privacy settings");
        }
        ProfilePrivacyResponse response = privacyService.updatePrivacySettings(userPrincipal.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("Profile privacy settings updated successfully", response));
    }

    @GetMapping("/user/{userId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ProfilePrivacyResponse>> getPrivacySettingsByUserId(
            @PathVariable Long userId) {
        ProfilePrivacyResponse response = privacyService.getPrivacySettingsByUserId(userId);
        return ResponseEntity.ok(ApiResponse.success("User privacy settings retrieved successfully", response));
    }
}
