package com.hyrrapp.notification.featureflag;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.notification.featureflag.dto.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/admin/feature-flags")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")
public class AdminNotificationFeatureFlagController {

    private final NotificationFeatureFlagService featureFlagService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<FeatureFlagDto>>> listFlags() {
        List<FeatureFlagDto> flags = featureFlagService.listFlags();
        return ResponseEntity.ok(ApiResponse.success("Feature flags retrieved successfully", flags));
    }

    @GetMapping("/{flagKey}")
    public ResponseEntity<ApiResponse<FeatureFlagDto>> getFlag(@PathVariable String flagKey) {
        FeatureFlagDto flag = featureFlagService.getFlag(flagKey);
        return ResponseEntity.ok(ApiResponse.success("Feature flag retrieved successfully", flag));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<FeatureFlagDto>> createFlag(
            Authentication authentication,
            @Valid @RequestBody CreateFeatureFlagRequest request
    ) {
        String actor = resolveActor(authentication);
        FeatureFlagDto created = featureFlagService.createFlag(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Feature flag created successfully", created));
    }

    @PutMapping("/{flagKey}")
    public ResponseEntity<ApiResponse<FeatureFlagDto>> updateFlag(
            @PathVariable String flagKey,
            Authentication authentication,
            @Valid @RequestBody UpdateFeatureFlagRequest request
    ) {
        String actor = resolveActor(authentication);
        FeatureFlagDto updated = featureFlagService.updateFlag(flagKey, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Feature flag updated successfully", updated));
    }

    @PostMapping("/{flagKey}/emergency-disable")
    public ResponseEntity<ApiResponse<Void>> emergencyDisable(
            @PathVariable String flagKey,
            Authentication authentication,
            @Valid @RequestBody EmergencyControlRequest request
    ) {
        String actor = resolveActor(authentication);
        featureFlagService.emergencyDisable(flagKey, actor, request.getReason());
        return ResponseEntity.ok(ApiResponse.success("Emergency kill switch activated successfully", null));
    }

    @PostMapping("/{flagKey}/restore")
    public ResponseEntity<ApiResponse<Void>> restoreFromEmergency(
            @PathVariable String flagKey,
            Authentication authentication,
            @Valid @RequestBody EmergencyControlRequest request
    ) {
        String actor = resolveActor(authentication);
        featureFlagService.restoreFromEmergency(flagKey, actor, request.getReason());
        return ResponseEntity.ok(ApiResponse.success("Feature flag restored from emergency disable", null));
    }

    @PutMapping("/{flagKey}/tenants/{tenantId}")
    public ResponseEntity<ApiResponse<Void>> setTenantOverride(
            @PathVariable String flagKey,
            @PathVariable Long tenantId,
            Authentication authentication,
            @Valid @RequestBody TenantOverrideRequest request
    ) {
        String actor = resolveActor(authentication);
        featureFlagService.setTenantOverride(flagKey, tenantId, request.getEnabled(), actor, request.getReason());
        return ResponseEntity.ok(ApiResponse.success("Tenant override saved successfully", null));
    }

    @DeleteMapping("/{flagKey}/tenants/{tenantId}")
    public ResponseEntity<ApiResponse<Void>> removeTenantOverride(
            @PathVariable String flagKey,
            @PathVariable Long tenantId,
            Authentication authentication,
            @RequestParam(required = false, defaultValue = "Manual administrative removal") String reason
    ) {
        String actor = resolveActor(authentication);
        featureFlagService.removeTenantOverride(flagKey, tenantId, actor, reason);
        return ResponseEntity.ok(ApiResponse.success("Tenant override removed successfully", null));
    }

    @PostMapping("/{flagKey}/rollout")
    public ResponseEntity<ApiResponse<Void>> adjustRollout(
            @PathVariable String flagKey,
            Authentication authentication,
            @Valid @RequestBody RolloutAdjustmentRequest request
    ) {
        String actor = resolveActor(authentication);
        featureFlagService.adjustRolloutPercentage(flagKey, request.getRolloutPercentage(), actor, request.getReason());
        return ResponseEntity.ok(ApiResponse.success("Rollout percentage updated successfully", null));
    }

    @GetMapping("/{flagKey}/evaluate")
    public ResponseEntity<ApiResponse<FeatureFlagEvaluationResult>> previewEvaluation(
            @PathVariable String flagKey,
            @RequestParam(required = false) Long tenantId
    ) {
        FeatureFlagEvaluationResult result = featureFlagService.evaluate(flagKey, tenantId);
        return ResponseEntity.ok(ApiResponse.success("Evaluation preview executed successfully", result));
    }

    @GetMapping("/{flagKey}/audits")
    public ResponseEntity<ApiResponse<List<FeatureFlagAuditDto>>> getAudits(@PathVariable String flagKey) {
        List<FeatureFlagAuditDto> audits = featureFlagService.getFlagAudits(flagKey);
        return ResponseEntity.ok(ApiResponse.success("Feature flag audit trail retrieved successfully", audits));
    }

    @GetMapping("/{flagKey}/tenants")
    public ResponseEntity<ApiResponse<List<NotificationTenantOverrideEntity>>> getTenantOverrides(@PathVariable String flagKey) {
        List<NotificationTenantOverrideEntity> overrides = featureFlagService.getTenantOverrides(flagKey);
        return ResponseEntity.ok(ApiResponse.success("Tenant overrides retrieved successfully", overrides));
    }

    private String resolveActor(Authentication authentication) {
        if (authentication != null && authentication.getName() != null) {
            return authentication.getName();
        }
        return "SUPERADMIN";
    }
}

