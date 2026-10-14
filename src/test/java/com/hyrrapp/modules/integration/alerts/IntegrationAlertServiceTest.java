package com.hyrrapp.modules.integration.alerts;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.alerts.dto.*;
import com.hyrrapp.modules.integration.alerts.entity.IntegrationAlertIncident;
import com.hyrrapp.modules.integration.alerts.entity.IntegrationAlertRule;
import com.hyrrapp.modules.integration.alerts.model.AlertConditionType;
import com.hyrrapp.modules.integration.alerts.model.NotificationChannel;
import com.hyrrapp.modules.integration.alerts.repository.IntegrationAlertIncidentRepository;
import com.hyrrapp.modules.integration.alerts.repository.IntegrationAlertNotificationLogRepository;
import com.hyrrapp.modules.integration.alerts.repository.IntegrationAlertRuleRepository;
import com.hyrrapp.modules.integration.alerts.service.impl.IntegrationAlertServiceImpl;
import com.hyrrapp.modules.integration.health.model.AlertSeverity;
import com.hyrrapp.modules.integration.health.model.AlertStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationAlertServiceTest {

    @Mock private IntegrationAlertRuleRepository ruleRepository;
    @Mock private IntegrationAlertIncidentRepository incidentRepository;
    @Mock private IntegrationAlertNotificationLogRepository notificationLogRepository;

    @InjectMocks
    private IntegrationAlertServiceImpl alertService;

    private UserPrincipal normalUser;
    private UserPrincipal superAdmin;
    private IntegrationAlertIncident activeIncident;

    @BeforeEach
    void setUp() {
        normalUser = UserPrincipal.builder()
                .id(100L)
                .email("tester@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        superAdmin = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();

        activeIncident = IntegrationAlertIncident.builder()
                .id(10L)
                .userId(100L)
                .ruleId(1L)
                .fingerprint("RULE-1:INSTANCE:5")
                .componentType("INSTANCE")
                .componentId(5L)
                .componentName("Workday")
                .conditionType(AlertConditionType.INTEGRATION_HEALTH_DEGRADED)
                .severity(AlertSeverity.CRITICAL)
                .status(AlertStatus.ACTIVE)
                .title("Integration health degraded: Workday")
                .summary("Connection timeout detected")
                .currentValue(1.0)
                .thresholdValue(0.0)
                .occurrenceCount(1)
                .firstDetectedAt(LocalDateTime.now().minusHours(1))
                .lastDetectedAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("Calculates summary metrics correctly")
    void calculatesSummaryMetrics() {
        when(incidentRepository.countByStatus(eq(false), eq(100L), eq(AlertStatus.ACTIVE))).thenReturn(3L);
        when(incidentRepository.countByStatus(eq(false), eq(100L), eq(AlertStatus.ACKNOWLEDGED))).thenReturn(2L);
        when(incidentRepository.countBySeverityAndStatusIn(eq(false), eq(100L), eq(AlertSeverity.CRITICAL), any())).thenReturn(1L);
        when(incidentRepository.countBySeverityAndStatusIn(eq(false), eq(100L), eq(AlertSeverity.ERROR), any())).thenReturn(2L);
        when(incidentRepository.countBySeverityAndStatusIn(eq(false), eq(100L), eq(AlertSeverity.WARNING), any())).thenReturn(2L);
        when(incidentRepository.countResolvedSince(eq(false), eq(100L), any())).thenReturn(5L);

        AlertSummaryMetricsResponse resp = alertService.getSummaryMetrics(normalUser);

        assertThat(resp.totalActive()).isEqualTo(5L);
        assertThat(resp.criticalCount()).isEqualTo(1L);
        assertThat(resp.errorCount()).isEqualTo(2L);
        assertThat(resp.warningCount()).isEqualTo(2L);
        assertThat(resp.acknowledgedCount()).isEqualTo(2L);
        assertThat(resp.resolved24hCount()).isEqualTo(5L);
    }

    @Test
    @DisplayName("Searches incidents with filters and pagination")
    void searchesIncidents() {
        Page<IntegrationAlertIncident> page = new PageImpl<>(List.of(activeIncident));
        when(incidentRepository.searchIncidents(eq(false), eq(100L), eq(AlertStatus.ACTIVE), eq(AlertSeverity.CRITICAL), isNull(), isNull(), isNull(), any()))
                .thenReturn(page);

        Page<AlertIncidentDto> result = alertService.searchIncidents(normalUser, AlertStatus.ACTIVE, AlertSeverity.CRITICAL, null, null, null, PageRequest.of(0, 10));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).title()).isEqualTo("Integration health degraded: Workday");
    }

    @Test
    @DisplayName("Retrieves incident details with rule and activity explorer link")
    void retrievesIncidentDetail() {
        when(incidentRepository.findById(10L)).thenReturn(Optional.of(activeIncident));
        when(notificationLogRepository.findByIncidentIdOrderBySentAtDesc(10L)).thenReturn(Collections.emptyList());

        AlertIncidentDetailResponse detail = alertService.getIncidentDetail(normalUser, 10L);

        assertThat(detail.incident()).isNotNull();
        assertThat(detail.incident().id()).isEqualTo(10L);
        assertThat(detail.activityExplorerUrl()).contains("query=Workday");
    }

    @Test
    @DisplayName("Acknowledges active alert successfully")
    void acknowledgesActiveAlert() {
        when(incidentRepository.findById(10L)).thenReturn(Optional.of(activeIncident));
        when(incidentRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        AlertIncidentDto dto = alertService.acknowledgeAlert(normalUser, 10L, new AcknowledgeAlertRequest("Investigating with team"));

        assertThat(dto.status()).isEqualTo(AlertStatus.ACKNOWLEDGED);
        assertThat(activeIncident.getAcknowledgedBy()).isEqualTo("tester@hyrrapp.com");
        assertThat(activeIncident.getAcknowledgedAt()).isNotNull();
    }

    @Test
    @DisplayName("Rejects acknowledging an already resolved alert")
    void rejectsAcknowledgingResolvedAlert() {
        activeIncident.setStatus(AlertStatus.RESOLVED);
        when(incidentRepository.findById(10L)).thenReturn(Optional.of(activeIncident));

        assertThrows(BadRequestException.class, () ->
                alertService.acknowledgeAlert(normalUser, 10L, new AcknowledgeAlertRequest("Note")));
    }

    @Test
    @DisplayName("Resolves an active alert successfully and records resolution notes")
    void resolvesActiveAlert() {
        when(incidentRepository.findById(10L)).thenReturn(Optional.of(activeIncident));
        when(incidentRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        AlertIncidentDto dto = alertService.resolveAlert(normalUser, 10L, new ResolveAlertRequest("Upstream provider restored"));

        assertThat(dto.status()).isEqualTo(AlertStatus.RESOLVED);
        assertThat(activeIncident.getResolvedBy()).isEqualTo("tester@hyrrapp.com");
        assertThat(activeIncident.getResolutionNotes()).isEqualTo("Upstream provider restored");
    }

    @Test
    @DisplayName("Enforces tenant isolation: foreign alert is inaccessible")
    void enforcesTenantIsolationOnIncident() {
        IntegrationAlertIncident foreignIncident = IntegrationAlertIncident.builder()
                .id(20L)
                .userId(999L) // different user
                .status(AlertStatus.ACTIVE)
                .build();

        when(incidentRepository.findById(20L)).thenReturn(Optional.of(foreignIncident));

        assertThrows(ResourceNotFoundException.class, () ->
                alertService.getIncidentDetail(normalUser, 20L));
    }

    @Test
    @DisplayName("Creates alert rule with server-side owner assignment")
    void createsAlertRule() {
        CreateAlertRuleRequest req = new CreateAlertRuleRequest(
                "Custom Slack Alert",
                AlertConditionType.WEBHOOK_DELIVERY_FAILURE_RATE,
                AlertSeverity.WARNING,
                15.0,
                30,
                10,
                NotificationChannel.BOTH,
                true
        );

        when(ruleRepository.existsByRuleNameAndUserId("Custom Slack Alert", 100L)).thenReturn(false);
        when(ruleRepository.save(any(IntegrationAlertRule.class))).thenAnswer(i -> {
            IntegrationAlertRule r = i.getArgument(0);
            r.setId(77L);
            return r;
        });

        AlertRuleDto ruleDto = alertService.createRule(normalUser, req);

        assertThat(ruleDto.id()).isEqualTo(77L);
        assertThat(ruleDto.userId()).isEqualTo(100L);
        assertThat(ruleDto.thresholdValue()).isEqualTo(15.0);
    }

    @Test
    @DisplayName("Toggles rule enabled state")
    void togglesRuleState() {
        IntegrationAlertRule rule = IntegrationAlertRule.builder()
                .id(5L)
                .userId(100L)
                .enabled(true)
                .build();

        when(ruleRepository.findById(5L)).thenReturn(Optional.of(rule));
        when(ruleRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        AlertRuleDto updated = alertService.toggleRule(normalUser, 5L);

        assertThat(updated.enabled()).isFalse();
    }

    @Test
    @DisplayName("Prevents unauthorized modification of foreign rules")
    void preventsUnauthorizedRuleModification() {
        IntegrationAlertRule foreignRule = IntegrationAlertRule.builder()
                .id(5L)
                .userId(888L) // other user
                .enabled(true)
                .build();

        when(ruleRepository.findById(5L)).thenReturn(Optional.of(foreignRule));

        assertThrows(AccessDeniedException.class, () ->
                alertService.toggleRule(normalUser, 5L));
    }
}
