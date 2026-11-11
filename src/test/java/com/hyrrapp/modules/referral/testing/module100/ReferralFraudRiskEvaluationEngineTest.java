package com.hyrrapp.modules.referral.testing.module100;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.fraudqueue.entity.FraudCaseAlertEntity;
import com.hyrrapp.modules.fraudqueue.entity.FraudInvestigationCaseEntity;
import com.hyrrapp.modules.fraudqueue.model.CasePriority;
import com.hyrrapp.modules.fraudqueue.model.CaseStatus;
import com.hyrrapp.modules.fraudqueue.repository.FraudCaseAlertRepository;
import com.hyrrapp.modules.fraudqueue.repository.FraudInvestigationCaseRepository;
import com.hyrrapp.modules.referral.entity.ReferralAttributionConflictEntity;
import com.hyrrapp.modules.referral.entity.ReferralQuarantineRecordEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.fraud.risk.*;
import com.hyrrapp.modules.referral.model.ConflictStatus;
import com.hyrrapp.modules.referral.model.ReferralRemediationStatus;
import com.hyrrapp.modules.referral.repository.ReferralAttributionConflictRepository;
import com.hyrrapp.modules.referral.repository.ReferralQuarantineRecordRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

/**
 * Module 100: Intelligent Referral Fraud Risk Evaluation Engine Unit Tests.
 */
@ExtendWith(MockitoExtension.class)
@org.mockito.junit.jupiter.MockitoSettings(strictness = org.mockito.quality.Strictness.LENIENT)
@DisplayName("Module 100: Referral Fraud Risk Evaluation Engine Unit Tests")
class ReferralFraudRiskEvaluationEngineTest {

    @Mock
    private ReferralSubmissionRepository referralSubmissionRepository;

    @Mock
    private FraudInvestigationCaseRepository caseRepository;

    @Mock
    private FraudCaseAlertRepository alertRepository;

    @Mock
    private ReferralAttributionConflictRepository attributionConflictRepository;

    @Mock
    private ReferralQuarantineRecordRepository quarantineRecordRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ObjectProvider<FraudInvestigationCaseRepository> caseRepoProvider;

    @Mock
    private ObjectProvider<FraudCaseAlertRepository> alertRepoProvider;

    @Mock
    private ObjectProvider<ReferralAttributionConflictRepository> conflictRepoProvider;

    @Mock
    private ObjectProvider<ReferralQuarantineRecordRepository> quarantineRepoProvider;

    @Mock
    private ObjectProvider<UserRepository> userRepoProvider;

    private ReferralFraudRiskEvaluationServiceImpl riskService;

