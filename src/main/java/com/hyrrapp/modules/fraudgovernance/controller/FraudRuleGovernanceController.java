package com.hyrrapp.modules.fraudgovernance.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.fraudgovernance.dto.*;
import com.hyrrapp.modules.fraudgovernance.model.RuleCategory;
import com.hyrrapp.modules.fraudgovernance.model.RuleStatus;
import com.hyrrapp.modules.fraudgovernance.service.FraudRuleGovernanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/admin/referral-fraud-governance")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN')")
public class FraudRuleGovernanceController {

    private final FraudRuleGovernanceService governanceService;

    // =========================================================================
    // 1. RULE REGISTRY
    // =========================================================================

    @GetMapping("/rules")
    public ResponseEntity<ApiResponse<Page<FraudRuleDefinitionDto>>> getRules(
            Authentication authentication,
            @RequestParam(required = false) RuleCategory category,
            @RequestParam(required = false) RuleStatus status,
            @PageableDefault(size = 20) Pageable pageable) {

        Page<FraudRuleDefinitionDto> page = governanceService.getRules(authentication, category, status, pageable);
        return ResponseEntity.ok(ApiResponse.success("Fraud rules retrieved successfully", page));
    }

    @GetMapping("/rules/{ruleCode}")
    public ResponseEntity<ApiResponse<FraudRuleDefinitionDto>> getRule(
            Authentication authentication,
            @PathVariable String ruleCode) {

        FraudRuleDefinitionDto dto = governanceService.getRule(authentication, ruleCode);
        return ResponseEntity.ok(ApiResponse.success("Fraud rule retrieved successfully", dto));
    }

    @PostMapping("/rules")
    public ResponseEntity<ApiResponse<FraudRuleDefinitionDto>> createRule(
            Authentication authentication,
            @Valid @RequestBody CreateRuleRequest request) {

        FraudRuleDefinitionDto created = governanceService.createRule(authentication, request);
        return ResponseEntity.ok(ApiResponse.success("Fraud rule created successfully", created));
    }

    // =========================================================================
    // 2. VERSIONS & COMPARISON
    // =========================================================================

    @PostMapping("/rules/{ruleCode}/versions")
    public ResponseEntity<ApiResponse<FraudRuleVersionDto>> createDraftVersion(
            Authentication authentication,
            @PathVariable String ruleCode,
            @Valid @RequestBody CreateRuleVersionRequest request) {

        FraudRuleVersionDto draft = governanceService.createDraftVersion(authentication, ruleCode, request);
        return ResponseEntity.ok(ApiResponse.success("Draft rule version created successfully", draft));
    }

    @GetMapping("/rules/{ruleCode}/versions/{versionNumber}")
    public ResponseEntity<ApiResponse<FraudRuleVersionDetailDto>> getVersionDetail(
            Authentication authentication,
            @PathVariable String ruleCode,
            @PathVariable Integer versionNumber) {

        FraudRuleVersionDetailDto detail = governanceService.getVersionDetail(authentication, ruleCode, versionNumber);
        return ResponseEntity.ok(ApiResponse.success("Rule version details retrieved successfully", detail));
    }

    @GetMapping("/rules/{ruleCode}/compare")
    public ResponseEntity<ApiResponse<VersionDiffDto>> compareVersions(
            Authentication authentication,
            @PathVariable String ruleCode,
            @RequestParam Integer baseVersion,
            @RequestParam Integer targetVersion) {

        VersionDiffDto diff = governanceService.compareVersions(authentication, ruleCode, baseVersion, targetVersion);
        return ResponseEntity.ok(ApiResponse.success("Version diff computed successfully", diff));
    }

    // =========================================================================
    // 3. VALIDATION, DRY RUNS & APPROVAL
    // =========================================================================

    @PostMapping("/rules/{ruleCode}/versions/{versionNumber}/validate")
    public ResponseEntity<ApiResponse<RuleValidationResultDto>> validateVersion(
            Authentication authentication,
            @PathVariable String ruleCode,
            @PathVariable Integer versionNumber,
            @RequestBody(required = false) ValidateRuleVersionRequest request) {

        RuleValidationResultDto result = governanceService.validateVersion(authentication, ruleCode, versionNumber, request);
        return ResponseEntity.ok(ApiResponse.success("Rule validation executed successfully", result));
    }

