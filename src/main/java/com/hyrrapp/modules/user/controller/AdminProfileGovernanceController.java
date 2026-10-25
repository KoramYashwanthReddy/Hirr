package com.hyrrapp.modules.user.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.dto.governance.*;
import com.hyrrapp.modules.user.service.ProfileGovernanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/admin/governance", "/api/super-admin/governance"})
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminProfileGovernanceController {

    private final ProfileGovernanceService governanceService;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<ProfileGovernanceOverviewResponse>> getOverview() {
        ProfileGovernanceOverviewResponse response = governanceService.getOverviewMetrics();
        return ResponseEntity.ok(ApiResponse.success("Governance metrics retrieved successfully", response));
    }

    @GetMapping("/deletions")
    public ResponseEntity<ApiResponse<PageResponse<GovernanceDeletionResponse>>> getDeletions(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<GovernanceDeletionResponse> response = governanceService.getPendingDeletions(status, pageable);
        return ResponseEntity.ok(ApiResponse.success("Account deletion requests retrieved successfully", response));
    }

    @PostMapping("/deletions/{id}/review")
    public ResponseEntity<ApiResponse<GovernanceDeletionResponse>> reviewDeletion(
            @PathVariable Long id,
            @Valid @RequestBody ReviewDeletionRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String operator = principal != null ? principal.getUsername() : "admin@hyrrapp.com";
        boolean isSuperAdmin = principal != null && principal.getRole() == Role.SUPER_ADMIN;
        GovernanceDeletionResponse response = governanceService.reviewDeletionRequest(id, request, operator, isSuperAdmin);
        return ResponseEntity.ok(ApiResponse.success("Account deletion request reviewed successfully", response));
    }

    @GetMapping("/corrections")
    public ResponseEntity<ApiResponse<PageResponse<GovernanceCorrectionResponse>>> getCorrections(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<GovernanceCorrectionResponse> response = governanceService.getPendingCorrections(status, pageable);
        return ResponseEntity.ok(ApiResponse.success("Data correction requests retrieved successfully", response));
    }

    @PostMapping("/corrections/{id}/review")
    public ResponseEntity<ApiResponse<GovernanceCorrectionResponse>> reviewCorrection(
            @PathVariable Long id,
            @Valid @RequestBody ReviewCorrectionRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String operator = principal != null ? principal.getUsername() : "admin@hyrrapp.com";
        GovernanceCorrectionResponse response = governanceService.reviewCorrectionRequest(id, request, operator);
        return ResponseEntity.ok(ApiResponse.success("Data correction request reviewed successfully", response));
    }

    @GetMapping("/profile-completion")
    public ResponseEntity<ApiResponse<ProfileCompletionStatsResponse>> getProfileCompletionStats() {
        ProfileCompletionStatsResponse response = governanceService.getProfileCompletionStats();
        return ResponseEntity.ok(ApiResponse.success("Profile completion statistics retrieved successfully", response));
    }
}
