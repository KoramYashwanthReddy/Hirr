package com.hyrrapp.modules.referral.consent.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.consent.dto.*;
import com.hyrrapp.modules.referral.consent.model.EvidenceCategory;
import com.hyrrapp.modules.referral.consent.model.EvidenceVerificationStatus;
import com.hyrrapp.modules.referral.consent.service.EmploymentVerificationEvidenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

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
class ReferralVerificationEvidenceControllerTest {

    private MockMvc mockMvc;

    @Mock
    private EmploymentVerificationEvidenceService evidenceService;

    @InjectMocks
    private ReferralVerificationEvidenceController evidenceController;

    private ObjectMapper objectMapper;
    private UserPrincipal recruiterPrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        recruiterPrincipal = UserPrincipal.builder()
                .id(10L)
                .email("recruiter@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();

        HandlerMethodArgumentResolver authPrincipalResolver = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.getParameterType().isAssignableFrom(UserPrincipal.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter,
                                          ModelAndViewContainer mavContainer,
                                          NativeWebRequest webRequest,
                                          WebDataBinderFactory binderFactory) {
                return recruiterPrincipal;
            }
        };

        mockMvc = MockMvcBuilders.standaloneSetup(evidenceController)
                .setCustomArgumentResolvers(authPrincipalResolver)
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/referral/evidence/submit returns 200 with submitted evidence")
    void submitEvidence_endpoint() throws Exception {
        SubmitEvidenceRequest request = SubmitEvidenceRequest.builder()
                .jobApplicationId(101L)
                .evidenceCategory(EvidenceCategory.OFFER_LETTER)
                .fileName("offer.pdf")
                .contentType("application/pdf")
                .fileSizeBytes(1024L)
                .documentReference("vault://evidence/101.pdf")
                .build();

        VerificationEvidenceDto dto = VerificationEvidenceDto.builder()
                .id(25L)
                .jobApplicationId(101L)
                .evidenceCategory(EvidenceCategory.OFFER_LETTER)
                .fileName("offer.pdf")
                .verificationStatus(EvidenceVerificationStatus.PENDING_REVIEW)
                .createdAt(LocalDateTime.now())
                .build();

        when(evidenceService.submitEvidence(any(), eq(recruiterPrincipal))).thenReturn(dto);

        mockMvc.perform(post("/api/v1/referral/evidence/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(25))
                .andExpect(jsonPath("$.data.verificationStatus").value("PENDING_REVIEW"));
    }

    @Test
    @DisplayName("POST /api/v1/referral/evidence/{id}/review returns 200 with review decision")
    void reviewEvidence_endpoint() throws Exception {
        ReviewEvidenceRequest request = ReviewEvidenceRequest.builder()
                .decision(EvidenceVerificationStatus.ACCEPTED)
                .reviewNotes("Approved")
                .build();

        VerificationEvidenceDto dto = VerificationEvidenceDto.builder()
                .id(25L)
                .jobApplicationId(101L)
                .verificationStatus(EvidenceVerificationStatus.ACCEPTED)
                .reviewDecisionNotes("Approved")
                .build();

        when(evidenceService.reviewEvidence(eq(25L), any(), eq(recruiterPrincipal))).thenReturn(dto);

        mockMvc.perform(post("/api/v1/referral/evidence/25/review")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verificationStatus").value("ACCEPTED"))
                .andExpect(jsonPath("$.data.reviewDecisionNotes").value("Approved"));
    }

    @Test
    @DisplayName("GET /api/v1/referral/evidence/application/{appId}/compliance-summary returns 200")
    void getComplianceSummary_endpoint() throws Exception {
        ConsentVerificationComplianceSummaryDto summary = ConsentVerificationComplianceSummaryDto.builder()
                .jobApplicationId(101L)
                .consentCompliant(true)
                .disclosureCompliant(true)
                .evidenceCompliant(true)
                .overallCompliant(true)
                .complianceIssues(List.of())
                .build();

        when(evidenceService.getComplianceSummary(101L, recruiterPrincipal)).thenReturn(summary);

        mockMvc.perform(get("/api/v1/referral/evidence/application/101/compliance-summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overallCompliant").value(true))
                .andExpect(jsonPath("$.data.consentCompliant").value(true));
    }
}

