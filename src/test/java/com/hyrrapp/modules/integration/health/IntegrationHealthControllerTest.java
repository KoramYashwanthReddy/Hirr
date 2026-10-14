package com.hyrrapp.modules.integration.health;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.health.controller.IntegrationHealthController;
import com.hyrrapp.modules.integration.health.dto.*;
import com.hyrrapp.modules.integration.health.model.AlertSeverity;
import com.hyrrapp.modules.integration.health.model.AlertStatus;
import com.hyrrapp.modules.integration.health.model.HealthComponentType;
import com.hyrrapp.modules.integration.health.model.HealthState;
import com.hyrrapp.modules.integration.health.service.IntegrationHealthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationHealthControllerTest {

    @Mock
    private IntegrationHealthService healthService;

    @InjectMocks
    private IntegrationHealthController controller;

    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        principal = UserPrincipal.builder().id(100L).email("tester@hyrrapp.com").build();
    }

    @Test
    @DisplayName("GET /summary returns dashboard response wrapped in ApiResponse")
    void summaryReturnsDashboard() {
        IntegrationHealthDashboardResponse resp = IntegrationHealthDashboardResponse.builder()
                .overallHealth(HealthState.HEALTHY)
                .healthyCount(1)
                .windowMinutes(1440)
                .build();
        when(healthService.getDashboard(principal, 1440)).thenReturn(resp);

        ApiResponse<IntegrationHealthDashboardResponse> apiResponse = controller.getSummary(principal, 1440);

        assertThat(apiResponse.isSuccess()).isTrue();
        assertThat(apiResponse.getData().overallHealth()).isEqualTo(HealthState.HEALTHY);
        verify(healthService).getDashboard(principal, 1440);
    }

    @Test
    @DisplayName("GET /instances/{id} returns instance health detail")
    void getInstanceHealthReturnsDetail() {
        InstanceHealthDetailResponse detail = InstanceHealthDetailResponse.builder()
                .id(1L).name("Slack").healthState(HealthState.HEALTHY).build();
        when(healthService.getInstanceHealth(principal, 1L, 1440)).thenReturn(detail);

        ApiResponse<InstanceHealthDetailResponse> apiResponse = controller.getInstanceHealth(principal, 1L, 1440);

        assertThat(apiResponse.isSuccess()).isTrue();
        assertThat(apiResponse.getData().id()).isEqualTo(1L);
        verify(healthService).getInstanceHealth(principal, 1L, 1440);
    }

    @Test
    @DisplayName("POST /instances/{id}/check executes live health check")
    void checkInstanceHealthExecutesLiveCheck() {
        InstanceHealthDetailResponse detail = InstanceHealthDetailResponse.builder()
                .id(1L).name("Slack").healthState(HealthState.HEALTHY).build();
        when(healthService.checkInstanceHealth(principal, 1L)).thenReturn(detail);

        ApiResponse<InstanceHealthDetailResponse> apiResponse = controller.checkInstanceHealth(principal, 1L);

        assertThat(apiResponse.isSuccess()).isTrue();
        assertThat(apiResponse.getMessage()).contains("Health check completed");
        verify(healthService).checkInstanceHealth(principal, 1L);
    }

    @Test
    @DisplayName("GET /webhooks/{id} returns webhook health detail")
    void getWebhookHealthReturnsDetail() {
        WebhookHealthDetailResponse detail = WebhookHealthDetailResponse.builder()
                .endpointId(5L).endpointName("Zapier").healthState(HealthState.HEALTHY).build();
        when(healthService.getWebhookHealth(principal, 5L, 1440)).thenReturn(detail);

        ApiResponse<WebhookHealthDetailResponse> apiResponse = controller.getWebhookHealth(principal, 5L, 1440);

        assertThat(apiResponse.isSuccess()).isTrue();
        assertThat(apiResponse.getData().endpointId()).isEqualTo(5L);
        verify(healthService).getWebhookHealth(principal, 5L, 1440);
    }

    @Test
    @DisplayName("GET /workflows returns workflow health detail")
    void getWorkflowHealthReturnsDetail() {
        WorkflowHealthDetailResponse detail = WorkflowHealthDetailResponse.builder()
                .totalWorkflows(2).healthState(HealthState.HEALTHY).build();
        when(healthService.getWorkflowHealth(principal, 1440)).thenReturn(detail);

        ApiResponse<WorkflowHealthDetailResponse> apiResponse = controller.getWorkflowHealth(principal, 1440);

        assertThat(apiResponse.isSuccess()).isTrue();
        assertThat(apiResponse.getData().totalWorkflows()).isEqualTo(2);
        verify(healthService).getWorkflowHealth(principal, 1440);
    }

    @Test
    @DisplayName("GET /eventbus returns event bus health detail")
    void getEventBusHealthReturnsDetail() {
        EventBusHealthDetailResponse detail = EventBusHealthDetailResponse.builder()
                .pendingBacklogCount(0).healthState(HealthState.HEALTHY).build();
        when(healthService.getEventBusHealth(principal, 1440)).thenReturn(detail);

        ApiResponse<EventBusHealthDetailResponse> apiResponse = controller.getEventBusHealth(principal, 1440);

        assertThat(apiResponse.isSuccess()).isTrue();
        assertThat(apiResponse.getData().pendingBacklogCount()).isZero();
        verify(healthService).getEventBusHealth(principal, 1440);
    }

    @Test
    @DisplayName("POST /alerts/{alertId}/ack acknowledges alert")
    void acknowledgeAlertUpdatesStatus() {
        IntegrationHealthAlertDto alert = IntegrationHealthAlertDto.builder()
                .alertId("alt-1").status(AlertStatus.ACKNOWLEDGED).build();
        when(healthService.acknowledgeAlert(eq(principal), eq("alt-1"), any())).thenReturn(alert);

        ApiResponse<IntegrationHealthAlertDto> apiResponse = controller.acknowledgeAlert(principal, "alt-1", new AcknowledgeAlertRequest("Looking into it"));

        assertThat(apiResponse.isSuccess()).isTrue();
        assertThat(apiResponse.getData().status()).isEqualTo(AlertStatus.ACKNOWLEDGED);
        verify(healthService).acknowledgeAlert(eq(principal), eq("alt-1"), any());
    }
}
