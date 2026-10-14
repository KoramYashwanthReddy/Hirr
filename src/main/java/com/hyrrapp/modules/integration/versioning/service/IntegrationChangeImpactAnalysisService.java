package com.hyrrapp.modules.integration.versioning.service;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import com.hyrrapp.modules.integration.alerts.entity.IntegrationAlertRule;
import com.hyrrapp.modules.integration.alerts.repository.IntegrationAlertRuleRepository;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironment;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironmentConfig;
import com.hyrrapp.modules.integration.environment.repository.IntegrationConfigPromotionRecordRepository;
import com.hyrrapp.modules.integration.environment.repository.IntegrationEnvironmentConfigRepository;
import com.hyrrapp.modules.integration.environment.repository.IntegrationEnvironmentRepository;
import com.hyrrapp.modules.integration.environment.service.IntegrationEnvironmentService;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import com.hyrrapp.modules.integration.versioning.dto.ChangeImpactAnalysisDto;
import com.hyrrapp.modules.integration.versioning.dto.DependencyImpactDto;
import com.hyrrapp.modules.integration.versioning.model.ChangeRiskLevel;
import com.hyrrapp.modules.superadmin.entity.WebhookConfig;
import com.hyrrapp.modules.superadmin.repository.WebhookConfigRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class IntegrationChangeImpactAnalysisService {

    private final IntegrationEnvironmentService environmentService;
    private final IntegrationEnvironmentRepository environmentRepository;
    private final IntegrationEnvironmentConfigRepository configRepository;
    private final IntegrationInstanceRepository instanceRepository;
    private final IntegrationAuthorizationService authorizationService;
    private final AutomationRuleRepository automationRuleRepository;
    private final WebhookConfigRepository webhookConfigRepository;
    private final IntegrationAlertRuleRepository alertRuleRepository;
    private final IntegrationConfigPromotionRecordRepository promotionRecordRepository;

    @Transactional(readOnly = true)
    public ChangeImpactAnalysisDto analyzeImpact(UserPrincipal principal, Long environmentId, Long configId) {
        IntegrationEnvironment env = environmentService.findAndAuthorize(principal, environmentId);
        IntegrationEnvironmentConfig config = configRepository.findById(configId)
                .orElseThrow(() -> new ResourceNotFoundException("Configuration not found: " + configId));

        IntegrationInstance inst = instanceRepository.findById(config.getInstanceId())
                .orElseThrow(() -> new ResourceNotFoundException("Instance not found: " + config.getInstanceId()));

        Long companyId = authorizationService.resolvePrimaryCompanyId(principal);
        List<DependencyImpactDto> dependencies = new ArrayList<>();
        List<String> mitigations = new ArrayList<>();

        int affectedWorkflowsCount = 0;
        int affectedWebhooksCount = 0;
        int affectedAlertRulesCount = 0;
        int affectedDownstreamTiersCount = 0;

        // 1. Adapter and Provider Check
        dependencies.add(DependencyImpactDto.builder()
                .resourceType("PROVIDER_ADAPTER")
                .resourceId(inst.getProviderId())
                .resourceName(inst.getName() + " (" + inst.getProviderId() + ")")
                .relationship("Primary Integration Adapter")
                .potentialImpact("Adapter initialization with new parameters and credentials")
                .riskLevel(config.getRiskLevel() != null ? config.getRiskLevel() : ChangeRiskLevel.MEDIUM)
                .recommendedAction("Verify pre-flight validation and connection tests before activating")
                .build());

        // 2. Downstream / Parallel Environment Tiers
        List<IntegrationEnvironment> allTenantEnvs = environmentRepository.findByScopeAndCompanyIdAndStatusNotOrderByOrderIndexAsc(
                env.getScope(), companyId, com.hyrrapp.modules.integration.environment.model.EnvironmentLifecycleStatus.ARCHIVED);

        for (IntegrationEnvironment otherEnv : allTenantEnvs) {
            if (!otherEnv.getId().equals(env.getId())) {
                Optional<IntegrationEnvironmentConfig> otherActive = configRepository
                        .findByEnvironmentIdAndInstanceIdAndIsActiveTrue(otherEnv.getId(), inst.getId());

                if (otherActive.isPresent()) {
                    affectedDownstreamTiersCount++;
                    boolean isDifferentVersion = !Objects.equals(otherActive.get().getConfigVersion(), config.getConfigVersion());
                    dependencies.add(DependencyImpactDto.builder()
                            .resourceType("ENVIRONMENT_TIER")
                            .resourceId(String.valueOf(otherEnv.getId()))
                            .resourceName(otherEnv.getName() + " [" + otherEnv.getEnvKey() + "]")
                            .relationship(otherEnv.isProduction() ? "Downstream Production Tier" : "Parallel Deployment Tier")
                            .potentialImpact(isDifferentVersion
                                    ? "Version drift: " + otherEnv.getName() + " is running v" + otherActive.get().getConfigVersion()
                                    : "Matching version currently deployed")
                            .riskLevel(otherEnv.isProduction() ? ChangeRiskLevel.HIGH : ChangeRiskLevel.LOW)
                            .recommendedAction(otherEnv.isProduction()
                                    ? "Validate in " + env.getName() + " thoroughly before promoting to " + otherEnv.getName()
                                    : "Synchronize configuration if environment parity is required")
                            .build());
                }
            }
        }

        // 3. Automation / Workflows
        try {
            List<AutomationRule> rules = automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(principal.getId());
            for (AutomationRule rule : rules) {
                boolean matchesInstance = rule.getActionConfig() != null &&
                        (rule.getActionConfig().contains(inst.getProviderId()) || rule.getActionConfig().contains(inst.getName()));
                if (matchesInstance || "ACTIVE".equalsIgnoreCase(rule.getStatus())) {
                    affectedWorkflowsCount++;
                    dependencies.add(DependencyImpactDto.builder()
                            .resourceType("WORKFLOW")
                            .resourceId(String.valueOf(rule.getId()))
                            .resourceName(rule.getName())
                            .relationship("Active Automation Rule")
                            .potentialImpact("Workflow steps dispatch events or read data via this integration")
                            .riskLevel(ChangeRiskLevel.MEDIUM)
                            .recommendedAction("Test workflow triggering after configuration activation")
                            .build());
                }
            }
        } catch (Exception ex) {
            log.warn("Could not inspect automation rules: {}", ex.getMessage());
        }

        // 4. Webhook Endpoints
        try {
            List<WebhookConfig> webhooks = webhookConfigRepository.findByOwnerUserId(principal.getId());
            for (WebhookConfig wh : webhooks) {
                affectedWebhooksCount++;
                dependencies.add(DependencyImpactDto.builder()
                        .resourceType("WEBHOOK")
                        .resourceId(String.valueOf(wh.getId()))
                        .resourceName(wh.getName() != null ? wh.getName() : wh.getUrl())
                        .relationship("Registered Outbound Webhook")
                        .potentialImpact("Webhook payloads and event delivery reliant on provider state")
                        .riskLevel(ChangeRiskLevel.LOW)
                        .recommendedAction("Verify webhook listeners receive events without formatting errors")
                        .build());
            }
        } catch (Exception ex) {
            log.warn("Could not inspect webhook configs: {}", ex.getMessage());
        }

        // 5. Alert Rules
        try {
            List<IntegrationAlertRule> alerts = alertRuleRepository.findAccessibleRules(principal.getId());
            for (IntegrationAlertRule alert : alerts) {
                if (Boolean.TRUE.equals(alert.getEnabled())) {
                    affectedAlertRulesCount++;
                    dependencies.add(DependencyImpactDto.builder()
                            .resourceType("ALERT_RULE")
                            .resourceId(String.valueOf(alert.getId()))
                            .resourceName(alert.getRuleName())
                            .relationship("Active Alert Incident Monitor")
                            .potentialImpact("Monitors failure thresholds and will fire alerts upon integration anomalies")
                            .riskLevel(ChangeRiskLevel.LOW)
                            .recommendedAction("Check alerts dashboard after activation for any threshold breaches")
                            .build());
                }
            }
        } catch (Exception ex) {
            log.warn("Could not inspect alert rules: {}", ex.getMessage());
        }

        // Mitigations
        if (env.isProduction()) {
            mitigations.add("Production gatekeeping active: requires formal review and separation-of-duties sign-off");
        }
        mitigations.add("Safe rollback enabled: Previous active version remains available for zero-downtime rollback");
        mitigations.add("Pre-flight schema validation must pass with VALID or WARNING before activation");

        ChangeRiskLevel overallImpact = config.getRiskLevel() != null ? config.getRiskLevel() :
                (env.isProduction() ? ChangeRiskLevel.HIGH : ChangeRiskLevel.MEDIUM);

        return ChangeImpactAnalysisDto.builder()
                .configId(config.getId())
                .configVersion(config.getConfigVersion())
                .environmentId(env.getId())
                .environmentName(env.getName())
                .instanceId(inst.getId())
                .instanceName(inst.getName())
                .providerId(inst.getProviderId())
                .overallImpactLevel(overallImpact)
                .affectedWorkflowsCount(affectedWorkflowsCount)
                .affectedWebhooksCount(affectedWebhooksCount)
                .affectedAlertRulesCount(affectedAlertRulesCount)
                .affectedDownstreamTiersCount(affectedDownstreamTiersCount)
                .dependencies(dependencies)
                .mitigations(mitigations)
                .build();
    }
}
