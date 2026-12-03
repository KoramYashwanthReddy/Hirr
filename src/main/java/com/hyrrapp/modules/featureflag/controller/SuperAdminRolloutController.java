package com.hyrrapp.modules.featureflag.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.RolloutStatus;
import com.hyrrapp.modules.featureflag.entity.RolloutUnit;
import com.hyrrapp.modules.featureflag.service.RolloutService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping({"/api/v1/system-roles/rollouts", "/api/system-admin/rollouts", "/api/super-admin/rollouts"})
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
@RequiredArgsConstructor
public class SuperAdminRolloutController {

    private final RolloutService rolloutService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<RolloutResponse>>> getRollouts(
            @RequestParam(required = false) Long featureFlagId,
            @RequestParam(required = false) Long environmentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String rolloutUnit,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection
    ) {
        if (page < 0) page = 0;
        if (size <= 0) size = 10;
        if (size > 100) size = 100;

        RolloutStatus statusEnum = null;
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            try {
                statusEnum = RolloutStatus.valueOf(status.trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {}
        }

        RolloutUnit unitEnum = null;
        if (rolloutUnit != null && !rolloutUnit.isBlank() && !"ALL".equalsIgnoreCase(rolloutUnit)) {
            try {
                unitEnum = RolloutUnit.valueOf(rolloutUnit.trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {}
        }

        Sort.Direction direction = "ASC".equalsIgnoreCase(sortDirection) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));

        Page<RolloutResponse> rolloutPage = rolloutService.getRollouts(
                featureFlagId,
                environmentId,
                statusEnum,
                unitEnum,
                search,
                pageable
        );

        PageResponse<RolloutResponse> pageResponse = PageResponse.<RolloutResponse>builder()
                .content(rolloutPage.getContent())
                .page(rolloutPage.getNumber())
                .size(rolloutPage.getSize())
                .totalElements(rolloutPage.getTotalElements())
                .totalPages(rolloutPage.getTotalPages())
                .last(rolloutPage.isLast())
                .build();

        return ResponseEntity.ok(ApiResponse.success("Feature flag rollouts retrieved successfully", pageResponse));
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<RolloutStatsResponse>> getRolloutStats() {
        RolloutStatsResponse stats = rolloutService.getRolloutStats();
        return ResponseEntity.ok(ApiResponse.success("Rollout stats retrieved successfully", stats));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RolloutResponse>> getRolloutById(@PathVariable Long id) {
        RolloutResponse response = rolloutService.getRolloutById(id);
        return ResponseEntity.ok(ApiResponse.success("Rollout retrieved successfully", response));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RolloutResponse>> createRollout(
            @Valid @RequestBody CreateRolloutRequest request,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        Long actorId = currentUser != null ? currentUser.getId() : null;
        String actorEmail = currentUser != null ? currentUser.getEmail() : "SUPER_ADMIN";

        RolloutResponse response = rolloutService.createRollout(request, actorId, actorEmail);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Feature flag rollout created successfully", response));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<RolloutResponse>> updateRollout(
            @PathVariable Long id,
            @Valid @RequestBody UpdateRolloutRequest request,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        Long actorId = currentUser != null ? currentUser.getId() : null;
        String actorEmail = currentUser != null ? currentUser.getEmail() : "SUPER_ADMIN";

        RolloutResponse response = rolloutService.updateRollout(id, request, actorId, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Feature flag rollout updated successfully", response));
    }

    @PostMapping("/{id}/activate")
    public ResponseEntity<ApiResponse<RolloutResponse>> activateRollout(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        Long actorId = currentUser != null ? currentUser.getId() : null;
        String actorEmail = currentUser != null ? currentUser.getEmail() : "SUPER_ADMIN";

        RolloutResponse response = rolloutService.activateRollout(id, actorId, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Feature flag rollout activated successfully", response));
    }

    @PostMapping("/{id}/pause")
    public ResponseEntity<ApiResponse<RolloutResponse>> pauseRollout(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        Long actorId = currentUser != null ? currentUser.getId() : null;
        String actorEmail = currentUser != null ? currentUser.getEmail() : "SUPER_ADMIN";

        RolloutResponse response = rolloutService.pauseRollout(id, actorId, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Feature flag rollout paused successfully", response));
    }

    @PostMapping("/{id}/resume")
    public ResponseEntity<ApiResponse<RolloutResponse>> resumeRollout(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        Long actorId = currentUser != null ? currentUser.getId() : null;
        String actorEmail = currentUser != null ? currentUser.getEmail() : "SUPER_ADMIN";

        RolloutResponse response = rolloutService.resumeRollout(id, actorId, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Feature flag rollout resumed successfully", response));
    }

    @PostMapping("/{id}/stop")
    public ResponseEntity<ApiResponse<RolloutResponse>> stopRollout(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        Long actorId = currentUser != null ? currentUser.getId() : null;
        String actorEmail = currentUser != null ? currentUser.getEmail() : "SUPER_ADMIN";

        RolloutResponse response = rolloutService.stopRollout(id, actorId, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Feature flag rollout stopped successfully", response));
    }

    @PostMapping("/{id}/archive")
    public ResponseEntity<ApiResponse<RolloutResponse>> archiveRollout(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        Long actorId = currentUser != null ? currentUser.getId() : null;
        String actorEmail = currentUser != null ? currentUser.getEmail() : "SUPER_ADMIN";

        RolloutResponse response = rolloutService.archiveRollout(id, actorId, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Feature flag rollout archived successfully", response));
    }

    @PostMapping("/{id}/preview")
    public ResponseEntity<ApiResponse<RolloutPreviewResponse>> previewRollout(
            @PathVariable Long id,
            @Valid @RequestBody RolloutPreviewRequest previewRequest
    ) {
        RolloutPreviewResponse response = rolloutService.previewRollout(id, previewRequest);
        return ResponseEntity.ok(ApiResponse.success("Rollout preview evaluated successfully", response));
    }
}
