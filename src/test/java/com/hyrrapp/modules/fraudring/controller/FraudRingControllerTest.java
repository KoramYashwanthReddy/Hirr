package com.hyrrapp.modules.fraudring.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.fraudring.dto.*;
import com.hyrrapp.modules.fraudring.model.*;
import com.hyrrapp.modules.fraudring.service.FraudRingAnalysisService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 25: Fraud Ring Controller Tests")
class FraudRingControllerTest {

    private MockMvc mockMvc;

    @Mock
    private FraudRingAnalysisService analysisService;

    @InjectMocks
    private FraudRingController controller;

    private ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("POST /analyze triggers analysis and returns 200 OK")
    void testTriggerAnalysis() throws Exception {
        FraudRingAnalysisRunDto run = FraudRingAnalysisRunDto.builder()
                .id(1L)
                .runReference("FRR-ABC12345")
                .companyId(10L)
                .triggerType(AnalysisRunTrigger.MANUAL)
                .status(AnalysisRunStatus.COMPLETED)
                .nodesEvaluated(15)
                .edgesEvaluated(25)
                .clustersFound(2)
                .durationMs(120L)
                .startedAt(LocalDateTime.now())
                .completedAt(LocalDateTime.now())
                .build();

        when(analysisService.triggerAnalysis(any(), any(), any())).thenReturn(run);

        TriggerAnalysisRequest req = TriggerAnalysisRequest.builder()
                .lookbackDays(30)
                .maxTraversalDepth(3)
                .build();

        mockMvc.perform(post("/api/v1/admin/referral-fraud-rings/analyze")
                        .param("companyId", "10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.runReference").value("FRR-ABC12345"))
                .andExpect(jsonPath("$.data.clustersFound").value(2));
    }

    @Test
    @DisplayName("GET /clusters returns paginated clusters")
    void testGetClusters() throws Exception {
        FraudRingClusterDto c1 = FraudRingClusterDto.builder()
                .id(1L)
                .clusterReference("FRC-XYZ99999")
                .companyId(10L)
                .clusterName("Reciprocal Loop Ring")
                .primaryPattern(FraudRingPatternCategory.RECIPROCAL_REFERRAL_LOOPS)
                .severity(ClusterSeverity.HIGH)
                .riskScore(75)
                .status(ClusterStatus.DETECTED)
                .memberCount(2)
                .build();

        when(analysisService.getClusters(any(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(c1), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/admin/referral-fraud-rings/clusters")
                        .param("companyId", "10")
                        .param("severity", "HIGH"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].clusterReference").value("FRC-XYZ99999"));
    }

    @Test
    @DisplayName("GET /clusters/{id} returns cluster detail with graph payload")
    void testGetClusterDetail() throws Exception {
        FraudRingClusterDetailDto detail = FraudRingClusterDetailDto.builder()
                .id(1L)
                .clusterReference("FRC-DETAIL-1")
                .companyId(10L)
                .clusterName("Colluding Ring")
                .primaryPattern(FraudRingPatternCategory.COMBINED_EVIDENCE_PATTERNS)
                .severity(ClusterSeverity.CRITICAL)
                .riskScore(95)
                .confidenceScore(0.92)
                .status(ClusterStatus.DETECTED)
                .members(List.of(FraudRingMemberDto.builder().entityId("usr-1").entityType(EntityType.ACCOUNT).displayLabel("User 1").roleInCluster("RING_LEADER").build()))
                .graphNodes(List.of(GraphNodeDto.builder().id("ACCOUNT:usr-1").entityType(EntityType.ACCOUNT).entityId("usr-1").build()))
                .build();

        when(analysisService.getClusterDetail(any(), eq(10L), eq(1L))).thenReturn(detail);

        mockMvc.perform(get("/api/v1/admin/referral-fraud-rings/clusters/1")
                        .param("companyId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.clusterReference").value("FRC-DETAIL-1"))
                .andExpect(jsonPath("$.data.members[0].entityId").value("usr-1"));
    }

    @Test
    @DisplayName("PATCH /clusters/{id}/status updates lifecycle status")
    void testUpdateClusterStatus() throws Exception {
        FraudRingClusterDto updated = FraudRingClusterDto.builder()
                .id(1L)
                .clusterReference("FRC-UPDATE-1")
                .companyId(10L)
                .status(ClusterStatus.UNDER_INVESTIGATION)
                .build();

        when(analysisService.updateClusterStatus(any(), eq(10L), eq(1L), any())).thenReturn(updated);

        UpdateClusterStatusRequest req = UpdateClusterStatusRequest.builder()
                .status(ClusterStatus.UNDER_INVESTIGATION)
                .reviewNotes("Review initiated by fraud officer")
                .build();

        mockMvc.perform(patch("/api/v1/admin/referral-fraud-rings/clusters/1/status")
                        .param("companyId", "10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("UNDER_INVESTIGATION"));
    }

    @Test
    @DisplayName("GET /metrics returns aggregated KPI counters")
    void testGetMetrics() throws Exception {
        FraudRingMetricsDto metrics = FraudRingMetricsDto.builder()
                .totalClusters(5)
                .highSeverityClusters(2)
                .criticalSeverityClusters(1)
                .underInvestigationCount(2)
                .confirmedViolationsCount(0)
                .dismissedCount(1)
                .totalAnalysisRuns(4)
                .patternDistribution(Map.of("RECIPROCAL_REFERRAL_LOOPS", 2L))
                .build();

        when(analysisService.getMetrics(any(), eq(10L))).thenReturn(metrics);

        mockMvc.perform(get("/api/v1/admin/referral-fraud-rings/metrics")
                        .param("companyId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalClusters").value(5))
                .andExpect(jsonPath("$.data.criticalSeverityClusters").value(1));
    }
}

