package com.hyrrapp.governance.controller;

import com.hyrrapp.governance.dto.PlatformSettingsResponse;
import com.hyrrapp.governance.dto.UpdatePlatformSettingsRequest;
import com.hyrrapp.governance.service.PlatformGovernanceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequiredArgsConstructor
public class CanonicalPlatformGovernanceController {

    private final PlatformGovernanceService platformGovernanceService;

    @GetMapping({"/api/v1/admin/platform/settings", "/api/super-admin/governance/settings"})
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<PlatformSettingsResponse> getPlatformSettings() {
        return ResponseEntity.ok(platformGovernanceService.getPlatformSettings());
    }

    @PutMapping({"/api/v1/admin/platform/settings", "/api/super-admin/governance/settings"})
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<PlatformSettingsResponse> updatePlatformSettings(
            @RequestBody UpdatePlatformSettingsRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        String actor = principal != null ? principal.getUsername() : "superadmin";
        return ResponseEntity.ok(platformGovernanceService.updatePlatformSettings(request, actor));
    }
}
