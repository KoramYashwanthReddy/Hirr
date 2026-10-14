package com.hyrrapp.modules.integration.alerts;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.alerts.controller.IntegrationAlertController;
import com.hyrrapp.modules.integration.alerts.dto.*;
import com.hyrrapp.modules.integration.alerts.model.AlertConditionType;
import com.hyrrapp.modules.integration.alerts.model.NotificationChannel;
import com.hyrrapp.modules.integration.alerts.service.IntegrationAlertEvaluationService;
import com.hyrrapp.modules.integration.alerts.service.IntegrationAlertService;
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
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationAlertControllerTest {

    @Mock private IntegrationAlertService alertService;
    @Mock private IntegrationAlertEvaluationService evaluationService;

    @InjectMocks
    private IntegrationAlertController controller;

    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        principal = UserPrincipal.builder().id(100L).email("tester@hyrrapp.com").build();
    }

    @Test
    @DisplayName("GET /metrics returns summary metrics")
    void metricsReturnsSummary() {
        AlertSummaryMetricsResponse metrics = AlertSummaryMetricsResponse.builder()
                .totalActive(4)
                .criticalCount(1)
                .warningCount(3)
                .build();

        when(alertService.getSummaryMetrics(principal)).thenReturn(metrics);

        ApiResponse<AlertSummaryMetricsResponse> response = controller.getSummaryMetrics(principal);

        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getData().totalActive()).isEqualTo(4);
        verify(alertService).getSummaryMetrics(principal);
    }

    @Test
    @DisplayName("GET / returns search page of incidents")
    void searchIncidentsReturnsPage() {
        AlertIncidentDto incident = AlertIncidentDto.builder()
                .id(1L)
                .title("Webhook Spike")
                .status(AlertStatus.ACTIVE)
                .build();

        Page<AlertIncidentDto> page = new PageImpl<>(List.of(incident));
        when(alertService.searchIncidents(eq(principal), any(), any(), any(), any(), any(), any())).thenReturn(page);

        ApiResponse<Page<AlertIncidentDto>> response = controller.searchIncidents(principal, AlertStatus.ACTIVE, null, null, null, null, 0, 20);

        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getData().getContent()).hasSize(1);
    }

    @Test
    @DisplayName("POST /{id}/acknowledge acknowledges alert")
    void acknowledgeAcknowledgesAlert() {
        AlertIncidentDto acked = AlertIncidentDto.builder()
                .id(10L)
                .status(AlertStatus.ACKNOWLEDGED)
                .build();

        when(alertService.acknowledgeAlert(eq(principal), eq(10L), any())).thenReturn(acked);

        ApiResponse<AlertIncidentDto> response = controller.acknowledgeAlert(principal, 10L, new AcknowledgeAlertRequest("Looking into it"));

        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getData().status()).isEqualTo(AlertStatus.ACKNOWLEDGED);
    }

    @Test
    @DisplayName("POST /{id}/resolve resolves alert")
    void resolveResolvesAlert() {
        AlertIncidentDto resolved = AlertIncidentDto.builder()
                .id(10L)
                .status(AlertStatus.RESOLVED)
                .build();

        when(alertService.resolveAlert(eq(principal), eq(10L), any())).thenReturn(resolved);

        ApiResponse<AlertIncidentDto> response = controller.resolveAlert(principal, 10L, new ResolveAlertRequest("Resolved issue"));

        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getData().status()).isEqualTo(AlertStatus.RESOLVED);
    }

    @Test
    @DisplayName("GET /rules returns list of rules")
    void rulesReturnsList() {
        AlertRuleDto rule = AlertRuleDto.builder()
                .id(1L)
                .ruleName("Health check rule")
                .build();

        when(alertService.getRules(principal)).thenReturn(List.of(rule));

        ApiResponse<List<AlertRuleDto>> response = controller.getRules(principal);

        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getData()).hasSize(1);
    }

    @Test
    @DisplayName("POST /evaluate triggers evaluation")
    void evaluateTriggersEvaluation() {
        AlertEvaluationResultDto evalResult = AlertEvaluationResultDto.builder()
                .evaluatedRulesCount(3)
                .newIncidentsCount(1)
                .build();

        when(evaluationService.evaluateForUser(principal)).thenReturn(evalResult);

        ApiResponse<AlertEvaluationResultDto> response = controller.triggerEvaluation(principal);

        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getData().evaluatedRulesCount()).isEqualTo(3);
    }

    @Test
    @DisplayName("Enforces authentication: unauthenticated principal throws AccessDeniedException")
    void unauthenticatedPrincipalThrows() {
        assertThrows(AccessDeniedException.class, () ->
                controller.getSummaryMetrics(null));
    }
}
