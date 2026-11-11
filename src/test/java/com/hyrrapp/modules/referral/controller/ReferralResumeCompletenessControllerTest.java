package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.completeness.dto.CompletenessRemediationDto;
import com.hyrrapp.modules.referral.completeness.dto.EvaluateCompletenessRequest;
import com.hyrrapp.modules.referral.completeness.dto.ResumeCompletenessValidationDto;
import com.hyrrapp.modules.referral.completeness.dto.RuleValidationResultDto;
import com.hyrrapp.modules.referral.completeness.model.*;
import com.hyrrapp.modules.referral.completeness.service.ReferralResumeCompletenessService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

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
@DisplayName("Module 29: Referral Resume Completeness Controller Tests")
class ReferralResumeCompletenessControllerTest {

    @Mock
    private ReferralResumeCompletenessService completenessService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private UserPrincipal testPrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        testPrincipal = UserPrincipal.builder()
                .id(42L)
                .email("test@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER"), new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testPrincipal, null, testPrincipal.getAuthorities())
        );

        ReferralResumeCompletenessController controller = new ReferralResumeCompletenessController(completenessService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/referral/resume-completeness/evaluate returns 200 with validation result")
    void testEvaluateCompleteness() throws Exception {
        EvaluateCompletenessRequest request = EvaluateCompletenessRequest.builder()
                .candidateUserId(3L)
                .companyId(10L)
                .documentId(201L)
                .triggerSource(ValidationTriggerSource.SUBMISSION_PREFLIGHT)
                .build();

        ResumeCompletenessValidationDto dto = ResumeCompletenessValidationDto.builder()
                .validationReference("VAL-123456789012")
                .candidateUserId(3L)
                .completenessStatus(ResumeCompletenessStatus.COMPLETE)
                .eligibilityStatus(CompletenessEligibilityStatus.ELIGIBLE)
                .passedRulesCount(8)
                .blockingFailuresCount(0)
                .ruleResults(List.of(
                        RuleValidationResultDto.builder()
                                .ruleCode("RESUME_UPLOADED")
                                .outcome(CompletenessRuleOutcome.PASS)
                                .build()
                ))
                .evaluatedAt(LocalDateTime.now())
                .build();

        when(completenessService.evaluateCompleteness(any(EvaluateCompletenessRequest.class), any()))
                .thenReturn(dto);

        mockMvc.perform(post("/api/v1/referral/resume-completeness/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.validationReference").value("VAL-123456789012"))
                .andExpect(jsonPath("$.data.completenessStatus").value("COMPLETE"))
                .andExpect(jsonPath("$.data.eligibilityStatus").value("ELIGIBLE"));
    }

    @Test
    @DisplayName("POST /api/v1/referral/resume-completeness/submissions/{submissionId}/evaluate returns 200")
    void testEvaluateSubmissionCompleteness() throws Exception {
        ResumeCompletenessValidationDto dto = ResumeCompletenessValidationDto.builder()
                .validationReference("VAL-SUB-101")
                .referralSubmissionId(101L)
                .completenessStatus(ResumeCompletenessStatus.COMPLETE)
                .eligibilityStatus(CompletenessEligibilityStatus.ELIGIBLE)
                .evaluatedAt(LocalDateTime.now())
                .build();

        when(completenessService.evaluateSubmissionCompleteness(eq(101L), any(), any()))
                .thenReturn(dto);

        mockMvc.perform(post("/api/v1/referral/resume-completeness/submissions/101/evaluate?triggerSource=CANDIDATE_RECHECK"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.validationReference").value("VAL-SUB-101"))
                .andExpect(jsonPath("$.data.eligibilityStatus").value("ELIGIBLE"));
    }

    @Test
    @DisplayName("GET /api/v1/referral/resume-completeness/submissions/{submissionId}/current returns 200")
    void testGetCurrentValidation() throws Exception {
        ResumeCompletenessValidationDto dto = ResumeCompletenessValidationDto.builder()
                .validationReference("VAL-CURRENT-101")
                .referralSubmissionId(101L)
                .completenessStatus(ResumeCompletenessStatus.COMPLETE)
                .eligibilityStatus(CompletenessEligibilityStatus.ELIGIBLE)
                .isCurrent(true)
                .evaluatedAt(LocalDateTime.now())
                .build();

        when(completenessService.getCurrentValidation(eq(101L), any()))
                .thenReturn(dto);

        mockMvc.perform(get("/api/v1/referral/resume-completeness/submissions/101/current"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.validationReference").value("VAL-CURRENT-101"))
                .andExpect(jsonPath("$.data.isCurrent").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/referral/resume-completeness/submissions/{submissionId}/remediation returns 200")
    void testGetRemediationGuidance() throws Exception {
        CompletenessRemediationDto dto = CompletenessRemediationDto.builder()
                .referralSubmissionId(101L)
                .completenessStatus(ResumeCompletenessStatus.COMPLETE)
                .eligibilityStatus(CompletenessEligibilityStatus.ELIGIBLE)
                .canSubmitReferral(true)
                .summaryMessage("Resume meets all requirements")
                .build();

        when(completenessService.getRemediationGuidance(eq(101L), any()))
                .thenReturn(dto);

        mockMvc.perform(get("/api/v1/referral/resume-completeness/submissions/101/remediation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.canSubmitReferral").value(true))
                .andExpect(jsonPath("$.data.summaryMessage").value("Resume meets all requirements"));
    }

    @Test
    @DisplayName("GET /api/v1/referral/resume-completeness/validations/{reference} returns 200")
    void testGetValidationByReference() throws Exception {
        ResumeCompletenessValidationDto dto = ResumeCompletenessValidationDto.builder()
                .validationReference("VAL-REF-XYZ")
                .completenessStatus(ResumeCompletenessStatus.COMPLETE)
                .eligibilityStatus(CompletenessEligibilityStatus.ELIGIBLE)
                .build();

        when(completenessService.getValidationByReference(eq("VAL-REF-XYZ"), any()))
                .thenReturn(dto);

        mockMvc.perform(get("/api/v1/referral/resume-completeness/validations/VAL-REF-XYZ"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.validationReference").value("VAL-REF-XYZ"));
    }
}

