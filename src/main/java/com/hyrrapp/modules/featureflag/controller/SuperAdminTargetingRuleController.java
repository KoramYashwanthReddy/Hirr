package com.hyrrapp.modules.featureflag.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.TargetingEffect;
import com.hyrrapp.modules.featureflag.entity.TargetingRuleStatus;
import com.hyrrapp.modules.featureflag.entity.TargetingSubjectType;
import com.hyrrapp.modules.featureflag.service.TargetingRuleService;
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

import java.util.Map;

@Slf4j
@RestController
@RequestMapping({"/api/v1/system-roles", "/api/system-admin", "/api/super-admin"})
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
@RequiredArgsConstructor
public class SuperAdminTargetingRuleController {

    private final TargetingRuleService targetingRuleService;

    @GetMapping("/features/{featureId}/environments/{environmentId}/targeting-rules")
    public ResponseEntity<ApiResponse<PageResponse<TargetingRuleResponse>>> getTargetingRules(
            @PathVariable Long featureId,
            @PathVariable Long environmentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String effect,
            @RequestParam(required = false) String subjectType,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "priority") String sortBy,
            @RequestParam(defaultValue = "ASC") String sortDirection
    ) {
        if (page < 0) page = 0;
        if (size <= 0) size = 10;
        if (size > 100) size = 100;

        TargetingRuleStatus statusEnum = null;
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            try {
                statusEnum = TargetingRuleStatus.valueOf(status.trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {}
        }

        TargetingEffect effectEnum = null;
        if (effect != null && !effect.isBlank() && !"ALL".equalsIgnoreCase(effect)) {
            try {
                effectEnum = TargetingEffect.valueOf(effect.trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {}
        }

        TargetingSubjectType subjectTypeEnum = null;
        if (subjectType != null && !subjectType.isBlank() && !"ALL".equalsIgnoreCase(subjectType)) {
            try {
                subjectTypeEnum = TargetingSubjectType.valueOf(subjectType.trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {}
        }

        Sort.Direction direction = "DESC".equalsIgnoreCase(sortDirection) ? Sort.Direction.DESC : Sort.Direction.ASC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));

        Page<TargetingRuleResponse> pageResult = targetingRuleService.getRules(
                featureId, environmentId, statusEnum, effectEnum, subjectTypeEnum, search, pageable
        );
        return ResponseEntity.ok(ApiResponse.success("Targeting rules retrieved successfully", PageResponse.of(pageResult, r -> r)));
    }

    @PostMapping("/features/{featureId}/environments/{environmentId}/targeting-rules")
    public ResponseEntity<ApiResponse<TargetingRuleResponse>> createTargetingRule(
            @PathVariable Long featureId,
            @PathVariable Long environmentId,
            @Valid @RequestBody CreateTargetingRuleRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin
    ) {
        String actorEmail = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "System Admin";
        Long actorId = currentSuperAdmin != null ? currentSuperAdmin.getId() : null;

        TargetingRuleResponse response = targetingRuleService.createRule(featureId, environmentId, request, actorId, actorEmail);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Targeting rule created successfully", response));
    }

    @GetMapping("/targeting-rules/{ruleId}")
    public ResponseEntity<ApiResponse<TargetingRuleResponse>> getTargetingRuleById(@PathVariable Long ruleId) {
        TargetingRuleResponse response = targetingRuleService.getRuleById(ruleId);
        return ResponseEntity.ok(ApiResponse.success("Targeting rule retrieved successfully", response));
    }

    @PutMapping("/targeting-rules/{ruleId}")
    public ResponseEntity<ApiResponse<TargetingRuleResponse>> updateTargetingRule(
            @PathVariable Long ruleId,
            @Valid @RequestBody UpdateTargetingRuleRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin
    ) {
        String actorEmail = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "System Admin";
        Long actorId = currentSuperAdmin != null ? currentSuperAdmin.getId() : null;

        TargetingRuleResponse response = targetingRuleService.updateRule(ruleId, request, actorId, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Targeting rule updated successfully", response));
    }

    @PatchMapping("/targeting-rules/{ruleId}/status")
    public ResponseEntity<ApiResponse<TargetingRuleResponse>> updateTargetingRuleStatus(
            @PathVariable Long ruleId,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin
    ) {
        String actorEmail = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "System Admin";
        Long actorId = currentSuperAdmin != null ? currentSuperAdmin.getId() : null;

        String statusStr = body.get("status");
        if (statusStr == null || statusStr.isBlank()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Status is required"));
        }

        TargetingRuleStatus newStatus = TargetingRuleStatus.valueOf(statusStr.trim().toUpperCase());
        TargetingRuleResponse response = targetingRuleService.updateRuleStatus(ruleId, newStatus, actorId, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Targeting rule status updated successfully", response));
    }

    @PostMapping("/targeting-rules/{ruleId}/archive")
    public ResponseEntity<ApiResponse<TargetingRuleResponse>> archiveTargetingRule(
            @PathVariable Long ruleId,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin
    ) {
        String actorEmail = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "System Admin";
        Long actorId = currentSuperAdmin != null ? currentSuperAdmin.getId() : null;

        TargetingRuleResponse response = targetingRuleService.archiveRule(ruleId, actorId, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Targeting rule archived successfully", response));
    }

    @PostMapping("/features/{featureId}/environments/{environmentId}/targeting-preview")
    public ResponseEntity<ApiResponse<TargetingEvaluationResult>> previewTargeting(
            @PathVariable Long featureId,
            @PathVariable Long environmentId,
            @RequestBody(required = false) TargetingPreviewRequest previewRequest
    ) {
        TargetingEvaluationResult result = targetingRuleService.previewTargeting(featureId, environmentId, previewRequest);
        return ResponseEntity.ok(ApiResponse.success("Targeting preview evaluated successfully", result));
    }
}
