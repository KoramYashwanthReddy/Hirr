package com.hyrrapp.modules.integration.logs;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.logs.controller.IntegrationActivityExplorerController;
import com.hyrrapp.modules.integration.logs.dto.*;
import com.hyrrapp.modules.integration.logs.model.ActivityCategory;
import com.hyrrapp.modules.integration.logs.model.ActivityOutcome;
import com.hyrrapp.modules.integration.logs.service.IntegrationActivityExplorerService;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IntegrationActivityExplorerControllerTest {

    @Mock
    private IntegrationActivityExplorerService activityService;

    @InjectMocks
    private IntegrationActivityExplorerController controller;

    private UserPrincipal testPrincipal;

    @BeforeEach
    void setUp() {
        testPrincipal = UserPrincipal.builder()
                .id(100L)
                .email("test@example.com")
                .firstName("Test")
                .lastName("User")
                .password("PasswordHash")
                .enabled(true)
                .authorities(Collections.emptyList())
                .build();
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(testPrincipal, null, testPrincipal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    @DisplayName("searchActivities returns paginated activity items")
    void searchActivities_returnsPage() {
        UnifiedActivityItemDto item = UnifiedActivityItemDto.builder()
                .activityId("del-1")
                .category(ActivityCategory.WEBHOOK_DELIVERY)
                .eventType("WEBHOOK_DELIVERY")
                .outcome(ActivityOutcome.SUCCESS)
                .occurredAt(LocalDateTime.now())
                .summary("Sent event to endpoint")
                .build();
        Page<UnifiedActivityItemDto> page = new PageImpl<>(List.of(item), PageRequest.of(0, 20), 1);

        when(activityService.searchActivities(
                eq(testPrincipal),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                any(PageRequest.class)
        )).thenReturn(page);

        ApiResponse<Page<UnifiedActivityItemDto>> response = controller.searchActivities(
                testPrincipal,
                null,
                null,
                null,
                null,
                null,
                null,
                0,
                20
        );

        assertThat(response).isNotNull();
        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getData().getContent()).hasSize(1);
        assertThat(response.getData().getContent().get(0).activityId()).isEqualTo("del-1");
    }

    @Test
    @DisplayName("getActivityDetail returns full activity detail response")
    void getActivityDetail_returnsDetail() {
        UnifiedActivityItemDto item = UnifiedActivityItemDto.builder()
                .activityId("del-1")
                .category(ActivityCategory.WEBHOOK_DELIVERY)
                .outcome(ActivityOutcome.SUCCESS)
                .occurredAt(LocalDateTime.now())
                .summary("Delivery ok")
                .build();

        UnifiedActivityDetailResponse detail = UnifiedActivityDetailResponse.builder()
                .item(item)
                .details("Delivery succeeded")
                .hasCorrelationTrace(true)
                .relatedDeliveriesCount(1)
                .relatedExecutionsCount(0)
                .build();

        when(activityService.getActivityDetail(testPrincipal, "del-1")).thenReturn(detail);

        ApiResponse<UnifiedActivityDetailResponse> response = controller.getActivityDetail(testPrincipal, "del-1");

        assertThat(response).isNotNull();
        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getData().item().activityId()).isEqualTo("del-1");
        verify(activityService).getActivityDetail(testPrincipal, "del-1");
    }

    @Test
    @DisplayName("getTraceGraph returns hierarchical trace tree")
    void getTraceGraph_returnsTraceTree() {
        TraceNodeDto rootNode = TraceNodeDto.builder()
                .nodeId("evt-123")
                .nodeType("OUTBOX_EVENT")
                .title("CANDIDATE_APPLIED")
                .status("PUBLISHED")
                .timestamp(LocalDateTime.now())
                .detail("Outbox event published")
                .build();

        IntegrationTraceGraphResponse trace = IntegrationTraceGraphResponse.builder()
                .eventId("evt-123")
                .rootEvent(rootNode)
                .workflowNodes(Collections.emptyList())
                .webhookNodes(Collections.emptyList())
                .recoveryNodes(Collections.emptyList())
                .totalNodes(1)
                .build();

        when(activityService.getTraceGraph(testPrincipal, "evt-123")).thenReturn(trace);

        ApiResponse<IntegrationTraceGraphResponse> response = controller.getTraceGraph(testPrincipal, "evt-123");

        assertThat(response).isNotNull();
        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getData().eventId()).isEqualTo("evt-123");
        assertThat(response.getData().totalNodes()).isEqualTo(1);
    }

    @Test
    @DisplayName("getFilterOptions returns available metadata for filters")
    void getFilterOptions_returnsOptions() {
        ActivityFilterOptionsDto options = ActivityFilterOptionsDto.builder()
                .categories(List.of("WEBHOOK_DELIVERY", "WORKFLOW_EXECUTION"))
                .outcomes(List.of("SUCCESS", "FAILURE"))
                .endpoints(List.of(Map.of("id", 1L, "name", "Slack")))
                .rules(List.of(Map.of("id", 10L, "name", "AutoReject")))
                .instances(Collections.emptyList())
                .build();

        when(activityService.getFilterOptions(testPrincipal)).thenReturn(options);

        ApiResponse<ActivityFilterOptionsDto> response = controller.getFilterOptions(testPrincipal);

        assertThat(response).isNotNull();
        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getData().categories()).contains("WEBHOOK_DELIVERY");
    }

    @Test
    @DisplayName("exportCsv returns formatted CSV file entity")
    void exportCsv_returnsCsvFile() {
        byte[] csvContent = "activity_id,category,activity_type,outcome,timestamp,summary\n".getBytes(StandardCharsets.UTF_8);

        when(activityService.exportCsv(
                eq(testPrincipal),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull()
        )).thenReturn(csvContent);

        ResponseEntity<byte[]> response = controller.exportCsv(
                testPrincipal,
                null,
                null,
                null,
                null,
                null,
                null
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType().toString()).contains("text/csv");
        assertThat(response.getHeaders().getFirst("Content-Disposition")).contains("attachment; filename=\"integration-activities-");
        assertThat(response.getBody()).isEqualTo(csvContent);
    }

    @Test
    @DisplayName("unauthenticated call throws AccessDeniedException")
    void requireAuth_throwsWhenPrincipalNull() {
        assertThatThrownBy(() -> controller.searchActivities(null, null, null, null, null, null, null, 0, 20))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Authenticated user required");
    }
}