    @BeforeEach
    void setUp() {
        lenient().when(caseRepoProvider.getIfAvailable()).thenReturn(caseRepository);
        lenient().when(alertRepoProvider.getIfAvailable()).thenReturn(alertRepository);
        lenient().when(conflictRepoProvider.getIfAvailable()).thenReturn(attributionConflictRepository);
        lenient().when(quarantineRepoProvider.getIfAvailable()).thenReturn(quarantineRecordRepository);
        lenient().when(userRepoProvider.getIfAvailable()).thenReturn(userRepository);

        lenient().when(referralSubmissionRepository.findByReferrerUserId(anyLong())).thenReturn(Collections.emptyList());
        lenient().when(referralSubmissionRepository.findByCompanyId(anyLong())).thenReturn(Collections.emptyList());
        lenient().when(attributionConflictRepository.findByCandidateEmail(anyString())).thenReturn(Collections.emptyList());
        lenient().when(quarantineRecordRepository.findByEntityTypeAndRecordId(anyString(), anyLong())).thenReturn(Collections.emptyList());
        lenient().when(caseRepository.findByCompanyIdAndReferralId(anyLong(), anyLong())).thenReturn(Collections.emptyList());
        lenient().when(caseRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        riskService = new ReferralFraudRiskEvaluationServiceImpl(
                referralSubmissionRepository,
                caseRepoProvider,
                alertRepoProvider,
                conflictRepoProvider,
                quarantineRepoProvider,
                userRepoProvider
        );
    }

    @Test
    @DisplayName("Rule 1: Direct Self-Referral triggers CRITICAL risk and REJECT_DISQUALIFIED recommendation")
    void testSelfReferralByIdTriggersCriticalRisk() {
        ReferralSubmissionEntity submission = ReferralSubmissionEntity.builder()
                .id(101L)
                .companyId(10L)
                .referrerUserId(500L)
                .candidateUserId(500L) // Self-referral
                .candidateEmail("self@candidate.com")
                .submittedAt(LocalDateTime.now())
                .build();

        ReferralRiskAssessmentResult result = riskService.evaluateReferralRisk(submission);

        assertThat(result.getTotalRiskScore()).isGreaterThanOrEqualTo(90);
        assertThat(result.getRiskTier()).isEqualTo(RiskTier.CRITICAL);
        assertThat(result.getRecommendation()).isEqualTo(RiskRecommendation.REJECT_DISQUALIFIED);
        assertThat(result.getTriggeredRules()).extracting(RiskRuleEvaluationResult::getRuleId)
                .contains("RULE_SELF_REFERRAL");
    }

    @Test
    @DisplayName("Rule 1: Self-Referral by matching email address triggers CRITICAL risk")
    void testSelfReferralByEmailTriggersCriticalRisk() {
        Long referrerId = 600L;
        String email = "shared.operator@domain.com";

        ReferralSubmissionEntity submission = ReferralSubmissionEntity.builder()
                .id(102L)
                .companyId(10L)
                .referrerUserId(referrerId)
                .candidateUserId(700L) // different user ID
                .candidateEmail(email)
                .submittedAt(LocalDateTime.now())
                .build();

        User referrerUser = new User();
        referrerUser.setId(referrerId);
        referrerUser.setEmail(email);

        when(userRepository.findById(referrerId)).thenReturn(Optional.of(referrerUser));

        ReferralRiskAssessmentResult result = riskService.evaluateReferralRisk(submission);

        assertThat(result.getRiskTier()).isEqualTo(RiskTier.CRITICAL);
        assertThat(result.getRecommendation()).isEqualTo(RiskRecommendation.REJECT_DISQUALIFIED);
        assertThat(result.getTriggeredRules()).extracting(RiskRuleEvaluationResult::getRuleId)
                .contains("RULE_SELF_REFERRAL");
    }

    @Test
    @DisplayName("Rule 2: Circular Referral Ring (User A refers B, B refers A) triggers CRITICAL risk")
    void testCircularReferralRingTriggersCriticalRisk() {
        Long userA = 1001L;
        Long userB = 1002L;

        // Current submission: User A refers User B
        ReferralSubmissionEntity submission = ReferralSubmissionEntity.builder()
                .id(201L)
                .companyId(10L)
                .referrerUserId(userA)
                .candidateUserId(userB)
                .candidateEmail("userB@example.com")
                .submittedAt(LocalDateTime.now())
                .build();

        // Reciprocal submission in repository: User B previously referred User A!
        ReferralSubmissionEntity reciprocal = ReferralSubmissionEntity.builder()
                .id(190L)
                .companyId(10L)
                .referrerUserId(userB)
                .candidateUserId(userA)
                .submittedAt(LocalDateTime.now().minusDays(2))
                .build();

        when(referralSubmissionRepository.findByReferrerUserId(userB))
                .thenReturn(List.of(reciprocal));

        ReferralRiskAssessmentResult result = riskService.evaluateReferralRisk(submission);

        assertThat(result.getTotalRiskScore()).isGreaterThanOrEqualTo(90);
        assertThat(result.getRiskTier()).isEqualTo(RiskTier.CRITICAL);
        assertThat(result.getRecommendation()).isEqualTo(RiskRecommendation.REJECT_DISQUALIFIED);
        assertThat(result.getTriggeredRules()).extracting(RiskRuleEvaluationResult::getRuleId)
                .contains("RULE_CIRCULAR_REFERRAL_RING");
    }

    @Test
    @DisplayName("Rule 3: Velocity Burst (> 20 referrals within 1 hour) triggers HIGH risk")
    void testHighVelocityBurstTriggersHighRisk() {
        Long referrerId = 300L;
        ReferralSubmissionEntity submission = ReferralSubmissionEntity.builder()
                .id(301L)
                .companyId(10L)
                .referrerUserId(referrerId)
                .candidateUserId(400L)
                .candidateEmail("cand300@example.com")
                .submittedAt(LocalDateTime.now())
                .build();

        // 22 recent referrals
        List<ReferralSubmissionEntity> recentSubmissions = Collections.nCopies(22, ReferralSubmissionEntity.builder()
                .referrerUserId(referrerId)
                .submittedAt(LocalDateTime.now().minusMinutes(10))
                .build());

        when(referralSubmissionRepository.findByReferrerUserId(referrerId))
                .thenReturn(recentSubmissions);

        ReferralRiskAssessmentResult result = riskService.evaluateReferralRisk(submission);

        assertThat(result.getRiskTier()).isEqualTo(RiskTier.HIGH);
        assertThat(result.getRecommendation()).isEqualTo(RiskRecommendation.HOLD_FOR_INVESTIGATION);
        assertThat(result.getTriggeredRules()).extracting(RiskRuleEvaluationResult::getRuleId)
                .contains("RULE_VELOCITY_BURST");
    }

    @Test
    @DisplayName("Rule 4: False Positive Safeguard: High concentration alone produces MEDIUM risk, NOT automatic ban")
    void testRewardConcentrationProducesMediumRiskNotBan() {
        Long referrerId = 401L;
        Long companyId = 15L;

        ReferralSubmissionEntity submission = ReferralSubmissionEntity.builder()
                .id(401L)
                .companyId(companyId)
                .referrerUserId(referrerId)
                .candidateUserId(555L)
                .candidateEmail("legit.candidate@example.com")
                .submittedAt(LocalDateTime.now())
                .build();

        when(referralSubmissionRepository.countByCompanyId(companyId)).thenReturn(20L);
        // User has submitted 12 of 20 (60% concentration)
        when(referralSubmissionRepository.findByCompanyIdAndReferrerUserId(companyId, referrerId))
                .thenReturn(Collections.nCopies(12, submission));

        ReferralRiskAssessmentResult result = riskService.evaluateReferralRisk(submission);

        assertThat(result.getRiskTier())
                .as("High concentration without other signals must be MEDIUM risk")
                .isEqualTo(RiskTier.MEDIUM);
        assertThat(result.getRecommendation())
                .as("Must require review rather than permanent rejection")
                .isEqualTo(RiskRecommendation.FLAG_FOR_REVIEW);
    }

    @Test
    @DisplayName("Rule 5 & 6: Active attribution conflict and existing fraud record generate automated case")
    void testAttributionConflictAndExistingCaseGeneratesInvestigationCase() {
        Long refId = 501L;
        Long companyId = 20L;
        Long referrerId = 550L;

        ReferralSubmissionEntity submission = ReferralSubmissionEntity.builder()
                .id(refId)
                .companyId(companyId)
                .referrerUserId(referrerId)
                .candidateUserId(999L)
                .candidateEmail("cand501@example.com")
                .submittedAt(LocalDateTime.now())
                .build();

        // 1. Attribution conflict
        ReferralAttributionConflictEntity conflict = new ReferralAttributionConflictEntity();
        conflict.setStatus(ConflictStatus.PENDING_REVIEW);
        when(attributionConflictRepository.findByAttributionIdOrderByCreatedAtDesc(refId))
                .thenReturn(List.of(conflict));

        // 2. Existing open case
        FraudInvestigationCaseEntity existingCase = new FraudInvestigationCaseEntity();
        existingCase.setStatus(CaseStatus.INVESTIGATING);
        when(caseRepository.findByCompanyIdAndReferralId(companyId, refId))
                .thenReturn(List.of(existingCase));

        // Mock case creation
        when(caseRepository.existsByReferralIdAndStatusNotIn(eq(refId), any())).thenReturn(false);
        when(caseRepository.save(any(FraudInvestigationCaseEntity.class))).thenAnswer(i -> {
            FraudInvestigationCaseEntity c = i.getArgument(0);
            c.setId(99L);
            return c;
        });

        ReferralRiskAssessmentResult result = riskService.evaluateReferralRisk(submission);

        assertThat(result.getRiskTier()).isEqualTo(RiskTier.CRITICAL);
        assertThat(result.getRecommendation()).isEqualTo(RiskRecommendation.REJECT_DISQUALIFIED);

        ArgumentCaptor<FraudInvestigationCaseEntity> captor = ArgumentCaptor.forClass(FraudInvestigationCaseEntity.class);
        verify(caseRepository).save(captor.capture());
        FraudInvestigationCaseEntity savedCase = captor.getValue();

        assertThat(savedCase.getReferralId()).isEqualTo(refId);
        assertThat(savedCase.getPriority()).isEqualTo(CasePriority.CRITICAL);
        assertThat(savedCase.getStatus()).isEqualTo(CaseStatus.NEW);
        assertThat(savedCase.getRiskCategory()).isEqualTo("CRITICAL");
    }

    @Test
    @DisplayName("Clean referral with zero suspicious indicators evaluates as LOW risk and APPROVE")
    void testCleanReferralEvaluatesAsLowRisk() {
        ReferralSubmissionEntity submission = ReferralSubmissionEntity.builder()
                .id(601L)
                .companyId(30L)
                .referrerUserId(701L)
                .candidateUserId(702L)
                .candidateEmail("clean.user@example.com")
                .submittedAt(LocalDateTime.now())
                .build();

        ReferralRiskAssessmentResult result = riskService.evaluateReferralRisk(submission);

        assertThat(result.getTotalRiskScore()).isEqualTo(0);
        assertThat(result.getRiskTier()).isEqualTo(RiskTier.LOW);
        assertThat(result.getRecommendation()).isEqualTo(RiskRecommendation.APPROVE);
        assertThat(result.getTriggeredRules()).isEmpty();
    }
}

