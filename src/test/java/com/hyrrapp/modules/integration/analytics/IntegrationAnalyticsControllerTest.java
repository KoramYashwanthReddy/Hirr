package com.hyrrapp.modules.integration.analytics;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.integration.analytics.controller.IntegrationAnalyticsController;
import com.hyrrapp.modules.integration.analytics.dto.*;
import com.hyrrapp.modules.integration.analytics.model.AnalyticsTimeInterval;
import com.hyrrapp.modules.integration.analytics.service.IntegrationAnalyticsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationAnalyticsControllerTest {

    @Mock
    private IntegrationAnalyticsService analyticsService;

    @InjectMocks
    private IntegrationAnalyticsController controller;

    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        principal = UserPrincipal.builder().id(100L).email("analytics-controller-user@hyrrapp.com").build();
    }

    @Test
    @DisplayName("GET /overview returns AnalyticsOverviewResponse wrapped in ApiResponse")
    void overviewReturnsApiResponse() {
        AnalyticsOverviewResponse resp = AnalyticsOverviewResponse.builder()
                .totalOperations(10L)
                .successfulOperations(9L)
                .failedOperations(1L)
                .overallSuccessRate(90.0)
                .build();
        when(analyticsService.getOverview(eq(principal), any(), any(), eq(AnalyticsTimeInterval.DAILY)))
                .thenReturn(resp);

        ApiResponse<AnalyticsOverviewResponse> apiResponse = controller.getOverview(principal, null, null, AnalyticsTimeInterval.DAILY);

        assertThat(apiResponse.isSuccess()).isTrue();
        assertThat(apiResponse.getData().totalOperations()).isEqualTo(10L);
        assertThat(apiResponse.getData().overallSuccessRate()).isEqualTo(90.0);
        verify(analyticsService).getOverview(eq(principal), any(), any(), eq(AnalyticsTimeInterval.DAILY));
    }

    @Test
    @DisplayName("GET /timeseries returns TimeseriesAnalyticsResponse")
    void timeseriesReturnsApiResponse() {
        TimeseriesAnalyticsResponse resp = TimeseriesAnalyticsResponse.builder()
                .interval(AnalyticsTimeInterval.DAILY)
                .dataPoints(Collections.emptyList())
                .build();
        when(analyticsService.getTimeseries(eq(principal), any(), any(), eq(AnalyticsTimeInterval.DAILY)))
                .thenReturn(resp);

        ApiResponse<TimeseriesAnalyticsResponse> apiResponse = controller.getTimeseries(principal, null, null, AnalyticsTimeInterval.DAILY);

        assertThat(apiResponse.isSuccess()).isTrue();
        assertThat(apiResponse.getData().interval()).isEqualTo(AnalyticsTimeInterval.DAILY);
        verify(analyticsService).getTimeseries(eq(principal), any(), any(), eq(AnalyticsTimeInterval.DAILY));
    }

    @Test
    @DisplayName("GET /webhooks returns WebhookAnalyticsResponse")
    void webhooksReturnsApiResponse() {
        WebhookAnalyticsResponse resp = WebhookAnalyticsResponse.builder()
                .uniqueDeliveries(5L)
                .deliverySuccessRate(100.0)
                .build();
        when(analyticsService.getWebhookAnalytics(eq(principal), any(), any(), eq(10L)))
                .thenReturn(resp);

        ApiResponse<WebhookAnalyticsResponse> apiResponse = controller.getWebhookAnalytics(principal, null, null, 10L);

        assertThat(apiResponse.isSuccess()).isTrue();
        assertThat(apiResponse.getData().uniqueDeliveries()).isEqualTo(5L);
        verify(analyticsService).getWebhookAnalytics(eq(principal), any(), any(), eq(10L));
    }

    @Test
    @DisplayName("GET /workflows returns WorkflowAnalyticsResponse")
    void workflowsReturnsApiResponse() {
        WorkflowAnalyticsResponse resp = WorkflowAnalyticsResponse.builder()
                .totalExecutions(8L)
                .successRate(87.5)
                .build();
        when(analyticsService.getWorkflowAnalytics(eq(principal), any(), any(), eq(20L)))
                .thenReturn(resp);

        ApiResponse<WorkflowAnalyticsResponse> apiResponse = controller.getWorkflowAnalytics(principal, null, null, 20L);

        assertThat(apiResponse.isSuccess()).isTrue();
        assertThat(apiResponse.getData().totalExecutions()).isEqualTo(8L);
        verify(analyticsService).getWorkflowAnalytics(eq(principal), any(), any(), eq(20L));
    }

    @Test
    @DisplayName("GET /eventbus returns EventBusAnalyticsResponse")
    void eventbusReturnsApiResponse() {
        EventBusAnalyticsResponse resp = EventBusAnalyticsResponse.builder()
                .totalPublished(15L)
                .totalProcessed(15L)
                .build();
        when(analyticsService.getEventBusAnalytics(eq(principal), any(), any(), eq(EventType.APPLICATION_SUBMITTED)))
                .thenReturn(resp);

        ApiResponse<EventBusAnalyticsResponse> apiResponse = controller.getEventBusAnalytics(principal, null, null, EventType.APPLICATION_SUBMITTED);

        assertThat(apiResponse.isSuccess()).isTrue();
        assertThat(apiResponse.getData().totalPublished()).isEqualTo(15L);
        verify(analyticsService).getEventBusAnalytics(eq(principal), any(), any(), eq(EventType.APPLICATION_SUBMITTED));
    }

    @Test
    @DisplayName("GET /providers returns ProviderUsageAnalyticsResponse")
    void providersReturnsApiResponse() {
        ProviderUsageAnalyticsResponse resp = ProviderUsageAnalyticsResponse.builder()
                .totalConfiguredInstances(2)
                .activeInstances(1)
                .build();
        when(analyticsService.getProviderUsage(eq(principal), any(), any()))
                .thenReturn(resp);

        ApiResponse<ProviderUsageAnalyticsResponse> apiResponse = controller.getProviderUsage(principal, null, null);

        assertThat(apiResponse.isSuccess()).isTrue();
        assertThat(apiResponse.getData().totalConfiguredInstances()).isEqualTo(2);
        verify(analyticsService).getProviderUsage(eq(principal), any(), any());
    }

    @Test
    @DisplayName("GET /export returns CSV attachment response")
    void exportReturnsCsv() {
        byte[] csv = "Header1,Header2\r\nval1,val2\r\n".getBytes(StandardCharsets.UTF_8);
        when(analyticsService.exportCsv(eq(principal), any(), any())).thenReturn(csv);

        ResponseEntity<byte[]> response = controller.exportCsv(principal, null, null);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getHeaders().getContentType().toString()).contains("text/csv");
        assertThat(response.getHeaders().getFirst("Content-Disposition")).contains("attachment; filename=\"integration-analytics-");
        assertThat(response.getBody()).isEqualTo(csv);
        verify(analyticsService).exportCsv(eq(principal), any(), any());
    }

    @Test
    @DisplayName("Unauthenticated principal throws AccessDeniedException on all endpoints")
    void unauthenticatedThrowsAccessDenied() {
        assertThrows(AccessDeniedException.class, () -> controller.getOverview(null, null, null, AnalyticsTimeInterval.DAILY));
        assertThrows(AccessDeniedException.class, () -> controller.getTimeseries(null, null, null, AnalyticsTimeInterval.DAILY));
        assertThrows(AccessDeniedException.class, () -> controller.getWebhookAnalytics(null, null, null, null));
        assertThrows(AccessDeniedException.class, () -> controller.getWorkflowAnalytics(null, null, null, null));
        assertThrows(AccessDeniedException.class, () -> controller.getEventBusAnalytics(null, null, null, null));
        assertThrows(AccessDeniedException.class, () -> controller.getProviderUsage(null, null, null));
        assertThrows(AccessDeniedException.class, () -> controller.exportCsv(null, null, null));
    }
}
