package com.hyrrapp.modules.referral.testing.module100;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.superadmin.fraud.dto.AdminResolveCaseRequest;
import com.hyrrapp.modules.fraudqueue.dto.CaseDecisionDto;
import com.hyrrapp.modules.fraudqueue.entity.FraudCaseDecisionEntity;
import com.hyrrapp.modules.fraudqueue.entity.FraudInvestigationCaseEntity;
import com.hyrrapp.modules.fraudqueue.model.CasePriority;
import com.hyrrapp.modules.fraudqueue.model.CaseStatus;
import com.hyrrapp.modules.fraudqueue.model.DecisionType;
import com.hyrrapp.modules.fraudqueue.model.SubjectType;
import com.hyrrapp.modules.fraudqueue.repository.*;
import com.hyrrapp.modules.referral.credits.dto.EvaluateReferralAwardEligibilityRequest;
import com.hyrrapp.modules.referral.credits.dto.ReferralAwardEligibilityResultDto;
import com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity;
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
import com.hyrrapp.modules.referral.fraud.risk.ReferralFraudRiskEvaluationService;
import com.hyrrapp.modules.referral.fraud.risk.ReferralRiskAssessmentResult;
import com.hyrrapp.modules.referral.fraud.risk.RiskRecommendation;
import com.hyrrapp.modules.referral.fraud.risk.RiskTier;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.ReferralEligibilityStatus;
import com.hyrrapp.modules.referral.model.ReferralStatus;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.superadmin.fraud.service.impl.SuperAdminReferralFraudInvestigationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Module 100: End-to-End Scenarios Test Suite (Scenarios A through F).
 */
@ExtendWith(MockitoExtension.class)
@org.mockito.junit.jupiter.MockitoSettings(strictness = org.mockito.quality.Strictness.LENIENT)
@DisplayName("Module 100: End-to-End Fraud & Risk Scenarios A through F")
class ReferralFraudEndToEndScenariosTest {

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
    private ReferralFraudRiskEvaluationService fraudRiskEvaluationService;

    @Mock
    private ObjectProvider<com.hyrrapp.modules.referral.superadmin.killswitch.service.ReferralEmergencyControlService> emergencyControlServiceProvider;

    @Mock
    private ObjectProvider<ReferralFraudRiskEvaluationService> fraudRiskEvaluationServiceProvider;

    @Mock
    private FraudInvestigationCaseRepository caseRepository;

    @Mock
    private FraudCaseAlertRepository alertRepository;

    @Mock
    private FraudInvestigationNoteRepository noteRepository;

    @Mock
    private FraudCaseDecisionRepository decisionRepository;

    @Mock
    private FraudEnforcementActionRepository enforcementRepository;

