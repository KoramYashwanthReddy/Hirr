package com.hyrrapp.modules.referral.testing.module100;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.EvaluateReferralAwardEligibilityRequest;
import com.hyrrapp.modules.referral.credits.dto.IssueCreditAwardWorkflowRequest;
import com.hyrrapp.modules.referral.credits.dto.ReferralAwardEligibilityResultDto;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditRewardPolicyEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditAwardEligibilityStatus;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditDomainAuditLogRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditRewardPolicyRepository;
import com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository;
import com.hyrrapp.modules.referral.credits.service.HirrCreditLedgerService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditWalletService;
import com.hyrrapp.modules.referral.credits.service.impl.ReferralCreditAwardIssuanceServiceImpl;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.fraud.exception.ReferralFraudRiskException;
import com.hyrrapp.modules.referral.fraud.risk.ReferralFraudRiskEvaluationService;
import com.hyrrapp.modules.referral.fraud.risk.ReferralRiskAssessmentResult;
import com.hyrrapp.modules.referral.fraud.risk.RiskRecommendation;
import com.hyrrapp.modules.referral.fraud.risk.RiskTier;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.ReferralEligibilityStatus;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * Module 100: Pre-Issuance Integration Test between Fraud Risk Evaluation and Credit Award Issuance.
 */
@ExtendWith(MockitoExtension.class)
@org.mockito.junit.jupiter.MockitoSettings(strictness = org.mockito.quality.Strictness.LENIENT)
@DisplayName("Module 100: Pre-Issuance Fraud Protection Integration Test")
class ReferralFraudPreIssuanceIntegrationTest {

    @Mock
    private ReferralSubmissionRepository referralSubmissionRepository;

    @Mock
    private ReferralCampaignRepository referralCampaignRepository;

    @Mock
    private HirrCreditRewardPolicyRepository rewardPolicyRepository;

    @Mock
    private ReferralCreditAwardRecordRepository creditAwardRepository;

    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;

    @Mock
    private HirrCreditWalletService walletService;

    @Mock
    private HirrCreditLedgerService ledgerService;

    @Mock
    private HirrCreditDomainAuditLogRepository auditLogRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private ReferralFraudRiskEvaluationService fraudRiskEvaluationService;

    @Mock
    private ObjectProvider<com.hyrrapp.modules.referral.superadmin.killswitch.service.ReferralEmergencyControlService> emergencyControlServiceProvider;

    @Mock
    private ObjectProvider<ReferralFraudRiskEvaluationService> fraudRiskEvaluationServiceProvider;

    private ReferralCreditAwardIssuanceServiceImpl awardIssuanceService;
    private Authentication companyAdminAuth;

    @BeforeEach
    void setUp() {
        lenient().when(fraudRiskEvaluationServiceProvider.getIfAvailable()).thenReturn(fraudRiskEvaluationService);

        awardIssuanceService = new ReferralCreditAwardIssuanceServiceImpl(
                referralSubmissionRepository,
                referralCampaignRepository,
                rewardPolicyRepository,
                creditAwardRepository,
                accountPositionRepository,
                walletService,
                ledgerService,
                auditLogRepository,
                companyMemberRepository,
                emergencyControlServiceProvider,
                fraudRiskEvaluationServiceProvider
        );

        UserPrincipal principal = UserPrincipal.builder()
                .id(999L)
                .email("companyadmin@example.com")
                .role(Role.COMPANY_ADMIN)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN")))
                .build();

        companyAdminAuth = new UsernamePasswordAuthenticationToken(
                principal, "N/A", principal.getAuthorities()
        );

        CompanyMember member = new CompanyMember();
        member.setUserId(999L);
        member.setCompanyId(10L);
        member.setRole(CompanyRole.COMPANY_ADMIN);
        lenient().when(companyMemberRepository.findByCompanyIdAndUserId(10L, 999L)).thenReturn(Optional.of(member));
    }

