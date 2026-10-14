package com.hyrrapp.modules.integration.alerts;

import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.integration.alerts.dto.AlertEvaluationResultDto;
import com.hyrrapp.modules.integration.alerts.entity.IntegrationAlertIncident;
import com.hyrrapp.modules.integration.alerts.entity.IntegrationAlertRule;
import com.hyrrapp.modules.integration.alerts.model.AlertConditionType;
import com.hyrrapp.modules.integration.alerts.model.NotificationChannel;
import com.hyrrapp.modules.integration.alerts.repository.IntegrationAlertIncidentRepository;
import com.hyrrapp.modules.integration.alerts.repository.IntegrationAlertRuleRepository;
import com.hyrrapp.modules.integration.alerts.service.impl.IntegrationAlertEvaluationServiceImpl;
import com.hyrrapp.modules.integration.alerts.service.impl.IntegrationAlertNotificationDispatcher;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.health.model.AlertSeverity;
import com.hyrrapp.modules.integration.health.model.AlertStatus;
import com.hyrrapp.modules.integration.model.IntegrationHealthStatus;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.superadmin.entity.WebhookConfig;
import com.hyrrapp.modules.superadmin.repository.WebhookConfigRepository;
import com.hyrrapp.modules.webhook.delivery.WebhookDelivery;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryRepository;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryStatus;
import com.hyrrapp.modules.webhook.recovery.WebhookDeadLetterRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationAlertEvaluationServiceTest {

    @Mock private IntegrationAlertRuleRepository ruleRepository;
    @Mock private IntegrationAlertIncidentRepository incidentRepository;
    @Mock private IntegrationAlertNotificationDispatcher notificationDispatcher;
    @Mock private IntegrationInstanceRepository instanceRepository;
    @Mock private WebhookConfigRepository webhookConfigRepository;
    @Mock private WebhookDeliveryRepository webhookDeliveryRepository;
    @Mock private WebhookDeadLetterRepository webhookDeadLetterRepository;
    @Mock private AutomationExecutionRepository automationExecutionRepository;
    @Mock private OutboxEventRepository outboxEventRepository;

    @InjectMocks
    private IntegrationAlertEvaluationServiceImpl evaluationService;

    private IntegrationAlertRule degradedHealthRule;
    private IntegrationAlertRule webhookFailureRule;

    @BeforeEach
    void setUp() {
        degradedHealthRule = IntegrationAlertRule.builder()
                .id(1L)
                .userId(100L)
                .ruleName("Instance Health Degradation")
                .conditionType(AlertConditionType.INTEGRATION_HEALTH_DEGRADED)
                .severity(AlertSeverity.CRITICAL)
                .thresholdValue(0.0)
                .windowMinutes(60)
                .cooldownMinutes(15)
                .notificationChannel(NotificationChannel.IN_APP)
                .enabled(true)
                .build();

        webhookFailureRule = IntegrationAlertRule.builder()
                .id(2L)
                .userId(100L)
                .ruleName("Webhook Delivery Failures")
                .conditionType(AlertConditionType.WEBHOOK_DELIVERY_FAILURE_RATE)
                .severity(AlertSeverity.ERROR)
                .thresholdValue(20.0)
                .windowMinutes(60)
                .cooldownMinutes(15)
                .notificationChannel(NotificationChannel.IN_APP)
                .enabled(true)
                .build();
    }

    @Test
    @DisplayName("Creates new incident when instance health degrades")
    void createsIncidentOnHealthDegradation() {
        when(ruleRepository.findByEnabledTrue()).thenReturn(List.of(degradedHealthRule));

        IntegrationInstance instance = IntegrationInstance.builder()
                .id(10L)
                .providerId("salesforce")
                .userId(100L)
                .healthStatus(IntegrationHealthStatus.DEGRADED)
                .lastErrorSummary("Connection timeout")
                .build();

        when(instanceRepository.findByUserId(100L)).thenReturn(List.of(instance));
        when(incidentRepository.findByFingerprintAndStatusIn(anyString(), anyCollection())).thenReturn(Optional.empty());
        when(incidentRepository.save(any(IntegrationAlertIncident.class))).thenAnswer(i -> i.getArgument(0));

        AlertEvaluationResultDto result = evaluationService.evaluateAll();

        assertThat(result.evaluatedRulesCount()).isEqualTo(1);
        assertThat(result.newIncidentsCount()).isEqualTo(1);

        ArgumentCaptor<IntegrationAlertIncident> captor = ArgumentCaptor.forClass(IntegrationAlertIncident.class);
        verify(incidentRepository).save(captor.capture());
        IntegrationAlertIncident saved = captor.getValue();

        assertThat(saved.getFingerprint()).isEqualTo("RULE-1:INSTANCE:10");
        assertThat(saved.getStatus()).isEqualTo(AlertStatus.ACTIVE);
        assertThat(saved.getSeverity()).isEqualTo(AlertSeverity.CRITICAL);
        assertThat(saved.getOccurrenceCount()).isEqualTo(1);
        verify(notificationDispatcher).dispatch(eq(saved), eq(degradedHealthRule));
    }

    @Test
    @DisplayName("Deduplicates repeated detections by incrementing occurrenceCount")
    void deduplicatesRepeatedObservations() {
        when(ruleRepository.findByEnabledTrue()).thenReturn(List.of(degradedHealthRule));

        IntegrationInstance instance = IntegrationInstance.builder()
                .id(10L)
                .providerId("salesforce")
                .userId(100L)
                .healthStatus(IntegrationHealthStatus.DEGRADED)
                .build();

        IntegrationAlertIncident existing = IntegrationAlertIncident.builder()
                .id(99L)
                .ruleId(1L)
                .userId(100L)
                .fingerprint("RULE-1:INSTANCE:10")
                .status(AlertStatus.ACTIVE)
                .occurrenceCount(1)
                .firstDetectedAt(LocalDateTime.now().minusMinutes(20))
                .lastDetectedAt(LocalDateTime.now().minusMinutes(20))
                .build();

        when(instanceRepository.findByUserId(100L)).thenReturn(List.of(instance));
        when(incidentRepository.findByFingerprintAndStatusIn(eq("RULE-1:INSTANCE:10"), anyCollection())).thenReturn(Optional.of(existing));
        when(incidentRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        AlertEvaluationResultDto result = evaluationService.evaluateAll();

        assertThat(result.updatedIncidentsCount()).isEqualTo(1);
        assertThat(result.newIncidentsCount()).isEqualTo(0);
        assertThat(existing.getOccurrenceCount()).isEqualTo(2);
        verify(notificationDispatcher).dispatch(eq(existing), eq(degradedHealthRule));
    }

    @Test
    @DisplayName("Auto-resolves active incident when condition clears")
    void autoResolvesWhenConditionClears() {
        when(ruleRepository.findByEnabledTrue()).thenReturn(List.of(degradedHealthRule));

        // Instance is healthy now
        IntegrationInstance healthyInstance = IntegrationInstance.builder()
                .id(10L)
                .providerId("salesforce")
                .userId(100L)
                .healthStatus(IntegrationHealthStatus.HEALTHY)
                .build();

        when(instanceRepository.findByUserId(100L)).thenReturn(List.of(healthyInstance));

        IntegrationAlertIncident activeIncident = IntegrationAlertIncident.builder()
                .id(99L)
                .ruleId(1L)
                .userId(100L)
                .fingerprint("RULE-1:INSTANCE:10")
                .status(AlertStatus.ACTIVE)
                .occurrenceCount(3)
                .build();

        when(incidentRepository.findAccessibleActive(eq(100L), anyCollection())).thenReturn(List.of(activeIncident));

        AlertEvaluationResultDto result = evaluationService.evaluateAll();

        assertThat(result.resolvedIncidentsCount()).isEqualTo(1);
        assertThat(activeIncident.getStatus()).isEqualTo(AlertStatus.RESOLVED);
        assertThat(activeIncident.getResolvedBy()).isEqualTo("SYSTEM_AUTO_RESOLVER");
        verify(incidentRepository).save(activeIncident);
    }

    @Test
    @DisplayName("Evaluates webhook failure rate threshold crossing")
    void evaluatesWebhookFailureThreshold() {
        when(ruleRepository.findByEnabledTrue()).thenReturn(List.of(webhookFailureRule));

        WebhookConfig config = WebhookConfig.builder()
                .id(50L)
                .name("Payment Events")
                .url("https://api.example.com/hooks")
                .ownerUserId(100L)
                .build();

        when(webhookConfigRepository.findByOwnerUserId(100L)).thenReturn(List.of(config));

        // 4 deliveries: 2 failed, 2 succeeded = 50% failure rate (threshold is 20%)
        WebhookDelivery d1 = WebhookDelivery.builder().id(1L).status(WebhookDeliveryStatus.FAILED).createdAt(LocalDateTime.now().minusMinutes(5)).build();
        WebhookDelivery d2 = WebhookDelivery.builder().id(2L).status(WebhookDeliveryStatus.FAILED).createdAt(LocalDateTime.now().minusMinutes(10)).build();
        WebhookDelivery d3 = WebhookDelivery.builder().id(3L).status(WebhookDeliveryStatus.SUCCEEDED).createdAt(LocalDateTime.now().minusMinutes(15)).build();
        WebhookDelivery d4 = WebhookDelivery.builder().id(4L).status(WebhookDeliveryStatus.SUCCEEDED).createdAt(LocalDateTime.now().minusMinutes(20)).build();

        when(webhookDeliveryRepository.findByEndpointIdAndCreatedAtAfter(eq(50L), any())).thenReturn(List.of(d1, d2, d3, d4));
        when(incidentRepository.findByFingerprintAndStatusIn(anyString(), anyCollection())).thenReturn(Optional.empty());
        when(incidentRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        AlertEvaluationResultDto result = evaluationService.evaluateAll();

        assertThat(result.newIncidentsCount()).isEqualTo(1);
        ArgumentCaptor<IntegrationAlertIncident> captor = ArgumentCaptor.forClass(IntegrationAlertIncident.class);
        verify(incidentRepository).save(captor.capture());
        IntegrationAlertIncident saved = captor.getValue();
        assertThat(saved.getCurrentValue()).isEqualTo(50.0);
        assertThat(saved.getComponentType()).isEqualTo("WEBHOOK");
    }

    @Test
    @DisplayName("Handles evaluation failure in single rule gracefully")
    void handlesRuleEvaluationFailureGracefully() {
        when(ruleRepository.findByEnabledTrue()).thenReturn(List.of(degradedHealthRule, webhookFailureRule));
        when(instanceRepository.findByUserId(100L)).thenThrow(new RuntimeException("Database timeout"));
        when(webhookConfigRepository.findByOwnerUserId(100L)).thenReturn(Collections.emptyList());

        AlertEvaluationResultDto result = evaluationService.evaluateAll();

        // 2 rules were evaluated, error in first didn't prevent second from running
        assertThat(result.evaluatedRulesCount()).isEqualTo(2);
    }
}