    private ReferralCreditAwardIssuanceServiceImpl awardIssuanceService;
    private SuperAdminReferralFraudInvestigationServiceImpl investigationService;
    private Authentication superAdminAuth;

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
                null,
                emergencyControlServiceProvider,
                fraudRiskEvaluationServiceProvider
        );

        investigationService = new SuperAdminReferralFraudInvestigationServiceImpl(
                caseRepository,
                alertRepository,
                noteRepository,
                decisionRepository,
                enforcementRepository,
                referralSubmissionRepository,
                referralCampaignRepository,
                null,
                null,
                null,
                null,
                null
        );

        UserPrincipal principal = UserPrincipal.builder()
                .id(1L)
                .email("superadmin@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();

        superAdminAuth = new UsernamePasswordAuthenticationToken(
                principal, "N/A", principal.getAuthorities()
        );
    }

    @Test
    @DisplayName("Scenario A: Legitimate referral passes risk evaluation and qualifies cleanly")
    void scenarioA_legitimateReferralQualifiesCleanly() {
        Long refId = 101L;
        ReferralSubmissionEntity sub = createSubmission(refId, 10L, 50L, 200L, 300L);
        ReferralCampaignEntity camp = createCampaign(50L, 10L);

        when(referralSubmissionRepository.findById(refId)).thenReturn(Optional.of(sub));
        when(referralCampaignRepository.findById(50L)).thenReturn(Optional.of(camp));
        when(fraudRiskEvaluationService.evaluateReferralRisk(sub)).thenReturn(
                ReferralRiskAssessmentResult.builder()
                        .referralId(refId)
                        .totalRiskScore(0)
                        .riskTier(RiskTier.LOW)
                        .recommendation(RiskRecommendation.APPROVE)
                        .build()
        );

        EvaluateReferralAwardEligibilityRequest req = EvaluateReferralAwardEligibilityRequest.builder()
                .referralSubmissionId(refId)
                .qualifyingMilestone(RewardMilestone.INTERVIEW_COMPLETED)
                .build();

        ReferralAwardEligibilityResultDto result = awardIssuanceService.evaluateEligibility(req, superAdminAuth);

        assertThat(result.isEligible()).isTrue();
        assertThat(result.isRequiresApproval()).isFalse();
        assertThat(result.getEligibilityStatus()).isEqualTo(CreditAwardEligibilityStatus.ELIGIBLE);
    }

    @Test
    @DisplayName("Scenario B: Duplicate reward attempt is blocked and prevents duplicate financial effects")
    void scenarioB_duplicateRewardAttemptBlocked() {
        Long refId = 102L;
        ReferralSubmissionEntity sub = createSubmission(refId, 10L, 50L, 200L, 300L);
        ReferralCampaignEntity camp = createCampaign(50L, 10L);

        ReferralCreditAwardRecordEntity existingAward = ReferralCreditAwardRecordEntity.builder()
                .id(1L)
                .creditAwardReference("CAW-EXISTING-001")
                .referralSubmissionId(refId)
                .creditQuantity(new BigDecimal("50.00"))
                .build();

        when(referralSubmissionRepository.findById(refId)).thenReturn(Optional.of(sub));
        when(referralCampaignRepository.findById(50L)).thenReturn(Optional.of(camp));
        when(creditAwardRepository.findByReferralSubmissionIdAndQualifyingMilestoneAndSourceEligibilityType(any(), any(), any()))
                .thenReturn(Optional.of(existingAward));

        EvaluateReferralAwardEligibilityRequest req = EvaluateReferralAwardEligibilityRequest.builder()
                .referralSubmissionId(refId)
                .qualifyingMilestone(RewardMilestone.INTERVIEW_COMPLETED)
                .build();

        ReferralAwardEligibilityResultDto result = awardIssuanceService.evaluateEligibility(req, superAdminAuth);

        assertThat(result.isEligible()).isFalse();
        assertThat(result.getEligibilityStatus()).isEqualTo(CreditAwardEligibilityStatus.ALREADY_ISSUED);
        assertThat(result.getDecisionCode()).isEqualTo("ERR_ALREADY_ISSUED");
        verify(ledgerService, never()).recordTransaction(any(), any());
    }

    @Test
    @DisplayName("Scenario C: Suspicious referral cluster (velocity & concentration) places reward into review")
    void scenarioC_suspiciousClusterPlacesRewardIntoReview() {
        Long refId = 103L;
        ReferralSubmissionEntity sub = createSubmission(refId, 10L, 50L, 200L, 300L);
        ReferralCampaignEntity camp = createCampaign(50L, 10L);

        when(referralSubmissionRepository.findById(refId)).thenReturn(Optional.of(sub));
        when(referralCampaignRepository.findById(50L)).thenReturn(Optional.of(camp));

        when(fraudRiskEvaluationService.evaluateReferralRisk(sub)).thenReturn(
                ReferralRiskAssessmentResult.builder()
                        .referralId(refId)
                        .totalRiskScore(75)
                        .riskTier(RiskTier.HIGH)
                        .recommendation(RiskRecommendation.HOLD_FOR_INVESTIGATION)
                        .summaryRationale("Velocity burst (>20 in 1 hour) and high concentration.")
                        .build()
        );

        EvaluateReferralAwardEligibilityRequest req = EvaluateReferralAwardEligibilityRequest.builder()
                .referralSubmissionId(refId)
                .qualifyingMilestone(RewardMilestone.INTERVIEW_COMPLETED)
                .build();

        ReferralAwardEligibilityResultDto result = awardIssuanceService.evaluateEligibility(req, superAdminAuth);

        assertThat(result.isEligible()).isTrue();
        assertThat(result.isRequiresApproval()).isTrue();
        assertThat(result.getEligibilityStatus()).isEqualTo(CreditAwardEligibilityStatus.PENDING_APPROVAL);
    }

    @Test
    @DisplayName("Scenario D: Risk evaluation failure does not blindly mint credits")
    void scenarioD_riskEvaluationFailureDoesNotMintCredits() {
        Long refId = 104L;
        ReferralSubmissionEntity sub = createSubmission(refId, 10L, 50L, 200L, 300L);
        when(referralSubmissionRepository.findById(refId)).thenReturn(Optional.of(sub));

        when(fraudRiskEvaluationService.evaluateReferralRisk(sub))
                .thenThrow(new RuntimeException("Risk engine connectivity timeout"));

        EvaluateReferralAwardEligibilityRequest req = EvaluateReferralAwardEligibilityRequest.builder()
                .referralSubmissionId(refId)
                .qualifyingMilestone(RewardMilestone.INTERVIEW_COMPLETED)
                .build();

        org.junit.jupiter.api.Assertions.assertThrows(RuntimeException.class, () ->
                awardIssuanceService.evaluateEligibility(req, superAdminAuth)
        );

        verify(ledgerService, never()).recordTransaction(any(), any());
    }

    @Test
    @DisplayName("Scenario E: Confirmed policy violation by admin disqualifies referral and preserves immutable ledger")
    void scenarioE_confirmedPolicyViolationDisqualifiesReferral() {
        String caseRef = "FRC-SCENARIO-E";
        Long refId = 105L;

        FraudInvestigationCaseEntity caseEntity = FraudInvestigationCaseEntity.builder()
                .id(1L)
                .caseReference(caseRef)
                .companyId(10L)
                .referralId(refId)
                .status(CaseStatus.INVESTIGATING)
                .build();

        ReferralSubmissionEntity sub = createSubmission(refId, 10L, 50L, 200L, 300L);

        when(caseRepository.findByCaseReference(caseRef)).thenReturn(Optional.of(caseEntity));
        when(referralSubmissionRepository.findById(refId)).thenReturn(Optional.of(sub));
        when(decisionRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        AdminResolveCaseRequest req = AdminResolveCaseRequest.builder()
                .decisionType(DecisionType.POLICY_VIOLATION_CONFIRMED)
                .rationale("Confirmed circular referral ring abuse between accounts.")
                .evidenceConsidered("Audit log of mutual cross-referrals between User 200 and 300.")
                .build();

        CaseDecisionDto decision = investigationService.recordDecision(caseRef, req, superAdminAuth);

        assertThat(decision.getDecisionType()).isEqualTo(DecisionType.POLICY_VIOLATION_CONFIRMED);
        assertThat(caseEntity.getStatus()).isEqualTo(CaseStatus.RESOLVED);

        ArgumentCaptor<ReferralSubmissionEntity> subCaptor = ArgumentCaptor.forClass(ReferralSubmissionEntity.class);
        verify(referralSubmissionRepository).save(subCaptor.capture());
        ReferralSubmissionEntity savedSub = subCaptor.getValue();

        assertThat(savedSub.getEligibilityStatus()).isEqualTo(ReferralEligibilityStatus.INELIGIBLE_TERMS_UNMET);
        assertThat(savedSub.getSubmissionStatus()).isEqualTo(ReferralStatus.DISQUALIFIED);
        assertThat(savedSub.getLifecycleStatus()).isEqualTo(ReferralLifecycleState.DISQUALIFIED);
        assertThat(savedSub.getDisqualificationReason()).contains("Confirmed Policy Violation");
    }

    @Test
    @DisplayName("Scenario F: False positive resolution restores referral eligibility and dismisses case")
    void scenarioF_falsePositiveResolutionRestoresEligibility() {
        String caseRef = "FRC-SCENARIO-F";
        Long refId = 106L;

        FraudInvestigationCaseEntity caseEntity = FraudInvestigationCaseEntity.builder()
                .id(2L)
                .caseReference(caseRef)
                .companyId(10L)
                .referralId(refId)
                .status(CaseStatus.INVESTIGATING)
                .build();

        ReferralSubmissionEntity sub = createSubmission(refId, 10L, 50L, 200L, 300L);
        sub.setEligibilityStatus(ReferralEligibilityStatus.INELIGIBLE_TERMS_UNMET);
        sub.setSubmissionStatus(ReferralStatus.DISQUALIFIED);

        when(caseRepository.findByCaseReference(caseRef)).thenReturn(Optional.of(caseEntity));
        when(referralSubmissionRepository.findById(refId)).thenReturn(Optional.of(sub));
        when(decisionRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        AdminResolveCaseRequest req = AdminResolveCaseRequest.builder()
                .decisionType(DecisionType.FALSE_POSITIVE)
                .rationale("Verified legitimate recruitment agency recruiter submission.")
                .evidenceConsidered("Verified recruiter contracts and candidate confirmation.")
                .build();

        CaseDecisionDto decision = investigationService.recordDecision(caseRef, req, superAdminAuth);

        assertThat(decision.getDecisionType()).isEqualTo(DecisionType.FALSE_POSITIVE);
        assertThat(caseEntity.getStatus()).isEqualTo(CaseStatus.DISMISSED);

        ArgumentCaptor<ReferralSubmissionEntity> subCaptor = ArgumentCaptor.forClass(ReferralSubmissionEntity.class);
        verify(referralSubmissionRepository).save(subCaptor.capture());
        ReferralSubmissionEntity restoredSub = subCaptor.getValue();

        assertThat(restoredSub.getEligibilityStatus()).isEqualTo(ReferralEligibilityStatus.ELIGIBLE);
        assertThat(restoredSub.getSubmissionStatus()).isEqualTo(ReferralStatus.SUBMITTED);
        assertThat(restoredSub.getDisqualificationReason()).isNull();
    }

    private ReferralSubmissionEntity createSubmission(Long id, Long companyId, Long campaignId, Long referrerId, Long candidateId) {
        return ReferralSubmissionEntity.builder()
                .id(id)
                .companyId(companyId)
                .campaignId(campaignId)
                .referrerUserId(referrerId)
                .candidateUserId(candidateId)
                .candidateEmail("cand" + candidateId + "@example.com")
                .lifecycleStatus(ReferralLifecycleState.IN_RECRUITMENT)
                .submissionStatus(ReferralStatus.SUBMITTED)
                .eligibilityStatus(ReferralEligibilityStatus.ELIGIBLE)
                .submittedAt(LocalDateTime.now())
                .jobId(101L)
                .build();
    }

    private ReferralCampaignEntity createCampaign(Long id, Long companyId) {
        return ReferralCampaignEntity.builder()
                .id(id)
                .companyId(companyId)
                .status(ReferralCampaignStatus.ACTIVE)
                .bountyAmount(new BigDecimal("50.00"))
                .defaultCreditReward(new BigDecimal("50.00"))
                .build();
    }
}
