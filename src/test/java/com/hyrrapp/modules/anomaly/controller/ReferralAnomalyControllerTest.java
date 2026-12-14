package com.hyrrapp.modules.anomaly.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.anomaly.dto.*;
import com.hyrrapp.modules.anomaly.model.AnomalyCategory;
import com.hyrrapp.modules.anomaly.model.AnomalySeverity;
import com.hyrrapp.modules.anomaly.model.ContextClassification;
import com.hyrrapp.modules.anomaly.model.DeviceCategory;
import com.hyrrapp.modules.anomaly.service.ReferralAnomalyDetectionService;
import com.hyrrapp.modules.anomaly.util.TrustedNetworkResolver;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 24: Referral Anomaly Controller Tests")
class ReferralAnomalyControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @Mock
    private ReferralAnomalyDetectionService anomalyService;

    @Mock
    private TrustedNetworkResolver networkResolver;

    @InjectMocks
    private ReferralAnomalyController anomalyController;

    private final Authentication authentication = new UsernamePasswordAuthenticationToken(
            UserPrincipal.builder().id(999L).email("self@example.test").role(Role.USER).enabled(true).build(),
            null, List.of(new SimpleGrantedAuthority("ROLE_USER")));

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        mockMvc = MockMvcBuilders.standaloneSetup(anomalyController).build();
    }

    @Test
    @DisplayName("POST /api/v1/referrals/anomalies/evaluate - evaluates technical context")
    void shouldEvaluateAnomaly() throws Exception {
        AnomalyEvaluationResponse response = AnomalyEvaluationResponse.builder()
                .subjectId("usr-999")
                .contextClassification(ContextClassification.NEW_CONTEXT)
                .deviceCategory(DeviceCategory.DESKTOP)
                .browserFamily("Chrome")
                .osFamily("Windows")
                .networkPrefix("198.51.100.0/24")
                .elevatedConcern(false)
                .summary("No technical or behavioral anomalies detected.")
                .build();

        when(networkResolver.resolveClientIp(any())).thenReturn("198.51.100.12");
        when(anomalyService.evaluateAnomaly(any(AnomalyEvaluationRequest.class))).thenReturn(response);

        AnomalyEvaluationRequest req = AnomalyEvaluationRequest.builder()
                .subjectId("999")
                .activityType("REFERRAL_SUBMISSION")
                .build();

        mockMvc.perform(post("/api/v1/referrals/anomalies/evaluate")
                        .principal(authentication)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.subjectId").value("usr-999"))
                .andExpect(jsonPath("$.data.contextClassification").value("NEW_CONTEXT"))
                .andExpect(jsonPath("$.data.deviceCategory").value("DESKTOP"));
    }

    @Test
    void selfEvaluationReplacesSpoofedTelemetry() {
        when(networkResolver.resolveClientIp(any())).thenReturn("198.51.100.12");
        AnomalyEvaluationRequest request = AnomalyEvaluationRequest.builder()
                .subjectId("999").activityType("REFERRAL_SUBMISSION")
                .rawIp("203.0.113.99").rawClientId("spoofed-device")
                .sessionId("spoofed-session").correlationId("spoofed-correlation").build();
        MockHttpServletRequest http = new MockHttpServletRequest();
        http.addHeader("User-Agent", "verified-request-agent");
        anomalyController.evaluateAnomaly(request, authentication, http);
        assertEquals("ACCOUNT", request.getSubjectType());
        assertEquals("999", request.getSubjectId());
        assertEquals("198.51.100.12", request.getRawIp());
        assertEquals("verified-request-agent", request.getUserAgent());
        assertNull(request.getRawClientId());
        assertNull(request.getSessionId());
        assertNotEquals("spoofed-correlation", request.getCorrelationId());
        verify(anomalyService).evaluateAnomaly(request);
    }

    @Test
    void rejectsOtherSubjectAndUnsupportedSubjectType() {
        AnomalyEvaluationRequest request = AnomalyEvaluationRequest.builder()
                .subjectId("1000").activityType("REFERRAL_SUBMISSION").build();
        assertThrows(AccessDeniedException.class,
                () -> anomalyController.evaluateAnomaly(request, authentication, new MockHttpServletRequest()));
        request.setSubjectId("999");
        request.setSubjectType("REFERRAL_LINK");
        assertThrows(AccessDeniedException.class,
                () -> anomalyController.evaluateAnomaly(request, authentication, new MockHttpServletRequest()));
        verify(anomalyService, never()).evaluateAnomaly(any());
    }

    @Test
    @DisplayName("GET /api/v1/admin/referral-anomalies/rules - lists anomaly rules")
    void shouldGetRules() throws Exception {
        ReferralAnomalyRuleDto rule = ReferralAnomalyRuleDto.builder()
                .id(1L)
                .ruleCode("RULE_SHARED_DEVICE_CONTEXT")
                .ruleName("Shared Device Context")
                .anomalyCategory(AnomalyCategory.SHARED_DEVICE_CONTEXT)
                .severity(AnomalySeverity.HIGH)
                .enabled(true)
                .build();

        when(anomalyService.getRules(any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(rule)));

        mockMvc.perform(get("/api/v1/admin/referral-anomalies/rules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].ruleCode").value("RULE_SHARED_DEVICE_CONTEXT"))
                .andExpect(jsonPath("$.data.content[0].severity").value("HIGH"));
    }

    @Test
    @DisplayName("POST /api/v1/admin/referral-anomalies/rules - creates new rule")
    void shouldCreateRule() throws Exception {
        CreateAnomalyRuleRequest req = CreateAnomalyRuleRequest.builder()
                .ruleCode("RULE_CUSTOM_REUSE")
                .ruleName("Custom Network Reuse")
                .anomalyCategory(AnomalyCategory.NETWORK_CONTEXT_REUSE)
                .severity(AnomalySeverity.MEDIUM)
                .windowSeconds(3600)
                .thresholdValue(4.0)
                .minObservationCount(2)
                .build();

        ReferralAnomalyRuleDto created = ReferralAnomalyRuleDto.builder()
                .id(10L)
                .ruleCode("RULE_CUSTOM_REUSE")
                .ruleName("Custom Network Reuse")
                .anomalyCategory(AnomalyCategory.NETWORK_CONTEXT_REUSE)
                .severity(AnomalySeverity.MEDIUM)
                .enabled(true)
                .build();

        when(anomalyService.createRule(any(CreateAnomalyRuleRequest.class))).thenReturn(created);

        mockMvc.perform(post("/api/v1/admin/referral-anomalies/rules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.ruleCode").value("RULE_CUSTOM_REUSE"));
    }

    @Test
    @DisplayName("GET /api/v1/admin/referral-anomalies/findings - lists findings")
    void shouldGetFindings() throws Exception {
        ReferralAnomalyFindingDto finding = ReferralAnomalyFindingDto.builder()
                .id(50L)
                .findingReference("ANM-TEST-1")
                .subjectId("usr-suspicious")
                .ruleCode("RULE_DEVICE_CONTEXT_SHIFT")
                .anomalyCategory(AnomalyCategory.DEVICE_CONTEXT_CHANGE)
                .severity(AnomalySeverity.LOW)
                .title("Device Shift Detected")
                .explanation("Context shifted to desktop")
                .detectedAt(LocalDateTime.now())
                .build();

        when(anomalyService.getFindings(any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(finding)));

        mockMvc.perform(get("/api/v1/admin/referral-anomalies/findings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].findingReference").value("ANM-TEST-1"))
                .andExpect(jsonPath("$.data.content[0].severity").value("LOW"));
    }

    @Test
    @DisplayName("POST /api/v1/admin/referral-anomalies/findings/{id}/review - marks reviewed")
    void shouldMarkFindingReviewed() throws Exception {
        mockMvc.perform(post("/api/v1/admin/referral-anomalies/findings/50/review"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(anomalyService).markFindingReviewed(50L);
    }

    @Test
    @DisplayName("GET /api/v1/admin/referral-anomalies/metrics - retrieves metrics")
    void shouldGetMetrics() throws Exception {
        ReferralAnomalyMetricsDto metrics = ReferralAnomalyMetricsDto.builder()
                .totalFindings(45)
                .recentFindings(12)
                .totalObservations(1200)
                .findingsByCategory(Map.of("DEVICE_CONTEXT_CHANGE", 15L))
                .findingsBySeverity(Map.of("HIGH", 5L))
                .build();

        when(anomalyService.getMetrics(any())).thenReturn(metrics);

        mockMvc.perform(get("/api/v1/admin/referral-anomalies/metrics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalFindings").value(45))
                .andExpect(jsonPath("$.data.totalObservations").value(1200));
    }
}

