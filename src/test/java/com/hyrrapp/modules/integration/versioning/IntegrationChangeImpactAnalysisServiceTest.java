package com.hyrrapp.modules.integration.versioning;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import com.hyrrapp.modules.integration.alerts.entity.IntegrationAlertRule;
import com.hyrrapp.modules.integration.alerts.repository.IntegrationAlertRuleRepository;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironment;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironmentConfig;
import com.hyrrapp.modules.integration.environment.model.EnvironmentType;
import com.hyrrapp.modules.integration.environment.repository.IntegrationConfigPromotionRecordRepository;
import com.hyrrapp.modules.integration.environment.repository.IntegrationEnvironmentConfigRepository;
import com.hyrrapp.modules.integration.environment.repository.IntegrationEnvironmentRepository;
import com.hyrrapp.modules.integration.environment.service.IntegrationEnvironmentService;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import com.hyrrapp.modules.integration.versioning.dto.ChangeImpactAnalysisDto;
import com.hyrrapp.modules.integration.versioning.model.ChangeRiskLevel;
import com.hyrrapp.modules.integration.versioning.service.IntegrationChangeImpactAnalysisService;
import com.hyrrapp.modules.superadmin.entity.WebhookConfig;
import com.hyrrapp.modules.superadmin.repository.WebhookConfigRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IntegrationChangeImpactAnalysisServiceTest {

    @Mock
    private IntegrationEnvironmentService environmentService;

    @Mock
    private IntegrationEnvironmentRepository environmentRepository;

    @Mock
    private IntegrationEnvironmentConfigRepository configRepository;

    @Mock
    private IntegrationInstanceRepository instanceRepository;

    @Mock
    private IntegrationAuthorizationService authorizationService;

    @Mock
    private AutomationRuleRepository automationRuleRepository;

    @Mock
    private WebhookConfigRepository webhookConfigRepository;

    @Mock
    private IntegrationAlertRuleRepository alertRuleRepository;

    @Mock
    private IntegrationConfigPromotionRecordRepository promotionRecordRepository;

    @InjectMocks
    private IntegrationChangeImpactAnalysisService impactService;

    private UserPrincipal principal;
    private IntegrationEnvironment devEnv;
    private IntegrationEnvironment prodEnv;
    private IntegrationInstance instance;
    private IntegrationEnvironmentConfig config;

    @BeforeEach
    void setUp() {
        principal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.COMPANY_OWNER)
                .build();

        devEnv = IntegrationEnvironment.builder()
                .id(10L)
                .envKey("development")
                .name("Development")
                .scope(IntegrationScope.COMPANY)
                .isProduction(false)
                .build();

        prodEnv = IntegrationEnvironment.builder()
                .id(20L)
                .envKey("production")
                .name("Production")
                .scope(IntegrationScope.COMPANY)
                .isProduction(true)
                .build();

        instance = IntegrationInstance.builder()
                .id(50L)
                .name("Primary Slack")
                .providerId("slack")
                .build();

        config = IntegrationEnvironmentConfig.builder()
                .id(101L)
                .environmentId(10L)
                .instanceId(50L)
                .configVersion(2)
                .riskLevel(ChangeRiskLevel.HIGH)
                .build();
    }

    @Test
    @DisplayName("analyzeImpact: Gathers real persisted dependencies across environments, workflows, webhooks, and alerts")
    void analyzeImpact_gathersRealDependencies() {
        when(environmentService.findAndAuthorize(principal, 10L)).thenReturn(devEnv);
        when(configRepository.findById(101L)).thenReturn(Optional.of(config));
        when(instanceRepository.findById(50L)).thenReturn(Optional.of(instance));
        when(authorizationService.resolvePrimaryCompanyId(principal)).thenReturn(99L);

        when(environmentRepository.findByScopeAndCompanyIdAndStatusNotOrderByOrderIndexAsc(
                IntegrationScope.COMPANY, 99L, com.hyrrapp.modules.integration.environment.model.EnvironmentLifecycleStatus.ARCHIVED))
                .thenReturn(List.of(devEnv, prodEnv));

        IntegrationEnvironmentConfig prodActive = IntegrationEnvironmentConfig.builder()
                .id(201L)
                .environmentId(20L)
                .instanceId(50L)
                .configVersion(1)
                .isActive(true)
                .build();

        when(configRepository.findByEnvironmentIdAndInstanceIdAndIsActiveTrue(20L, 50L))
                .thenReturn(Optional.of(prodActive));

        AutomationRule rule = new AutomationRule();
        rule.setId(88L);
        rule.setName("Notify on Hire");
        rule.setStatus("ACTIVE");
        rule.setActionConfig("{\"provider\":\"slack\",\"channel\":\"general\"}");

        when(automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(1L)).thenReturn(List.of(rule));

        WebhookConfig webhook = WebhookConfig.builder()
                .id(77L)
                .name("Slack Outbound Events")
                .url("https://hooks.slack.com/services/123")
                .build();

        when(webhookConfigRepository.findByOwnerUserId(1L)).thenReturn(List.of(webhook));

        IntegrationAlertRule alert = IntegrationAlertRule.builder()
                .id(66L)
                .ruleName("Slack Sync Failure Monitor")
                .enabled(true)
                .build();

        when(alertRuleRepository.findAccessibleRules(1L)).thenReturn(List.of(alert));

        ChangeImpactAnalysisDto analysis = impactService.analyzeImpact(principal, 10L, 101L);

        assertThat(analysis.getAffectedDownstreamTiersCount()).isEqualTo(1);
        assertThat(analysis.getAffectedWorkflowsCount()).isEqualTo(1);
        assertThat(analysis.getAffectedWebhooksCount()).isEqualTo(1);
        assertThat(analysis.getAffectedAlertRulesCount()).isEqualTo(1);

        assertThat(analysis.getDependencies()).anyMatch(d -> d.getResourceType().equals("PROVIDER_ADAPTER"));
        assertThat(analysis.getDependencies()).anyMatch(d -> d.getResourceType().equals("ENVIRONMENT_TIER"));
        assertThat(analysis.getDependencies()).anyMatch(d -> d.getResourceType().equals("WORKFLOW"));
        assertThat(analysis.getDependencies()).anyMatch(d -> d.getResourceType().equals("WEBHOOK"));
        assertThat(analysis.getDependencies()).anyMatch(d -> d.getResourceType().equals("ALERT_RULE"));
    }
}
