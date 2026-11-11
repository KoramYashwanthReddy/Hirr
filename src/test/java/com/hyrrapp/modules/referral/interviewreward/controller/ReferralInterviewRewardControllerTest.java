package com.hyrrapp.modules.referral.interviewreward.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.interviewreward.dto.*;
import com.hyrrapp.modules.referral.interviewreward.model.InterviewRewardEligibilityStatus;
import com.hyrrapp.modules.referral.interviewreward.model.InterviewRewardMilestone;
import com.hyrrapp.modules.referral.interviewreward.service.InterviewMicroRewardEligibilityService;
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
@DisplayName("Module 33: Referral Interview Reward Controllers Test Suite")
class ReferralInterviewRewardControllerTest {

    private MockMvc mockMvcUser;
    private MockMvc mockMvcAdmin;

    @Mock
    private InterviewMicroRewardEligibilityService eligibilityService;

    @InjectMocks
    private ReferralInterviewRewardController userController;

    @InjectMocks
    private ReferralInterviewRewardAdminController adminController;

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
                return parameter.getParameterType().equals(UserPrincipal.class);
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
                .setCustomArgumentResolvers(userPrincipalResolver)
                .build();

        mockMvcAdmin = MockMvcBuilders.standaloneSetup(adminController)
                .setCustomArgumentResolvers(userPrincipalResolver, new PageableHandlerMethodArgumentResolver())
                .build();
    }

    private InterviewRewardEligibilityDto createSampleDto(Long id, Long interviewId, InterviewRewardEligibilityStatus status) {
        return InterviewRewardEligibilityDto.builder()
                .id(id)
                .interviewId(interviewId)
                .referralSubmissionId(10L)
                .jobApplicationId(20L)
                .candidateUserId(100L)
                .jobId(200L)
                .companyId(1L)
                .status(status)
                .qualifyingMilestone(InterviewRewardMilestone.INTERVIEW_SCHEDULED)
                .rewardAmount(new BigDecimal("50.00"))
                .currency("USD")
                .decisionReason("Policy checks satisfied")
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/referral/interview-rewards/interview/{interviewId} returns eligibility record")
    void testGetEligibilityForInterview() throws Exception {
        InterviewRewardEligibilityDto dto = createSampleDto(1L, 101L, InterviewRewardEligibilityStatus.ELIGIBLE);
        when(eligibilityService.getEligibilityForInterview(eq(101L), any())).thenReturn(dto);

        mockMvcUser.perform(get("/api/v1/referral/interview-rewards/interview/101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.interviewId").value(101))
                .andExpect(jsonPath("$.data.status").value("ELIGIBLE"))
                .andExpect(jsonPath("$.data.rewardAmount").value(50.00));
    }

    @Test
    @DisplayName("GET /api/v1/referral/interview-rewards/application/{applicationId} returns list")
    void testGetEligibilitiesForApplication() throws Exception {
        InterviewRewardEligibilityDto dto = createSampleDto(1L, 101L, InterviewRewardEligibilityStatus.ELIGIBLE);
        when(eligibilityService.getEligibilitiesForApplication(eq(20L), any())).thenReturn(List.of(dto));

        mockMvcUser.perform(get("/api/v1/referral/interview-rewards/application/20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].jobApplicationId").value(20));
    }

    @Test
    @DisplayName("GET /api/v1/referral/interview-rewards/{eligibilityId} returns record by ID")
    void testGetEligibilityById() throws Exception {
        InterviewRewardEligibilityDto dto = createSampleDto(5L, 105L, InterviewRewardEligibilityStatus.ELIGIBLE);
        when(eligibilityService.getEligibilityById(eq(5L), any())).thenReturn(dto);

        mockMvcUser.perform(get("/api/v1/referral/interview-rewards/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(5))
                .andExpect(jsonPath("$.data.interviewId").value(105));
    }

    @Test
    @DisplayName("GET /api/v1/referral/interview-rewards/{eligibilityId}/explanation returns checklist")
    void testGetDecisionExplanation() throws Exception {
        InterviewRewardDecisionExplanationDto explanation = InterviewRewardDecisionExplanationDto.builder()
                .eligibilityId(5L)
                .interviewId(105L)
                .referralSubmissionId(10L)
                .status(InterviewRewardEligibilityStatus.ELIGIBLE)
                .milestone(InterviewRewardMilestone.INTERVIEW_SCHEDULED)
                .rewardAmount(new BigDecimal("50.00"))
                .currency("USD")
                .decisionReason("Cleared all checks")
                .checklist(List.of(
                        new InterviewRewardDecisionExplanationDto.ExplanationChecklistItem("Attribution Check", true, "Authoritative linkage found"),
                        new InterviewRewardDecisionExplanationDto.ExplanationChecklistItem("Self-Referral Check", true, "Clear")
                ))
                .build();

        when(eligibilityService.getDecisionExplanation(eq(5L), any())).thenReturn(explanation);

        mockMvcUser.perform(get("/api/v1/referral/interview-rewards/5/explanation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.eligibilityId").value(5))
                .andExpect(jsonPath("$.data.checklist[0].checkName").value("Attribution Check"))
                .andExpect(jsonPath("$.data.checklist[0].passed").value(true));
    }

    @Test
    @DisplayName("POST /api/v1/referral/interview-rewards/{eligibilityId}/re-evaluate triggers re-evaluation")
    void testReevaluateEligibility() throws Exception {
        InterviewRewardEligibilityDto updatedDto = createSampleDto(5L, 105L, InterviewRewardEligibilityStatus.ELIGIBLE);
        when(eligibilityService.reevaluateEligibility(eq(5L), any())).thenReturn(updatedDto);

        mockMvcUser.perform(post("/api/v1/referral/interview-rewards/5/re-evaluate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(5))
                .andExpect(jsonPath("$.data.status").value("ELIGIBLE"));
    }

    @Test
    @DisplayName("GET /api/v1/admin/referral/interview-rewards/pending-review returns paginated reviews")
    void testListPendingReview() throws Exception {
        InterviewRewardEligibilityDto pendingDto = createSampleDto(7L, 107L, InterviewRewardEligibilityStatus.REQUIRES_REVIEW);
        Page<InterviewRewardEligibilityDto> page = new PageImpl<>(List.of(pendingDto), PageRequest.of(0, 20), 1);

        when(eligibilityService.listPendingReview(any(), any(), any())).thenReturn(page);

        mockMvcAdmin.perform(get("/api/v1/admin/referral/interview-rewards/pending-review?page=0&size=20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].id").value(7))
                .andExpect(jsonPath("$.data.content[0].status").value("REQUIRES_REVIEW"));
    }

    @Test
    @DisplayName("POST /api/v1/admin/referral/interview-rewards/{eligibilityId}/resolve resolves review case")
    void testResolvePendingEligibility() throws Exception {
        InterviewRewardEligibilityDto resolvedDto = createSampleDto(7L, 107L, InterviewRewardEligibilityStatus.ELIGIBLE);
        ResolveInterviewRewardRequest request = ResolveInterviewRewardRequest.builder()
                .decision("APPROVE")
                .resolutionNotes("Approved after recruiter confirmation")
                .build();

        when(eligibilityService.resolvePendingEligibility(eq(7L), any(), any())).thenReturn(resolvedDto);

        mockMvcAdmin.perform(post("/api/v1/admin/referral/interview-rewards/7/resolve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(7))
                .andExpect(jsonPath("$.data.status").value("ELIGIBLE"));
    }
}
