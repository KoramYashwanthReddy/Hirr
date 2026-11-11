package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.service.ReferralIdentityRelationshipService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 20: Self-Referral Detection & Identity Validation Controller Tests")
class ReferralIdentityRelationshipControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @Mock
    private ReferralIdentityRelationshipService identityService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        ReferralIdentityRelationshipController controller = new ReferralIdentityRelationshipController(identityService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/referrals/{referralId}/identity-evaluations - Should trigger identity evaluation")
    void shouldEvaluateIdentityRelationship() throws Exception {
        ReferralIdentityEvaluationDto dto = ReferralIdentityEvaluationDto.builder()
                .id(1L)
                .evaluationReference("RIE-12345678")
                .referralId(50L)
                .companyId(10L)
                .referrerUserId(500L)
                .candidateUserId(600L)
                .primaryRelationship(IdentityRelationshipType.NO_SUPPORTED_MATCH)
                .isSelfReferral(false)
                .requiresHumanReview(false)
                .evaluationStatus(IdentityEvaluationStatus.COMPLETED)
                .evaluatedAt(LocalDateTime.now())
                .findings(Collections.emptyList())
                .build();

        when(identityService.evaluateIdentityRelationship(any(), any(), eq(50L), any()))
                .thenReturn(dto);

        EvaluateIdentityRequest request = EvaluateIdentityRequest.builder()
                .note("Audit evaluation")
                .refreshRiskAssessment(true)
                .build();

        mockMvc.perform(post("/api/v1/referrals/50/identity-evaluations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.evaluationReference").value("RIE-12345678"))
                .andExpect(jsonPath("$.data.primaryRelationship").value("NO_SUPPORTED_MATCH"))
                .andExpect(jsonPath("$.data.isSelfReferral").value(false));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/{referralId}/identity-evaluation - Should get latest evaluation")
    void shouldGetLatestEvaluation() throws Exception {
        ReferralIdentityEvaluationDto dto = ReferralIdentityEvaluationDto.builder()
                .id(2L)
                .evaluationReference("RIE-LATEST-1")
                .referralId(50L)
                .companyId(10L)
                .referrerUserId(500L)
                .candidateUserId(500L)
                .primaryRelationship(IdentityRelationshipType.SAME_VERIFIED_ACCOUNT)
                .isSelfReferral(true)
                .requiresHumanReview(true)
                .evaluationStatus(IdentityEvaluationStatus.COMPLETED)
                .evaluatedAt(LocalDateTime.now())
                .build();

        when(identityService.getLatestEvaluation(any(), any(), eq(50L)))
                .thenReturn(dto);

        mockMvc.perform(get("/api/v1/referrals/50/identity-evaluation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.evaluationReference").value("RIE-LATEST-1"))
                .andExpect(jsonPath("$.data.isSelfReferral").value(true))
                .andExpect(jsonPath("$.data.requiresHumanReview").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/{referralId}/identity-findings - Should get findings for referral")
    void shouldGetIdentityFindings() throws Exception {
        ReferralIdentityFindingDto finding = ReferralIdentityFindingDto.builder()
                .id(10L)
                .referralId(50L)
                .companyId(10L)
                .relationshipType(IdentityRelationshipType.SAME_VERIFIED_ACCOUNT)
                .detectionMethod(IdentityDetectionMethod.DIRECT_ACCOUNT_MATCH)
                .reasonCode("DIRECT_SELF_REFERRAL_ACCOUNT")
                .title("Direct Account Self-Referral")
                .explanation("Same user identifier")
                .verificationStatus(EvidenceVerificationStatus.VERIFIED)
                .matchConfidence(IdentityMatchConfidence.CONFIRMED)
                .detectedAt(LocalDateTime.now())
                .build();

        when(identityService.getIdentityFindings(any(), any(), eq(50L), any()))
                .thenReturn(new PageImpl<>(List.of(finding), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/v1/referrals/50/identity-findings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].reasonCode").value("DIRECT_SELF_REFERRAL_ACCOUNT"));
    }

    @Test
    @DisplayName("GET /api/v1/admin/referral-identity/findings - Should search administrative findings")
    void shouldSearchAdminFindings() throws Exception {
        ReferralIdentityFindingDto finding = ReferralIdentityFindingDto.builder()
                .id(11L)
                .referralId(51L)
                .companyId(10L)
                .relationshipType(IdentityRelationshipType.SAME_VERIFIED_EMAIL)
                .detectionMethod(IdentityDetectionMethod.VERIFIED_EMAIL_MATCH)
                .reasonCode("SHARED_VERIFIED_EMAIL")
                .title("Shared Verified Email")
                .explanation("Email collision")
                .verificationStatus(EvidenceVerificationStatus.VERIFIED)
                .matchConfidence(IdentityMatchConfidence.CONFIRMED)
                .detectedAt(LocalDateTime.now())
                .build();

        when(identityService.getAdminIdentityFindings(any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(finding), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/admin/referral-identity/findings")
                        .param("relationshipType", "SAME_VERIFIED_EMAIL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].relationshipType").value("SAME_VERIFIED_EMAIL"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/identity/summary - Should get company identity summary")
    void shouldGetCompanyIdentitySummary() throws Exception {
        ReferralIdentitySummaryDto summary = ReferralIdentitySummaryDto.builder()
                .companyId(10L)
                .totalEvaluations(100L)
                .selfReferralsDetected(5L)
                .reviewsRequired(12L)
                .cleanEvaluations(80L)
                .insufficientEvidenceCount(3L)
                .build();

        when(identityService.getCompanyIdentitySummary(any(), any()))
                .thenReturn(summary);

        mockMvc.perform(get("/api/v1/referrals/identity/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalEvaluations").value(100))
                .andExpect(jsonPath("$.data.selfReferralsDetected").value(5))
                .andExpect(jsonPath("$.data.reviewsRequired").value(12));
    }
}

