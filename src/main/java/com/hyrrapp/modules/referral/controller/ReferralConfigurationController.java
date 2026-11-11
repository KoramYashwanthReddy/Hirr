package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.ReferralConfigCategory;
import com.hyrrapp.modules.referral.service.ReferralConfigurationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for Module 08:
 * Referral Configuration Management & Feature Flag Framework.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/referrals/configuration", "/api/v1/admin/referral/configuration"})
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class ReferralConfigurationController {

    private final ReferralConfigurationService configurationService;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<ReferralConfigurationOverviewDto>> getOverview(
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        log.debug("Fetching Referral Configuration & Feature Flag overview for companyId={}", companyId);
        ReferralConfigurationOverviewDto overview = configurationService.getConfigurationOverview(authentication, companyId);
        return ResponseEntity.ok(ApiResponse.success("Referral configuration overview retrieved successfully", overview));
    }

    @GetMapping("/definitions")
    public ResponseEntity<ApiResponse<List<ReferralConfigurationDefinitionDto>>> getDefinitions(
            @RequestParam(required = false) ReferralConfigCategory category,
            @RequestParam(required = false) Boolean featureFlagsOnly) {
        List<ReferralConfigurationDefinitionDto> definitions = configurationService.getConfigurationDefinitions(category, featureFlagsOnly);
        return ResponseEntity.ok(ApiResponse.success("Referral configuration definitions retrieved successfully", definitions));
    }

    @GetMapping("/definitions/{configKey:.+}")
    public ResponseEntity<ApiResponse<ReferralConfigurationDefinitionDto>> getDefinitionByKey(
            @PathVariable String configKey) {
        ReferralConfigurationDefinitionDto definition = configurationService.getConfigurationDefinition(configKey);
        return ResponseEntity.ok(ApiResponse.success("Referral configuration definition retrieved successfully", definition));
    }

    @GetMapping("/effective")
    public ResponseEntity<ApiResponse<List<ReferralEffectiveConfigurationDto>>> getEffectiveConfigurations(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) ReferralConfigCategory category,
            Authentication authentication) {
        List<ReferralEffectiveConfigurationDto> effective = configurationService.getEffectiveConfigurations(authentication, companyId, category);
        return ResponseEntity.ok(ApiResponse.success("Effective referral configurations retrieved successfully", effective));
    }

    @GetMapping("/effective/{configKey:.+}")
    public ResponseEntity<ApiResponse<ReferralEffectiveConfigurationDto>> getEffectiveConfigurationByKey(
            @PathVariable String configKey,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        ReferralEffectiveConfigurationDto effective = configurationService.getEffectiveConfiguration(authentication, configKey, companyId);
        return ResponseEntity.ok(ApiResponse.success("Effective referral configuration retrieved successfully", effective));
    }

    @PutMapping("/values")
    public ResponseEntity<ApiResponse<ReferralEffectiveConfigurationDto>> updateConfiguration(
            @Valid @RequestBody ReferralConfigurationUpdateRequest request,
            Authentication authentication) {
        log.info("Updating referral configuration key={}, scope={}, companyId={}",
                request.getConfigKey(), request.getScope(), request.getCompanyId());
        ReferralEffectiveConfigurationDto updated = configurationService.updateConfiguration(authentication, request);
        return ResponseEntity.ok(ApiResponse.success("Referral configuration updated successfully", updated));
    }

    @PutMapping("/values/batch")
    public ResponseEntity<ApiResponse<List<ReferralEffectiveConfigurationDto>>> batchUpdateConfigurations(
            @Valid @RequestBody ReferralConfigurationBatchUpdateRequest batchRequest,
            Authentication authentication) {
        log.info("Executing atomic batch referral configuration update ({} items) for scope={}, companyId={}",
                batchRequest.getUpdates() != null ? batchRequest.getUpdates().size() : 0,
                batchRequest.getScope(), batchRequest.getCompanyId());
        List<ReferralEffectiveConfigurationDto> updated = configurationService.batchUpdateConfigurations(authentication, batchRequest);
        return ResponseEntity.ok(ApiResponse.success("Batch referral configurations updated atomically", updated));
    }

    @DeleteMapping("/overrides/{configKey:.+}")
    public ResponseEntity<ApiResponse<ReferralEffectiveConfigurationDto>> resetCompanyOverride(
            @PathVariable String configKey,
            @RequestParam Long companyId,
            @RequestParam(required = false) String changeReason,
            Authentication authentication) {
        log.info("Resetting company configuration override for key={}, companyId={}", configKey, companyId);
        ReferralEffectiveConfigurationDto inherited = configurationService.resetCompanyOverride(
                authentication, configKey, companyId, changeReason);
        return ResponseEntity.ok(ApiResponse.success("Company configuration override reset to inherit platform default", inherited));
    }

    @GetMapping("/feature-flags")
    public ResponseEntity<ApiResponse<List<ReferralFeatureFlagEvaluationDto>>> getFeatureFlags(
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        List<ReferralFeatureFlagEvaluationDto> flags = configurationService.getFeatureFlags(authentication, companyId);
        return ResponseEntity.ok(ApiResponse.success("Referral feature flags retrieved successfully", flags));
    }

    @GetMapping("/feature-flags/{featureKey:.+}/evaluate")
    public ResponseEntity<ApiResponse<ReferralFeatureFlagEvaluationDto>> evaluateFeatureFlag(
            @PathVariable String featureKey,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        ReferralFeatureFlagEvaluationDto evaluation = configurationService.evaluateFeatureFlag(authentication, featureKey, companyId);
        return ResponseEntity.ok(ApiResponse.success("Referral feature flag evaluated successfully", evaluation));
    }

    @GetMapping("/history")
    public ResponseEntity<ApiResponse<Page<ReferralAuditEventDto>>> getConfigurationHistory(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String configKey,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {
        Page<ReferralAuditEventDto> history = configurationService.getConfigurationHistory(
                authentication, companyId, configKey, page, size);
        return ResponseEntity.ok(ApiResponse.success("Referral configuration change history retrieved successfully", history));
    }
}

