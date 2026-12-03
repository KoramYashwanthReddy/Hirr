package com.hyrrapp.modules.superadmin.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.dto.*;
import com.hyrrapp.modules.superadmin.service.SuperAdminModerationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/super-admin/moderation")
@PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class SuperAdminModerationController {

    private final SuperAdminModerationService moderationService;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<ModerationOverviewResponse>> getModerationOverview(
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "all") String tab,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        ModerationOverviewResponse response = moderationService.getModerationOverview(query, tab, pageable);
        return ResponseEntity.ok(ApiResponse.success("Moderation overview retrieved successfully", response));
    }

    @GetMapping("/reports")
    public ResponseEntity<ApiResponse<PageResponse<ModerationReportResponse>>> getModerationReports(
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "all") String tab,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<ModerationReportResponse> response = moderationService.getModerationReports(query, tab, pageable);
        return ResponseEntity.ok(ApiResponse.success("Moderation reports retrieved successfully", response));
    }

    @GetMapping("/reports/{id}")
    public ResponseEntity<ApiResponse<ModerationReportResponse>> getModerationReportById(@PathVariable String id) {
        ModerationReportResponse response = moderationService.getModerationReportById(id);
        return ResponseEntity.ok(ApiResponse.success("Moderation report details retrieved successfully", response));
    }

    @PatchMapping("/reports/{id}")
    public ResponseEntity<ApiResponse<ModerationReportResponse>> updateModerationReport(
            @PathVariable String id,
            @RequestBody UpdateModerationReportRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        String actor = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "superadmin@hyrrapp.com";
        ModerationReportResponse response = moderationService.updateModerationReport(id, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Moderation report updated successfully", response));
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<ModerationStatsResponse>> getModerationStats() {
        ModerationStatsResponse response = moderationService.getModerationStats();
        return ResponseEntity.ok(ApiResponse.success("Moderation stats retrieved successfully", response));
    }

    @GetMapping("/settings")
    public ResponseEntity<ApiResponse<ModerationSettingsDto>> getModerationSettings() {
        ModerationSettingsDto response = moderationService.getModerationSettings();
        return ResponseEntity.ok(ApiResponse.success("Moderation settings retrieved successfully", response));
    }

    @PutMapping("/settings")
    public ResponseEntity<ApiResponse<ModerationSettingsDto>> updateModerationSettings(
            @RequestBody ModerationSettingsDto dto,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        String actor = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "superadmin@hyrrapp.com";
        ModerationSettingsDto response = moderationService.updateModerationSettings(dto, actor);
        return ResponseEntity.ok(ApiResponse.success("Moderation settings updated successfully", response));
    }
}
