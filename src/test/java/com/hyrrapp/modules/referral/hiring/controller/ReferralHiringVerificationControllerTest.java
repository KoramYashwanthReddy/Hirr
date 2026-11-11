package com.hyrrapp.modules.referral.hiring.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.hiring.dto.*;
import com.hyrrapp.modules.referral.hiring.model.*;
import com.hyrrapp.modules.referral.hiring.service.HiringOutcomeVerificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 34: Referral Hiring & Joining Controllers Test Suite")
class ReferralHiringVerificationControllerTest {

    private MockMvc mockMvcUser;
    private MockMvc mockMvcAdmin;

    @Mock
    private HiringOutcomeVerificationService hiringVerificationService;

    @InjectMocks
    private ReferralHiringVerificationController userController;

    @InjectMocks
    private ReferralHiringVerificationAdminController adminController;

    private ObjectMapper objectMapper;
    private UserPrincipal testPrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        testPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@tenant.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        HandlerMethodArgumentResolver userPrincipalResolver = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.getParameterType().isAssignableFrom(UserPrincipal.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter,
                                          ModelAndViewContainer mavContainer,
                                          NativeWebRequest webRequest,
                                          WebDataBinderFactory binderFactory) {
                return testPrincipal;
            }
        };

        mockMvcUser = MockMvcBuilders.standaloneSetup(userController)
                .setCustomArgumentResolvers(userPrincipalResolver, new PageableHandlerMethodArgumentResolver())
                .build();

        mockMvcAdmin = MockMvcBuilders.standaloneSetup(adminController)
                .setCustomArgumentResolvers(userPrincipalResolver, new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/referral/hiring/application/{applicationId}/verify verifies hiring outcome")
    void verifyHiringOutcome_ReturnsOk() throws Exception {
        HiringVerificationDto dto = HiringVerificationDto.builder()
                .id(10L)
                .jobApplicationId(101L)
                .offerId(55L)
                .status(HiringVerificationStatus.VERIFIED)
                .verifiedAt(LocalDateTime.now())
                .build();

        when(hiringVerificationService.verifyHiringOutcome(eq(101L), any(), any())).thenReturn(dto);

        VerifyHiringRequest request = VerifyHiringRequest.builder()
                .offerId(55L)
                .evidenceType("OFFER_LETTER_ACCEPTED")
                .build();

        mockMvcUser.perform(post("/api/v1/referral/hiring/application/101/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("VERIFIED"))
                .andExpect(jsonPath("$.data.offerId").value(55));
    }

    @Test
    @DisplayName("POST /api/v1/referral/hiring/application/{applicationId}/confirm-joining confirms Day 1 joining")
    void confirmJoining_ReturnsOk() throws Exception {
        JoiningConfirmationDto dto = JoiningConfirmationDto.builder()
                .id(20L)
                .jobApplicationId(101L)
                .actualJoiningDate(LocalDate.now())
                .status(JoiningConfirmationStatus.CONFIRMED)
                .build();

        when(hiringVerificationService.confirmJoining(eq(101L), any(), any())).thenReturn(dto);

        ConfirmJoiningRequest request = ConfirmJoiningRequest.builder()
                .actualJoiningDate(LocalDate.now())
                .confirmationSource(ConfirmationSource.RECRUITER_CONFIRMED)
                .build();

        mockMvcUser.perform(post("/api/v1/referral/hiring/application/101/confirm-joining")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));
    }

    @Test
    @DisplayName("POST /api/v1/referral/hiring/joining/{confirmationId}/revoke revokes joining confirmation")
    void revokeJoiningConfirmation_ReturnsOk() throws Exception {
        JoiningConfirmationDto dto = JoiningConfirmationDto.builder()
                .id(20L)
                .status(JoiningConfirmationStatus.REVOKED)
                .revocationReason("Candidate reneged")
                .build();

        when(hiringVerificationService.revokeJoiningConfirmation(eq(20L), any(), any())).thenReturn(dto);

        RevokeJoiningRequest request = RevokeJoiningRequest.builder()
                .revocationReason("Candidate reneged")
                .build();

        mockMvcUser.perform(post("/api/v1/referral/hiring/joining/20/revoke")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("REVOKED"));
    }

    @Test
    @DisplayName("GET /api/v1/referral/hiring/application/{applicationId}/verification returns verification record")
    void getVerificationByApplication_ReturnsOk() throws Exception {
        HiringVerificationDto dto = HiringVerificationDto.builder()
                .id(10L)
                .jobApplicationId(101L)
                .status(HiringVerificationStatus.VERIFIED)
                .build();

        when(hiringVerificationService.getVerificationByApplicationId(eq(101L), any())).thenReturn(dto);

        mockMvcUser.perform(get("/api/v1/referral/hiring/application/101/verification"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(10));
    }

    @Test
    @DisplayName("GET /api/v1/referral/hiring/application/{applicationId}/rewards returns rewards")
    void getRewardsByApplication_ReturnsOk() throws Exception {
        HiringRewardEligibilityDto reward = HiringRewardEligibilityDto.builder()
                .id(30L)
                .qualifyingMilestone(HiringRewardMilestone.OFFER_ACCEPTED)
                .status(HiringRewardEligibilityStatus.ELIGIBLE)
                .rewardAmount(new BigDecimal("250.00"))
                .build();

        when(hiringVerificationService.getRewardEligibilitiesByApplicationId(eq(101L), any())).thenReturn(List.of(reward));

        mockMvcUser.perform(get("/api/v1/referral/hiring/application/101/rewards"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].qualifyingMilestone").value("OFFER_ACCEPTED"));
    }

    @Test
    @DisplayName("GET /api/v1/referral/hiring/reward/{eligibilityId}/explanation returns audit explanation")
    void getDecisionExplanation_ReturnsOk() throws Exception {
        HiringDecisionExplanationDto explanation = HiringDecisionExplanationDto.builder()
                .eligibilityId(30L)
                .milestone(HiringRewardMilestone.OFFER_ACCEPTED)
                .status(HiringRewardEligibilityStatus.ELIGIBLE)
                .checklist(List.of(
                        ExplanationChecklistItem.builder()
                                .criterion("Authoritative Linkage")
                                .passed(true)
                                .details("Linked")
                                .build()
                ))
                .build();

        when(hiringVerificationService.getHiringDecisionExplanation(eq(30L), any())).thenReturn(explanation);

        mockMvcUser.perform(get("/api/v1/referral/hiring/reward/30/explanation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.checklist[0].criterion").value("Authoritative Linkage"));
    }

    @Test
    @DisplayName("GET /api/v1/admin/referral/hiring/pending-review returns paginated reviews")
    void getPendingReviewEligibilities_ReturnsOk() throws Exception {
        HiringRewardEligibilityDto item = HiringRewardEligibilityDto.builder()
                .id(40L)
                .status(HiringRewardEligibilityStatus.REQUIRES_REVIEW)
                .build();
        Page<HiringRewardEligibilityDto> page = new PageImpl<>(List.of(item), PageRequest.of(0, 10), 1);

        when(hiringVerificationService.getPendingRewardEligibilities(any(), any(), any())).thenReturn(page);

        mockMvcAdmin.perform(get("/api/v1/admin/referral/hiring/pending-review"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].id").value(40));
    }

    @Test
    @DisplayName("POST /api/v1/admin/referral/hiring/reward/{eligibilityId}/resolve resolves pending review")
    void resolvePendingReward_ReturnsOk() throws Exception {
        HiringRewardEligibilityDto resolved = HiringRewardEligibilityDto.builder()
                .id(40L)
                .status(HiringRewardEligibilityStatus.ELIGIBLE)
                .build();

        when(hiringVerificationService.resolvePendingRewardEligibility(eq(40L), any(), any())).thenReturn(resolved);

        ResolveHiringRewardRequest request = ResolveHiringRewardRequest.builder()
                .decision(HiringRewardEligibilityStatus.ELIGIBLE)
                .resolutionNotes("Manually cleared")
                .build();

        mockMvcAdmin.perform(post("/api/v1/admin/referral/hiring/reward/40/resolve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("ELIGIBLE"));
    }
}