    @Test
    @DisplayName("Pre-Issuance 1: Low-risk referral qualifies for credit award without requiring fraud approval")
    void testLowRiskReferralQualifiesCleanly() {
        Long refId = 1001L;
        ReferralSubmissionEntity submission = createBaseSubmission(refId, 10L, 20L, 500L, 600L);
        ReferralCampaignEntity campaign = createActiveCampaign(20L, 10L);

        when(referralSubmissionRepository.findById(refId)).thenReturn(Optional.of(submission));
        when(referralCampaignRepository.findById(20L)).thenReturn(Optional.of(campaign));
        when(creditAwardRepository.findByReferralSubmissionIdAndQualifyingMilestoneAndSourceEligibilityType(any(), any(), any()))
                .thenReturn(Optional.empty());

        // Low risk evaluation result
        when(fraudRiskEvaluationService.evaluateReferralRisk(submission)).thenReturn(
                ReferralRiskAssessmentResult.builder()
                        .referralId(refId)
                        .totalRiskScore(10)
                        .riskTier(RiskTier.LOW)
                        .recommendation(RiskRecommendation.APPROVE)
                        .summaryRationale("Low risk referral.")
                        .build()
        );

        EvaluateReferralAwardEligibilityRequest req = EvaluateReferralAwardEligibilityRequest.builder()
                .referralSubmissionId(refId)
                .qualifyingMilestone(RewardMilestone.INTERVIEW_COMPLETED)
                .build();

        ReferralAwardEligibilityResultDto result = awardIssuanceService.evaluateEligibility(req, companyAdminAuth);

        assertThat(result.isEligible()).isTrue();
        assertThat(result.isRequiresApproval()).isFalse();
        assertThat(result.getEligibilityStatus()).isEqualTo(CreditAwardEligibilityStatus.ELIGIBLE);
        assertThat(result.getDecisionCode()).isEqualTo("ELIGIBLE_FOR_ISSUANCE");
    }

    @Test
    @DisplayName("Pre-Issuance 2: Elevated risk referral (FLAG_FOR_REVIEW) forces requiresApproval=true")
    void testElevatedRiskForcesApprovalRequirement() {
        Long refId = 1002L;
        ReferralSubmissionEntity submission = createBaseSubmission(refId, 10L, 20L, 500L, 600L);
        ReferralCampaignEntity campaign = createActiveCampaign(20L, 10L);

        when(referralSubmissionRepository.findById(refId)).thenReturn(Optional.of(submission));
        when(referralCampaignRepository.findById(20L)).thenReturn(Optional.of(campaign));

        // Elevated risk (MEDIUM)
        when(fraudRiskEvaluationService.evaluateReferralRisk(submission)).thenReturn(
                ReferralRiskAssessmentResult.builder()
                        .referralId(refId)
                        .totalRiskScore(45)
                        .riskTier(RiskTier.MEDIUM)
                        .recommendation(RiskRecommendation.FLAG_FOR_REVIEW)
                        .summaryRationale("Velocity burst detected.")
                        .build()
        );

        EvaluateReferralAwardEligibilityRequest req = EvaluateReferralAwardEligibilityRequest.builder()
                .referralSubmissionId(refId)
                .qualifyingMilestone(RewardMilestone.INTERVIEW_COMPLETED)
                .build();

        ReferralAwardEligibilityResultDto result = awardIssuanceService.evaluateEligibility(req, companyAdminAuth);

        assertThat(result.isEligible()).isTrue();
        assertThat(result.isRequiresApproval())
                .as("Elevated fraud risk MUST force requiresApproval to true to prevent auto-issuance")
                .isTrue();
        assertThat(result.getEligibilityStatus()).isEqualTo(CreditAwardEligibilityStatus.PENDING_APPROVAL);
    }

