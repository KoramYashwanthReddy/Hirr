package com.hyrrapp.modules.velocity.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.velocity.dto.*;
import com.hyrrapp.modules.velocity.model.VelocityActivityType;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementAction;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementMode;
import com.hyrrapp.modules.velocity.model.VelocityPolicyScope;
import com.hyrrapp.modules.velocity.service.ReferralVelocityService;
import com.hyrrapp.modules.anomaly.util.TrustedNetworkResolver;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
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
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 23: Referral Velocity Limiter Controller Tests")
class ReferralVelocityControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @Mock
    private ReferralVelocityService velocityService;

    @Mock
    private TrustedNetworkResolver networkResolver;

    @InjectMocks
    private ReferralVelocityController velocityController;

    private final Authentication authentication = new UsernamePasswordAuthenticationToken(
            UserPrincipal.builder().id(999L).email("self@example.test").role(Role.USER).enabled(true).build(),
            null, List.of(new SimpleGrantedAuthority("ROLE_USER")));

    private final Authentication adminAuthentication = new UsernamePasswordAuthenticationToken(
            UserPrincipal.builder().id(100L).email("admin@example.test").role(Role.ADMIN).enabled(true).build(),
            null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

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

        when(velocityService.checkSelfVelocity(any(VelocityCheckRequest.class))).thenReturn(decision);
        when(networkResolver.resolveClientIp(any())).thenReturn("198.51.100.12");

        VelocityCheckRequest req = VelocityCheckRequest.builder()
                .activityType(VelocityActivityType.REFERRAL_LINK_CREATE)
                .actorId("999")
                .build();

        mockMvc.perform(post("/api/v1/referrals/velocity/check")
                        .principal(authentication)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.allowed").value(true))
                .andExpect(jsonPath("$.data.action").value("ALLOW"))
                .andExpect(jsonPath("$.data.observedCount").value(1));
    }

    @Test
    void selfCheckUsesVerifiedIdentityAndNetworkAddress() {
        when(networkResolver.resolveClientIp(any())).thenReturn("198.51.100.12");
        VelocityCheckRequest request = VelocityCheckRequest.builder()
                .activityType(VelocityActivityType.REFERRAL_LINK_CREATE)
                .clientIp("203.0.113.99")
                .build();
        velocityController.checkVelocity(request, authentication, new MockHttpServletRequest());
        assertEquals("999", request.getActorId());
        assertNull(request.getResourceId());
        assertEquals("198.51.100.12", request.getClientIp());
        assertNull(request.getCompanyId());
        verify(velocityService).checkSelfVelocity(request);
    }

    @Test
    void rejectsOtherActorOrClientSelectedResource() {
        VelocityCheckRequest request = VelocityCheckRequest.builder()
                .activityType(VelocityActivityType.REFERRAL_LINK_CREATE).actorId("1000").build();
        assertThrows(AccessDeniedException.class,
                () -> velocityController.checkVelocity(request, authentication, new MockHttpServletRequest()));
        request.setActorId("999");
        request.setResourceId("some-link");
        assertThrows(AccessDeniedException.class,
                () -> velocityController.checkVelocity(request, authentication, new MockHttpServletRequest()));
        verify(velocityService, never()).checkSelfVelocity(any());
    }

    @Test
    void rejectsMissingOrDisabledPrincipal() {
        VelocityCheckRequest request = VelocityCheckRequest.builder()
                .activityType(VelocityActivityType.REFERRAL_LINK_CREATE).build();
        assertThrows(AccessDeniedException.class,
                () -> velocityController.checkVelocity(request, null, new MockHttpServletRequest()));
        Authentication disabled = new UsernamePasswordAuthenticationToken(
                UserPrincipal.builder().id(999L).email("disabled@example.test").enabled(false).build(),
                null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
        assertThrows(AccessDeniedException.class,
                () -> velocityController.checkVelocity(request, disabled, new MockHttpServletRequest()));
        verify(velocityService, never()).checkSelfVelocity(any());
    }

    @Test
    void rejectsUnverifiedCompanyAndMismatchedTenantIdentity() {
        VelocityCheckRequest request = VelocityCheckRequest.builder()
                .activityType(VelocityActivityType.REFERRAL_LINK_CREATE).companyId(42L).build();
        assertThrows(AccessDeniedException.class,
                () -> velocityController.checkVelocity(request, authentication, new MockHttpServletRequest()));
        try {
            TenantContextHolder.setContext(TenantContextDescriptor.builder().tenantId(42L).userId(1000L).build());
            assertThrows(AccessDeniedException.class,
                    () -> velocityController.checkVelocity(request, authentication, new MockHttpServletRequest()));
            TenantContextHolder.setContext(TenantContextDescriptor.builder().tenantId(42L).userId(999L).build());
            when(networkResolver.resolveClientIp(any())).thenReturn("198.51.100.12");
            velocityController.checkVelocity(request, authentication, new MockHttpServletRequest());
            assertEquals(Long.valueOf(42L), request.getCompanyId());
        } finally {
            TenantContextHolder.clear();
        }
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

        mockMvc.perform(get("/api/v1/admin/referral-velocity/policies").principal(adminAuthentication))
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

        mockMvc.perform(get("/api/v1/admin/referral-velocity/metrics").principal(adminAuthentication))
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
                        .principal(adminAuthentication)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.active").value(false))
                .andExpect(jsonPath("$.data.releaseReason").value("Verified false positive"));
    }

    @Test
    void recruiterCannotReadAnotherCompanyOrPlatformMetrics() {
        Authentication recruiter = new UsernamePasswordAuthenticationToken(
                UserPrincipal.builder().id(999L).email("recruiter@example.test").role(Role.RECRUITER).enabled(true).build(),
                null, List.of(new SimpleGrantedAuthority("ROLE_RECRUITER")));
        try {
            TenantContextHolder.setContext(TenantContextDescriptor.builder().tenantId(42L).userId(999L).build());
            assertThrows(AccessDeniedException.class, () -> velocityController.getMetrics(43L, recruiter));
            velocityController.getMetrics(null, recruiter);
            verify(velocityService).getMetrics(42L);
            verify(velocityService, never()).getMetrics(43L);
            verify(velocityService, never()).getMetrics(null);
        } finally {
            TenantContextHolder.clear();
        }
    }

    @Test
    void rejectsUnboundedPagesAndUnapprovedSorts() {
        assertThrows(com.hyrrapp.common.exception.BadRequestException.class,
                () -> velocityController.getPolicies(null, null, 0, 101, "id,desc", adminAuthentication));
        assertThrows(com.hyrrapp.common.exception.BadRequestException.class,
                () -> velocityController.getPolicies(null, null, 0, 20, "policyName;drop,asc", adminAuthentication));
        verify(velocityService, never()).getPolicies(any(), any(), any());
    }
}