    @PostMapping("/rules/{ruleCode}/versions/{versionNumber}/submit")
    public ResponseEntity<ApiResponse<FraudRuleVersionDto>> submitForApproval(
            Authentication authentication,
            @PathVariable String ruleCode,
            @PathVariable Integer versionNumber) {

        FraudRuleVersionDto submitted = governanceService.submitVersionForApproval(authentication, ruleCode, versionNumber);
        return ResponseEntity.ok(ApiResponse.success("Rule version submitted for approval", submitted));
    }

    @PostMapping("/rules/{ruleCode}/versions/{versionNumber}/approve")
    public ResponseEntity<ApiResponse<FraudRuleVersionDto>> approveVersion(
            Authentication authentication,
            @PathVariable String ruleCode,
            @PathVariable Integer versionNumber,
            @RequestBody(required = false) ApproveVersionRequest request) {

        FraudRuleVersionDto approved = governanceService.approveVersion(authentication, ruleCode, versionNumber, request);
        return ResponseEntity.ok(ApiResponse.success("Rule version decision recorded successfully", approved));
    }

    // =========================================================================
    // 4. ACTIVATION, ROLLBACK & CALIBRATION
    // =========================================================================

    @PostMapping("/rules/{ruleCode}/versions/{versionNumber}/activate")
    public ResponseEntity<ApiResponse<FraudRuleDefinitionDto>> activateVersion(
            Authentication authentication,
            @PathVariable String ruleCode,
            @PathVariable Integer versionNumber,
            @RequestBody(required = false) ActivateVersionRequest request) {

        FraudRuleDefinitionDto activated = governanceService.activateVersion(authentication, ruleCode, versionNumber, request);
        return ResponseEntity.ok(ApiResponse.success("Rule version activated successfully", activated));
    }

    @PostMapping("/rules/{ruleCode}/rollback")
    public ResponseEntity<ApiResponse<FraudRuleDefinitionDto>> rollbackRule(
            Authentication authentication,
            @PathVariable String ruleCode,
            @Valid @RequestBody RollbackRuleRequest request) {

        FraudRuleDefinitionDto rolledBack = governanceService.rollbackRule(authentication, ruleCode, request);
        return ResponseEntity.ok(ApiResponse.success("Rule rolled back successfully", rolledBack));
    }

    @PostMapping("/rules/{ruleCode}/calibrate")
    public ResponseEntity<ApiResponse<ThresholdCalibrationResultDto>> calibrateThreshold(
            Authentication authentication,
            @PathVariable String ruleCode,
            @Valid @RequestBody CalibrateThresholdRequest request) {

        ThresholdCalibrationResultDto result = governanceService.calibrateThreshold(authentication, ruleCode, request);
        return ResponseEntity.ok(ApiResponse.success("Threshold calibration completed successfully", result));
    }

    // =========================================================================
    // 5. EFFECTIVENESS ANALYTICS & MONITORING
    // =========================================================================

    @GetMapping("/effectiveness")
    public ResponseEntity<ApiResponse<DetectionEffectivenessDto>> getEffectiveness(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false, defaultValue = "30") Integer lookbackDays) {

        DetectionEffectivenessDto analytics = governanceService.getEffectivenessAnalytics(authentication, companyId, lookbackDays);
        return ResponseEntity.ok(ApiResponse.success("Detection effectiveness metrics retrieved successfully", analytics));
    }

    @GetMapping("/monitoring-events")
    public ResponseEntity<ApiResponse<Page<MonitoringEventDto>>> getMonitoringEvents(
            Authentication authentication,
            @PageableDefault(size = 20) Pageable pageable) {

        Page<MonitoringEventDto> page = governanceService.getMonitoringEvents(authentication, pageable);
        return ResponseEntity.ok(ApiResponse.success("Monitoring events retrieved successfully", page));
    }

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<GovernanceMetricsDto>> getMetrics(Authentication authentication) {
        GovernanceMetricsDto metrics = governanceService.getGovernanceMetrics(authentication);
        return ResponseEntity.ok(ApiResponse.success("Governance metrics retrieved successfully", metrics));
    }
}

