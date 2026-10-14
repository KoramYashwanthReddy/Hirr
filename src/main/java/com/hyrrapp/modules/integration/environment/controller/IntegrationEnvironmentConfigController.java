package com.hyrrapp.modules.integration.environment.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.environment.dto.*;
import com.hyrrapp.modules.integration.environment.service.IntegrationEnvironmentConfigService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/integrations/environments/{envId}/configs")
@RequiredArgsConstructor
public class IntegrationEnvironmentConfigController {

    private final IntegrationEnvironmentConfigService configService;

    @GetMapping
    public ApiResponse<List<IntegrationEnvironmentConfigDto>> listConfigs(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long envId
    ) {
        requireAuth(principal);
        return ApiResponse.success(configService.listConfigs(principal, envId));
    }

    @GetMapping("/{configId}")
    public ApiResponse<IntegrationEnvironmentConfigDto> getConfig(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long envId,
            @PathVariable Long configId
    ) {
        requireAuth(principal);
        return ApiResponse.success(configService.getConfigById(principal, configId));
    }

    @GetMapping("/instance/{instanceId}")
    public ApiResponse<IntegrationEnvironmentConfigDto> getInstanceConfig(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long envId,
            @PathVariable Long instanceId
    ) {
        requireAuth(principal);
        var activeOpt = configService.getActiveConfig(principal, envId, instanceId);
        if (activeOpt.isPresent()) {
            return ApiResponse.success(activeOpt.get());
        }
        var latestOpt = configService.getLatestConfig(principal, envId, instanceId);
        return ApiResponse.success(latestOpt.orElse(null));
    }

    @PostMapping
    public ApiResponse<IntegrationEnvironmentConfigDto> createDraftConfig(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long envId,
            @Valid @RequestBody CreateConfigRequest request
    ) {
        requireAuth(principal);
        return ApiResponse.success(configService.createDraftConfig(principal, envId, request));
    }

    @PutMapping("/{configId}")
    public ApiResponse<IntegrationEnvironmentConfigDto> updateDraftConfig(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long envId,
            @PathVariable Long configId,
            @Valid @RequestBody UpdateConfigRequest request
    ) {
        requireAuth(principal);
        return ApiResponse.success(configService.updateDraftConfig(principal, envId, configId, request));
    }

    @PostMapping("/{configId}/validate")
    public ApiResponse<ConfigValidationResultDto> validateConfig(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long envId,
            @PathVariable Long configId
    ) {
        requireAuth(principal);
        return ApiResponse.success(configService.validateConfig(principal, envId, configId));
    }

    @GetMapping("/{configId}/preview")
    public ApiResponse<ConfigPreviewDiffDto> previewChanges(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long envId,
            @PathVariable Long configId
    ) {
        requireAuth(principal);
        return ApiResponse.success(configService.previewChanges(principal, envId, configId));
    }

    @PostMapping("/{configId}/activate")
    public ApiResponse<IntegrationEnvironmentConfigDto> activateConfig(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long envId,
            @PathVariable Long configId
    ) {
        requireAuth(principal);
        return ApiResponse.success(configService.activateConfig(principal, envId, configId));
    }

    @PostMapping("/{configId}/deactivate")
    public ApiResponse<IntegrationEnvironmentConfigDto> deactivateConfig(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long envId,
            @PathVariable Long configId
    ) {
        requireAuth(principal);
        return ApiResponse.success(configService.deactivateConfig(principal, envId, configId));
    }

    @PostMapping("/instance/{instanceId}/rollback")
    public ApiResponse<IntegrationEnvironmentConfigDto> rollbackConfig(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long envId,
            @PathVariable Long instanceId,
            @Valid @RequestBody RollbackConfigRequest request
    ) {
        requireAuth(principal);
        return ApiResponse.success(configService.rollbackConfig(principal, envId, instanceId, request));
    }

    @GetMapping("/instance/{instanceId}/history")
    public ApiResponse<List<IntegrationEnvironmentConfigDto>> getConfigHistory(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long envId,
            @PathVariable Long instanceId
    ) {
        requireAuth(principal);
        return ApiResponse.success(configService.getConfigHistory(principal, envId, instanceId));
    }

    private void requireAuth(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required");
        }
    }
}
