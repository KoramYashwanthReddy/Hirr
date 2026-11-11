package com.hyrrapp.modules.velocity.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.velocity.dto.*;
import com.hyrrapp.modules.velocity.model.VelocityActivityType;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementAction;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementMode;
import com.hyrrapp.modules.velocity.model.VelocityPolicyScope;
import com.hyrrapp.modules.velocity.service.ReferralVelocityService;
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
@DisplayName("Module 23: Referral Velocity Limiter Controller Tests")
class ReferralVelocityControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @Mock
    private ReferralVelocityService velocityService;

    @InjectMocks
    private ReferralVelocityController velocityController;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        mockMvc = MockMvcBuilders.standaloneSetup(velocityController).build();
    }

    @Test
    @DisplayName("POST /api/v1/referrals/velocity/check - returns evaluation decision")
    void shouldCheckVelocity() throws Exception {
        VelocityDecisionDto decision = VelocityDecisionDto.builder()
                .allowed(true)
                .action(VelocityEnforcementAction.ALLOW)
                .activityType(VelocityActivityType.REFERRAL_LINK_CREATE)
                .observedCount(1)
                .maxLimit(10)
                .windowSeconds(60)
                .reason("Operation within velocity limits")
                .build();

        when(velocityService.checkVelocity(any(VelocityCheckRequest.class))).thenReturn(decision);

        VelocityCheckRequest req = VelocityCheckRequest.builder()
                .activityType(VelocityActivityType.REFERRAL_LINK_CREATE)
                .actorId("usr-123")
                .build();

        mockMvc.perform(post("/api/v1/referrals/velocity/check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.allowed").value(true))
                .andExpect(jsonPath("$.data.action").value("ALLOW"))
                .andExpect(jsonPath("$.data.observedCount").value(1));
    }

    @Test
    @DisplayName("GET /api/v1/admin/referral-velocity/policies - returns paginated policies")
    void shouldGetPolicies() throws Exception {
        ReferralVelocityPolicyDto policy = ReferralVelocityPolicyDto.builder()
                .id(1L)
                .policyCode("POL_BURST")
                .policyName("Burst Limit")
                .activityType(VelocityActivityType.REFERRAL_SUBMISSION)
                .scope(VelocityPolicyScope.PER_ACCOUNT)
                .maxOperations(5)
                .windowSeconds(60)
                .action(VelocityEnforcementAction.THROTTLE)
                .enforcementMode(VelocityEnforcementMode.ENFORCE)
                .active(true)
                .build();

        when(velocityService.getPolicies(any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(policy)));

        mockMvc.perform(get("/api/v1/admin/referral-velocity/policies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].policyCode").value("POL_BURST"))
                .andExpect(jsonPath("$.data.content[0].maxOperations").value(5));
    }

    @Test
    @DisplayName("POST /api/v1/admin/referral-velocity/policies - creates new policy")
    void shouldCreatePolicy() throws Exception {
        CreateVelocityPolicyRequest req = CreateVelocityPolicyRequest.builder()
                .policyCode("POL_NEW_BURST")
                .policyName("New Burst Limit")
                .activityType(VelocityActivityType.REFERRAL_CLAIM_CREATE)
                .scope(VelocityPolicyScope.PER_ACCOUNT)
                .maxOperations(3)
                .windowSeconds(60)
                .action(VelocityEnforcementAction.THROTTLE)
                .enforcementMode(VelocityEnforcementMode.ENFORCE)
                .build();

        ReferralVelocityPolicyDto created = ReferralVelocityPolicyDto.builder()
                .id(10L)
                .policyCode("POL_NEW_BURST")
                .policyName("New Burst Limit")
                .activityType(VelocityActivityType.REFERRAL_CLAIM_CREATE)
                .scope(VelocityPolicyScope.PER_ACCOUNT)
                .maxOperations(3)
                .windowSeconds(60)
                .action(VelocityEnforcementAction.THROTTLE)
                .enforcementMode(VelocityEnforcementMode.ENFORCE)
                .active(true)
                .build();

        when(velocityService.createPolicy(any(CreateVelocityPolicyRequest.class))).thenReturn(created);

        mockMvc.perform(post("/api/v1/admin/referral-velocity/policies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.policyCode").value("POL_NEW_BURST"));
    }

    @Test
    @DisplayName("GET /api/v1/admin/referral-velocity/metrics - returns metrics summary")
    void shouldGetMetrics() throws Exception {
        ReferralVelocityMetricsDto metrics = ReferralVelocityMetricsDto.builder()
                .totalEvents(250)
                .throttledEvents(30)
                .blockedEvents(5)
                .riskReferredEvents(12)
                .activeEnforcements(2)
                .eventsByActivity(Map.of("REFERRAL_SUBMISSION", 100L))
                .build();

        when(velocityService.getMetrics(any())).thenReturn(metrics);

        mockMvc.perform(get("/api/v1/admin/referral-velocity/metrics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalEvents").value(250))
                .andExpect(jsonPath("$.data.throttledEvents").value(30));
    }

    @Test
    @DisplayName("POST /api/v1/admin/referral-velocity/enforcements/{id}/release - releases block")
    void shouldReleaseEnforcement() throws Exception {
        ReleaseEnforcementRequest req = ReleaseEnforcementRequest.builder()
                .reason("Verified false positive")
                .notes("Account verified via support")
                .build();

        ReferralVelocityEnforcementDto released = ReferralVelocityEnforcementDto.builder()
                .id(42L)
                .enforcementReference("ENF-TEST-42")
                .actorId("usr-candidate")
                .active(false)
                .releasedBy("ADMIN")
                .releaseReason("Verified false positive")
                .releasedAt(LocalDateTime.now())
                .build();

        when(velocityService.releaseEnforcement(eq(42L), any(), any(ReleaseEnforcementRequest.class)))
                .thenReturn(released);

        mockMvc.perform(post("/api/v1/admin/referral-velocity/enforcements/42/release")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.active").value(false))
                .andExpect(jsonPath("$.data.releaseReason").value("Verified false positive"));
    }
}