    @Test
    @DisplayName("Pre-Issuance 3: Critical fraud risk referral is rejected with ERR_FRAUD_RISK_DISQUALIFIED")
    void testCriticalRiskReferralIsRejected() {
        Long refId = 1003L;
        ReferralSubmissionEntity submission = createBaseSubmission(refId, 10L, 20L, 500L, 600L);
        ReferralCampaignEntity campaign = createActiveCampaign(20L, 10L);

        when(referralSubmissionRepository.findById(refId)).thenReturn(Optional.of(submission));
        when(referralCampaignRepository.findById(20L)).thenReturn(Optional.of(campaign));

        // Critical risk (CRITICAL - circular ring or multi-rule violation)
        when(fraudRiskEvaluationService.evaluateReferralRisk(submission)).thenReturn(
                ReferralRiskAssessmentResult.builder()
                        .referralId(refId)
                        .totalRiskScore(95)
                        .riskTier(RiskTier.CRITICAL)
                        .recommendation(RiskRecommendation.REJECT_DISQUALIFIED)
                        .summaryRationale("Circular referral ring violation.")
                        .build()
        );

        EvaluateReferralAwardEligibilityRequest req = EvaluateReferralAwardEligibilityRequest.builder()
                .referralSubmissionId(refId)
                .qualifyingMilestone(RewardMilestone.INTERVIEW_COMPLETED)
                .build();

        ReferralAwardEligibilityResultDto result = awardIssuanceService.evaluateEligibility(req, companyAdminAuth);

        assertThat(result.isEligible()).isFalse();
        assertThat(result.getEligibilityStatus()).isEqualTo(CreditAwardEligibilityStatus.REJECTED);
        assertThat(result.getRuleViolations()).anyMatch(v -> v.contains("ERR_FRAUD_RISK_DISQUALIFIED"));
    }

    @Test
    @DisplayName("Pre-Issuance 4: Direct call to issueCreditAward for blocked referral throws ReferralFraudRiskException")
    void testDirectIssuanceCallThrowsWhenFraudBlocked() {
        Long refId = 1004L;
        ReferralSubmissionEntity submission = createBaseSubmission(refId, 10L, 20L, 500L, 600L);

        when(referralSubmissionRepository.findById(refId)).thenReturn(Optional.of(submission));
        when(fraudRiskEvaluationService.isIssuanceBlocked(refId)).thenReturn(true);

        IssueCreditAwardWorkflowRequest req = IssueCreditAwardWorkflowRequest.builder()
                .referralSubmissionId(refId)
                .qualifyingMilestone(RewardMilestone.INTERVIEW_COMPLETED)
                .idempotencyKey("IDEM-FRAUD-BLOCKED-001")
                .build();

        assertThatThrownBy(() -> awardIssuanceService.issueCreditAward(req, companyAdminAuth))
                .isInstanceOf(ReferralFraudRiskException.class)
                .hasMessageContaining("under active fraud investigation or flagged as high risk");
    }

    private ReferralSubmissionEntity createBaseSubmission(Long id, Long companyId, Long campaignId, Long referrerId, Long candidateId) {
        return ReferralSubmissionEntity.builder()
                .id(id)
                .companyId(companyId)
                .campaignId(campaignId)
                .referrerUserId(referrerId)
                .candidateUserId(candidateId)
                .candidateEmail("cand" + candidateId + "@example.com")
                .lifecycleStatus(ReferralLifecycleState.IN_RECRUITMENT)
                .eligibilityStatus(ReferralEligibilityStatus.ELIGIBLE)
                .submittedAt(LocalDateTime.now())
                .jobId(101L)
                .build();
    }

    private ReferralCampaignEntity createActiveCampaign(Long id, Long companyId) {
        return ReferralCampaignEntity.builder()
                .id(id)
                .companyId(companyId)
                .status(ReferralCampaignStatus.ACTIVE)
                .bountyAmount(new BigDecimal("50.00"))
                .defaultCreditReward(new BigDecimal("50.00"))
                .build();
    }
}
