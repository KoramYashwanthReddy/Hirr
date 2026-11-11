package com.hyrrapp.modules.fraudgovernance.service;

import com.hyrrapp.modules.fraudgovernance.dto.*;
import com.hyrrapp.modules.fraudgovernance.model.RuleCategory;
import com.hyrrapp.modules.fraudgovernance.model.RuleStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

public interface FraudRuleGovernanceService {

    Page<FraudRuleDefinitionDto> getRules(
            Authentication authentication, RuleCategory category, RuleStatus status, Pageable pageable);

    FraudRuleDefinitionDto getRule(Authentication authentication, String ruleCode);

    FraudRuleDefinitionDto createRule(Authentication authentication, CreateRuleRequest request);

    FraudRuleVersionDto createDraftVersion(Authentication authentication, String ruleCode, CreateRuleVersionRequest request);

    FraudRuleVersionDetailDto getVersionDetail(Authentication authentication, String ruleCode, Integer versionNumber);

    VersionDiffDto compareVersions(Authentication authentication, String ruleCode, Integer baseVersionNumber, Integer targetVersionNumber);

    RuleValidationResultDto validateVersion(
            Authentication authentication, String ruleCode, Integer versionNumber, ValidateRuleVersionRequest request);

    FraudRuleVersionDto submitVersionForApproval(Authentication authentication, String ruleCode, Integer versionNumber);

    FraudRuleVersionDto approveVersion(
            Authentication authentication, String ruleCode, Integer versionNumber, ApproveVersionRequest request);

    FraudRuleDefinitionDto activateVersion(
            Authentication authentication, String ruleCode, Integer versionNumber, ActivateVersionRequest request);

    FraudRuleDefinitionDto rollbackRule(Authentication authentication, String ruleCode, RollbackRuleRequest request);

    FraudRuleDefinitionDto suspendOrRetireRule(
            Authentication authentication, String ruleCode, RuleStatus targetStatus, String reason);

    ThresholdCalibrationResultDto calibrateThreshold(
            Authentication authentication, String ruleCode, CalibrateThresholdRequest request);

    DetectionEffectivenessDto getEffectivenessAnalytics(
            Authentication authentication, Long companyId, Integer lookbackDays);

    Page<MonitoringEventDto> getMonitoringEvents(Authentication authentication, Pageable pageable);

    GovernanceMetricsDto getGovernanceMetrics(Authentication authentication);
}

