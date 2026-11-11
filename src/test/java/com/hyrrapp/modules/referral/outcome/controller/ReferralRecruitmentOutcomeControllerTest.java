package com.hyrrapp.modules.referral.outcome.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.outcome.dto.*;
import com.hyrrapp.modules.referral.outcome.model.*;
import com.hyrrapp.modules.referral.outcome.service.RecruitmentOutcomeManagementService;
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
@DisplayName("Module 35: Referral Recruitment Outcome Controllers Test Suite")
class ReferralRecruitmentOutcomeControllerTest {

    private MockMvc mockMvcUser;
    private MockMvc mockMvcAdmin;

    @Mock
    private RecruitmentOutcomeManagementService outcomeManagementService;

    @InjectMocks
    private ReferralRecruitmentOutcomeController userController;

    @InjectMocks
    private ReferralRecruitmentOutcomeAdminController adminController;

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
    @DisplayName("POST /api/v1/referral/outcomes/application/{applicationId}/reject: Rejects application")
    void rejectApplication_ReturnsOk() throws Exception {
        RecruitmentOutcomeDto dto = RecruitmentOutcomeDto.builder()
                .id(1L)
                .jobApplicationId(101L)
                .referralSubmissionId(10L)
                .targetEntityType(OutcomeTargetEntityType.APPLICATION)
                .outcomeCategory(OutcomeCategory.RECRUITER_REJECTED)
                .reasonCategory(OutcomeReasonCategory.SKILL_EXPERIENCE_MISALIGNMENT)
                .referralImpactStatus(ReferralPolicyImpact.TERMINATED)
                .verificationStatus(OutcomeVerificationStatus.VERIFIED)
                .build();

        when(outcomeManagementService.rejectApplication(eq(101L), any(), any())).thenReturn(dto);

        RejectApplicationOutcomeRequest request = RejectApplicationOutcomeRequest.builder()
                .reasonCategory(OutcomeReasonCategory.SKILL_EXPERIENCE_MISALIGNMENT)
                .rejectionReason("Insufficient experience in reactive systems")
                .build();

        mockMvcUser.perform(post("/api/v1/referral/outcomes/application/101/reject")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.outcomeCategory").value("RECRUITER_REJECTED"))
                .andExpect(jsonPath("$.data.referralImpactStatus").value("TERMINATED"));
    }

    @Test
    @DisplayName("POST /api/v1/referral/outcomes/application/{applicationId}/withdraw: Candidate withdraws application")
    void withdrawApplication_ReturnsOk() throws Exception {
        RecruitmentOutcomeDto dto = RecruitmentOutcomeDto.builder()
                .id(2L)
                .jobApplicationId(101L)
                .referralSubmissionId(10L)
                .targetEntityType(OutcomeTargetEntityType.APPLICATION)
                .outcomeCategory(OutcomeCategory.CANDIDATE_WITHDREW)
                .referralImpactStatus(ReferralPolicyImpact.TERMINATED)
                .build();

        when(outcomeManagementService.withdrawApplication(eq(101L), any(), any())).thenReturn(dto);

        WithdrawApplicationOutcomeRequest request = WithdrawApplicationOutcomeRequest.builder()
                .reasonCategory(OutcomeReasonCategory.ACCEPTED_ANOTHER_OFFER)
                .withdrawalReason("Accepted another position")
                .build();

        mockMvcUser.perform(post("/api/v1/referral/outcomes/application/101/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.outcomeCategory").value("CANDIDATE_WITHDREW"));
    }

    @Test
    @DisplayName("POST /api/v1/referral/outcomes/application/{applicationId}/interview/cancel: Cancels interview")
    void cancelInterview_ReturnsOk() throws Exception {
        RecruitmentOutcomeDto dto = RecruitmentOutcomeDto.builder()
                .id(3L)
                .jobApplicationId(101L)
                .targetEntityType(OutcomeTargetEntityType.INTERVIEW)
                .targetEntityId(50L)
                .outcomeCategory(OutcomeCategory.INTERVIEW_CANCELLED)
                .referralImpactStatus(ReferralPolicyImpact.PRESERVED)
                .build();

        when(outcomeManagementService.cancelInterview(eq(101L), any(), any())).thenReturn(dto);

        CancelInterviewOutcomeRequest request = CancelInterviewOutcomeRequest.builder()
                .interviewId(50L)
                .reasonCategory(OutcomeReasonCategory.POSITION_CLOSED_OR_CANCELLED)
                .cancellationReason("Interviewer conflict")
                .build();

        mockMvcUser.perform(post("/api/v1/referral/outcomes/application/101/interview/cancel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.referralImpactStatus").value("PRESERVED"));
    }

    @Test
    @DisplayName("POST /api/v1/referral/outcomes/application/{applicationId}/interview/no-show: Records interview no-show")
    void recordInterviewNoShow_ReturnsOk() throws Exception {
        RecruitmentOutcomeDto dto = RecruitmentOutcomeDto.builder()
                .id(4L)
                .jobApplicationId(101L)
                .targetEntityType(OutcomeTargetEntityType.INTERVIEW)
                .targetEntityId(50L)
                .outcomeCategory(OutcomeCategory.INTERVIEW_NO_SHOW)
                .referralImpactStatus(ReferralPolicyImpact.REQUIRES_REVIEW)
                .build();

        when(outcomeManagementService.recordInterviewNoShow(eq(101L), any(), any())).thenReturn(dto);

        RecordInterviewNoShowRequest request = RecordInterviewNoShowRequest.builder()
                .interviewId(50L)
                .notes("Candidate failed to attend scheduled call")
                .build();

        mockMvcUser.perform(post("/api/v1/referral/outcomes/application/101/interview/no-show")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.outcomeCategory").value("INTERVIEW_NO_SHOW"));
    }

    @Test
    @DisplayName("POST /api/v1/referral/outcomes/application/{applicationId}/offer/withdraw: Withdraws job offer")
    void withdrawOffer_ReturnsOk() throws Exception {
        RecruitmentOutcomeDto dto = RecruitmentOutcomeDto.builder()
                .id(5L)
                .jobApplicationId(101L)
                .targetEntityType(OutcomeTargetEntityType.OFFER)
                .targetEntityId(75L)
                .outcomeCategory(OutcomeCategory.OFFER_WITHDRAWN)
                .referralImpactStatus(ReferralPolicyImpact.REWARD_REVOKED)
                .build();

        when(outcomeManagementService.withdrawOffer(eq(101L), any(), any())).thenReturn(dto);

        WithdrawOfferOutcomeRequest request = WithdrawOfferOutcomeRequest.builder()
                .offerId(75L)
                .reasonCategory(OutcomeReasonCategory.FAILED_PRE_HIRE_VERIFICATION)
                .withdrawalReason("Failed pre-hire verification")
                .build();

        mockMvcUser.perform(post("/api/v1/referral/outcomes/application/101/offer/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.referralImpactStatus").value("REWARD_REVOKED"));
    }

    @Test
    @DisplayName("POST /api/v1/referral/outcomes/job/{jobId}/cancel: Cancels recruitment job")
    void cancelRecruitmentJob_ReturnsOk() throws Exception {
        List<RecruitmentOutcomeDto> dtoList = List.of(
                RecruitmentOutcomeDto.builder().id(10L).jobApplicationId(101L).outcomeCategory(OutcomeCategory.JOB_CANCELLED).build(),
                RecruitmentOutcomeDto.builder().id(11L).jobApplicationId(102L).outcomeCategory(OutcomeCategory.JOB_CANCELLED).build()
        );

        when(outcomeManagementService.cancelRecruitmentJob(eq(20L), any(), any())).thenReturn(dtoList);

        CancelRecruitmentJobRequest request = CancelRecruitmentJobRequest.builder()
                .jobId(20L)
                .cancellationReason("Headcount frozen for position")
                .build();

        mockMvcUser.perform(post("/api/v1/referral/outcomes/job/20/cancel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(2));
    }

    @Test
    @DisplayName("POST /api/v1/referral/outcomes/early-termination: Records early termination")
    void recordEarlyTermination_ReturnsOk() throws Exception {
        EarlyTerminationDto dto = EarlyTerminationDto.builder()
                .id(1L)
                .joiningConfirmationId(5L)
                .referralSubmissionId(10L)
                .jobApplicationId(101L)
                .terminationDate(LocalDate.now())
                .daysEmployed(45)
                .requiredRetentionDays(90)
                .retentionPeriodMet(false)
                .verificationStatus(OutcomeVerificationStatus.REQUIRES_REVIEW)
                .build();

        when(outcomeManagementService.recordEarlyTermination(any(), any())).thenReturn(dto);

        RecordEarlyTerminationRequest request = RecordEarlyTerminationRequest.builder()
                .joiningConfirmationId(5L)
                .terminationDate(LocalDate.now())
                .terminationReasonCategory("EARLY_RESIGNATION")
                .terminationDetails("Early resignation")
                .build();

        mockMvcUser.perform(post("/api/v1/referral/outcomes/early-termination")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.retentionPeriodMet").value(false))
                .andExpect(jsonPath("$.data.daysEmployed").value(45));
    }

    @Test
    @DisplayName("GET /api/v1/referral/outcomes/application/{applicationId}: Retrieves outcome records")
    void getOutcomesByApplicationId_ReturnsOk() throws Exception {
        List<RecruitmentOutcomeDto> dtoList = List.of(
                RecruitmentOutcomeDto.builder().id(1L).jobApplicationId(101L).outcomeCategory(OutcomeCategory.RECRUITER_REJECTED).build()
        );

        when(outcomeManagementService.getOutcomesByApplicationId(eq(101L), any())).thenReturn(dtoList);

        mockMvcUser.perform(get("/api/v1/referral/outcomes/application/101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    @DisplayName("GET /api/v1/referral/outcomes/{outcomeId}/explanation: Retrieves policy explanation")
    void getPolicyExplanation_ReturnsOk() throws Exception {
        ReferralOutcomePolicyExplanationDto dto = ReferralOutcomePolicyExplanationDto.builder()
                .outcomeId(1L)
                .outcomeCategory(OutcomeCategory.RECRUITER_REJECTED)
                .policyImpact(ReferralPolicyImpact.TERMINATED)
                .rationale("Application rejected by recruiter.")
                .checklist(List.of(
                        ReferralOutcomePolicyExplanationDto.OutcomeImpactChecklistItem.builder()
                                .policyRule("Application Linked")
                                .evaluated(true)
                                .build()
                ))
                .build();

        when(outcomeManagementService.getPolicyExplanation(eq(1L), any())).thenReturn(dto);

        mockMvcUser.perform(get("/api/v1/referral/outcomes/1/explanation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.outcomeId").value(1))
                .andExpect(jsonPath("$.data.checklist.length()").value(1));
    }

    @Test
    @DisplayName("GET /api/v1/admin/referral/outcomes/early-termination/pending-review: Retrieves pending reviews")
    void listPendingEarlyTerminations_ReturnsOk() throws Exception {
        Page<EarlyTerminationDto> page = new PageImpl<>(List.of(
                EarlyTerminationDto.builder().id(1L).daysEmployed(30).retentionPeriodMet(false).verificationStatus(OutcomeVerificationStatus.REQUIRES_REVIEW).build()
        ), PageRequest.of(0, 20), 1);

        when(outcomeManagementService.listPendingEarlyTerminations(any(), any(), any())).thenReturn(page);

        mockMvcAdmin.perform(get("/api/v1/admin/referral/outcomes/early-termination/pending-review"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content.length()").value(1));
    }

    @Test
    @DisplayName("POST /api/v1/admin/referral/outcomes/early-termination/{id}/resolve: Resolves review")
    void resolveEarlyTermination_ReturnsOk() throws Exception {
        EarlyTerminationDto dto = EarlyTerminationDto.builder()
                .id(1L)
                .verificationStatus(OutcomeVerificationStatus.RESOLVED)
                .reviewedAt(LocalDateTime.now())
                .build();

        when(outcomeManagementService.resolveEarlyTermination(eq(1L), any(), any())).thenReturn(dto);

        ResolveEarlyTerminationRequest request = ResolveEarlyTerminationRequest.builder()
                .decision(OutcomeVerificationStatus.RESOLVED)
                .reviewNotes("Admin approved retention waiver")
                .build();

        mockMvcAdmin.perform(post("/api/v1/admin/referral/outcomes/early-termination/1/resolve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.verificationStatus").value("RESOLVED"));
    }
}

