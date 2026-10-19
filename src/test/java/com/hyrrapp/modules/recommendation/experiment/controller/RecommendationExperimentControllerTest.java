package com.hyrrapp.modules.recommendation.experiment.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.experiment.dto.*;
import com.hyrrapp.modules.recommendation.experiment.entity.ExperimentAuditLog;
import com.hyrrapp.modules.recommendation.experiment.model.*;
import com.hyrrapp.modules.recommendation.experiment.service.RecommendationExperimentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class RecommendationExperimentControllerTest {

    @Mock
    private RecommendationExperimentService experimentService;

    @InjectMocks
    private RecommendationExperimentController controller;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private UserPrincipal adminPrincipal;
    private ExperimentDto sampleExperimentDto;

    @BeforeEach
    void setUp() {
        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.ADMIN)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                    @Override
                    public boolean supportsParameter(MethodParameter parameter) {
                        return parameter.getParameterType().equals(UserPrincipal.class);
                    }

                    @Override
                    public Object resolveArgument(MethodParameter parameter,
                                                  ModelAndViewContainer mavContainer,
                                                  NativeWebRequest webRequest,
                                                  WebDataBinderFactory binderFactory) {
                        return adminPrincipal;
                    }
                })
                .build();

        sampleExperimentDto = ExperimentDto.builder()
                .id(1L)
                .experimentKey("EXP-JOB-FRESHNESS")
                .name("Job Recommendation Freshness Optimization")
                .status(ExperimentStatus.DRAFT)
                .unitType(ExperimentalUnitType.USER)
                .primaryMetric(ExperimentMetricType.CLICK_THROUGH_RATE)
                .minSampleSize(100)
                .confidenceThreshold(0.95)
                .configurationVersion(1)
                .variants(List.of(
                        ExperimentVariantDto.builder().id(101L).variantKey("CONTROL").isControl(true).trafficAllocation(50.0).build(),
                        ExperimentVariantDto.builder().id(102L).variantKey("VARIANT_A").isControl(false).trafficAllocation(50.0).build()
                ))
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/experiments creates experiment")
    void createExperiment_endpoint() throws Exception {
        ExperimentCreateRequest request = ExperimentCreateRequest.builder()
                .experimentKey("EXP-JOB-FRESHNESS")
                .name("Job Recommendation Freshness Optimization")
                .category(RecommendationCategory.JOBS)
                .unitType(ExperimentalUnitType.USER)
                .primaryMetric(ExperimentMetricType.CLICK_THROUGH_RATE)
                .variants(List.of(
                        ExperimentVariantDto.builder().variantKey("CONTROL").name("Control").isControl(true).trafficAllocation(50.0).build(),
                        ExperimentVariantDto.builder().variantKey("VARIANT_A").name("Variant A").isControl(false).trafficAllocation(50.0).build()
                ))
                .build();

        when(experimentService.createExperiment(any(), any())).thenReturn(sampleExperimentDto);

        mockMvc.perform(post("/api/v1/recommendations/experiments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.experimentKey").value("EXP-JOB-FRESHNESS"))
                .andExpect(jsonPath("$.data.status").value("DRAFT"));

        verify(experimentService).createExperiment(any(), any());
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/experiments lists experiments")
    void listExperiments_endpoint() throws Exception {
        PageResponse<ExperimentDto> pageResponse = PageResponse.of(
                new PageImpl<>(List.of(sampleExperimentDto), PageRequest.of(0, 20), 1)
        );

        when(experimentService.listExperiments(any(), any(), any(), any(), eq(0), eq(20)))
                .thenReturn(pageResponse);

        mockMvc.perform(get("/api/v1/recommendations/experiments")
                        .param("page", "0")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].experimentKey").value("EXP-JOB-FRESHNESS"));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/experiments/{id} retrieves experiment details")
    void getExperiment_endpoint() throws Exception {
        when(experimentService.getExperiment(any(), eq(1L))).thenReturn(sampleExperimentDto);

        mockMvc.perform(get("/api/v1/recommendations/experiments/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(1L));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/experiments/{id}/transition transitions status")
    void transitionLifecycle_endpoint() throws Exception {
        sampleExperimentDto.setStatus(ExperimentStatus.READY);
        ExperimentTransitionRequest request = ExperimentTransitionRequest.builder()
                .action(ExperimentLifecycleAction.PREPARE)
                .reason("Configuration validated and ready for launch")
                .build();

        when(experimentService.transitionLifecycle(any(), eq(1L), any())).thenReturn(sampleExperimentDto);

        mockMvc.perform(post("/api/v1/recommendations/experiments/1/transition")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("READY"));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/experiments/{id}/rollback executes emergency rollback")
    void rollbackExperiment_endpoint() throws Exception {
        sampleExperimentDto.setStatus(ExperimentStatus.CANCELLED);
        ExperimentRollbackRequest request = ExperimentRollbackRequest.builder()
                .reason("Elevated recommendation dismissal rate detected")
                .details("Dismissals spiked by 28% over 3-hour window")
                .build();

        when(experimentService.rollbackExperiment(any(), eq(1L), any())).thenReturn(sampleExperimentDto);

        mockMvc.perform(post("/api/v1/recommendations/experiments/1/rollback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/experiments/{id}/assignment returns assigned variant")
    void resolveAssignment_endpoint() throws Exception {
        ExperimentAssignmentDto asgn = ExperimentAssignmentDto.builder()
                .id(99L)
                .experimentId(1L)
                .variantId(102L)
                .variantKey("VARIANT_A")
                .unitType(ExperimentalUnitType.USER)
                .unitId("USER:42")
                .freshnessWeight(0.35)
                .build();

        when(experimentService.resolveAssignment(eq(1L), eq(ExperimentalUnitType.USER), eq("USER:42")))
                .thenReturn(asgn);

        mockMvc.perform(get("/api/v1/recommendations/experiments/1/assignment")
                        .param("unitType", "USER")
                        .param("unitId", "USER:42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.variantKey").value("VARIANT_A"))
                .andExpect(jsonPath("$.data.freshnessWeight").value(0.35));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/experiments/exposures records exposure")
    void recordExposure_endpoint() throws Exception {
        ExperimentExposureRequest request = ExperimentExposureRequest.builder()
                .experimentId(1L)
                .variantId(102L)
                .unitId("USER:42")
                .trackingId("TRK-EXP-12345")
                .category(RecommendationCategory.JOBS)
                .targetId(501L)
                .position(1)
                .rankingVersion("v21.1.0")
                .build();

        mockMvc.perform(post("/api/v1/recommendations/experiments/exposures")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(experimentService).recordExposure(any());
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/experiments/{id}/evaluation returns statistical report")
    void evaluateExperiment_endpoint() throws Exception {
        ExperimentEvaluationDto eval = ExperimentEvaluationDto.builder()
                .experimentId(1L)
                .experimentKey("EXP-JOB-FRESHNESS")
                .primaryMetric(ExperimentMetricType.CLICK_THROUGH_RATE)
                .resultStatus(ExperimentResultStatus.POSITIVE_SIGNAL)
                .winningVariantKey("VARIANT_A")
                .totalAssignments(1200L)
                .totalExposures(1050L)
                .guardrailReport(ExperimentGuardrailReportDto.builder().allGuardrailsPassed(true).build())
                .build();

        when(experimentService.evaluateExperiment(any(), eq(1L))).thenReturn(eval);

        mockMvc.perform(get("/api/v1/recommendations/experiments/1/evaluation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.resultStatus").value("POSITIVE_SIGNAL"))
                .andExpect(jsonPath("$.data.winningVariantKey").value("VARIANT_A"));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/experiments/{id}/audit-logs returns audit records")
    void getAuditLogs_endpoint() throws Exception {
        ExperimentAuditLog log = ExperimentAuditLog.builder()
                .id(1L)
                .experimentId(1L)
                .action("CREATED")
                .newStatus("DRAFT")
                .reason("Initial experiment setup")
                .build();

        when(experimentService.getAuditLogs(any(), eq(1L))).thenReturn(List.of(log));

        mockMvc.perform(get("/api/v1/recommendations/experiments/1/audit-logs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].action").value("CREATED"));
    }
}
