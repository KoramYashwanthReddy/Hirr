package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.CampaignApprovalDecision;
import com.hyrrapp.modules.referral.model.PolicyEvaluationOutcome;
import com.hyrrapp.modules.referral.model.PolicyVersionStatus;
import com.hyrrapp.modules.referral.service.ReferralEligibilityPolicyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 18: Referral Campaign Approval & Eligibility Policy Controller Tests")
class ReferralEligibilityPolicyControllerTest {

    @Mock
    private ReferralEligibilityPolicyService policyService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        ReferralEligibilityPolicyController controller = new ReferralEligibilityPolicyController(policyService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/referrals/campaigns/{campaignId}/submit-approval - Should submit campaign for approval")
    void shouldSubmitCampaignForApproval() throws Exception {
        CampaignApprovalDto dto = CampaignApprovalDto.builder()
                .id(1L)
                .campaignId(50L)
                .decision(CampaignApprovalDecision.SUBMITTED)
                .submittedByUserId(100L)
                .createdAt(LocalDateTime.now())
                .build();

        when(policyService.submitCampaignForApproval(any(), any(), eq(50L), any()))
                .thenReturn(dto);

        SubmitCampaignForApprovalRequest request = SubmitCampaignForApprovalRequest.builder()
                .submissionNotes("Campaign ready for review")
                .build();

        mockMvc.perform(post("/api/v1/referrals/campaigns/50/submit-approval")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.decision").value("SUBMITTED"));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/campaigns/{campaignId}/approve - Should approve campaign")
    void shouldApproveCampaign() throws Exception {
        CampaignApprovalDto dto = CampaignApprovalDto.builder()
                .id(2L)
                .campaignId(50L)
                .decision(CampaignApprovalDecision.APPROVED)
                .decidedByUserId(200L)
                .decidedAt(LocalDateTime.now())
                .decisionNotes("Approved")
                .build();

        when(policyService.approveCampaign(any(), any(), eq(50L), any()))
                .thenReturn(dto);

        ApproveCampaignRequest request = ApproveCampaignRequest.builder()
                .approvalNotes("Approved")
                .build();

        mockMvc.perform(post("/api/v1/referrals/campaigns/50/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.decision").value("APPROVED"));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/campaigns/{campaignId}/reject - Should reject campaign")
    void shouldRejectCampaign() throws Exception {
        CampaignApprovalDto dto = CampaignApprovalDto.builder()
                .id(3L)
                .campaignId(50L)
                .decision(CampaignApprovalDecision.REJECTED)
                .decidedByUserId(200L)
                .rejectionReasonCode("BUDGET_CAP_EXCEEDED")
                .decisionNotes("Budget exceeds allowed cap")
                .build();

        when(policyService.rejectCampaign(any(), any(), eq(50L), any()))
                .thenReturn(dto);

        RejectCampaignRequest request = RejectCampaignRequest.builder()
                .rejectionReasonCode("BUDGET_CAP_EXCEEDED")
                .rejectionNotes("Budget exceeds allowed cap")
                .build();

        mockMvc.perform(post("/api/v1/referrals/campaigns/50/reject")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.decision").value("REJECTED"))
                .andExpect(jsonPath("$.data.rejectionReasonCode").value("BUDGET_CAP_EXCEEDED"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/campaigns/{campaignId}/evaluate-policy - Should evaluate campaign policy eligibility")
    void shouldEvaluateCampaignPolicy() throws Exception {
        PolicyEvaluationResultDto dto = PolicyEvaluationResultDto.builder()
                .campaignId(50L)
                .campaignCode("CAMP-JAVA")
                .policyCode("POL-GLOBAL")
                .policyVersionNumber(1)
                .outcome(PolicyEvaluationOutcome.ELIGIBLE)
                .eligible(true)
                .checkedAt(LocalDateTime.now())
                .checks(List.of(
                        PolicyCheckItemDto.builder().ruleCode("POLICY_APPROVAL_STATUS").passed(true).build()
                ))
                .build();

        when(policyService.evaluateCampaignEligibility(any(), any(), eq(50L)))
                .thenReturn(dto);

        mockMvc.perform(get("/api/v1/referrals/campaigns/50/evaluate-policy"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.eligible").value(true))
                .andExpect(jsonPath("$.data.outcome").value("ELIGIBLE"));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/policies - Should create draft policy version")
    void shouldCreatePolicyVersion() throws Exception {
        ReferralPolicyVersionDto dto = ReferralPolicyVersionDto.builder()
                .id(10L)
                .policyCode("POL-ENG")
                .policyName("Engineering Policy")
                .versionNumber(1)
                .status(PolicyVersionStatus.DRAFT)
                .build();

        when(policyService.createPolicyVersion(any(), any(), any()))
                .thenReturn(dto);

        CreatePolicyVersionRequest request = CreatePolicyVersionRequest.builder()
                .policyCode("POL-ENG")
                .policyName("Engineering Policy")
                .coolingOffPeriodDays(180)
                .attributionWindowDays(90)
                .probationPeriodDays(90)
                .build();

        mockMvc.perform(post("/api/v1/referrals/policies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.policyCode").value("POL-ENG"))
                .andExpect(jsonPath("$.data.status").value("DRAFT"));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/policies/{policyId}/publish - Should publish policy version")
    void shouldPublishPolicyVersion() throws Exception {
        ReferralPolicyVersionDto dto = ReferralPolicyVersionDto.builder()
                .id(10L)
                .policyCode("POL-ENG")
                .versionNumber(1)
                .status(PolicyVersionStatus.PUBLISHED)
                .policyChecksum("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .build();

        when(policyService.publishPolicyVersion(any(), any(), eq(10L)))
                .thenReturn(dto);

        mockMvc.perform(post("/api/v1/referrals/policies/10/publish"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.data.policyChecksum").isString());
    }

    @Test
    @DisplayName("GET /api/v1/referrals/policies/{policyId}/impact - Should analyze revalidation impact")
    void shouldAnalyzePolicyImpact() throws Exception {
        PolicyRevalidationImpactDto dto = PolicyRevalidationImpactDto.builder()
                .policyVersionId(10L)
                .policyCode("POL-ENG")
                .versionNumber(1)
                .totalBoundCampaigns(5)
                .activeBoundCampaigns(3)
                .scheduledBoundCampaigns(1)
                .pendingApprovalCampaigns(1)
                .summary("Policy version POL-ENG.v1 is bound to 5 campaign(s).")
                .build();

        when(policyService.analyzePolicyImpact(any(), any(), eq(10L)))
                .thenReturn(dto);

        mockMvc.perform(get("/api/v1/referrals/policies/10/impact"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalBoundCampaigns").value(5))
                .andExpect(jsonPath("$.data.activeBoundCampaigns").value(3));
    }
}

