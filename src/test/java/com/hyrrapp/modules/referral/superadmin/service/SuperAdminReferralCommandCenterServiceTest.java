package com.hyrrapp.modules.referral.superadmin.service;

import com.hyrrapp.modules.referral.credits.enums.CreditRedemptionRecoveryState;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditTransactionType;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditLedgerTransactionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditRedemptionRecoveryCaseRepository;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.model.ConflictStatus;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.ReferralRemediationStatus;
import com.hyrrapp.modules.referral.model.ReferralStatus;
import com.hyrrapp.modules.referral.model.RewardEligibilityStatus;
import com.hyrrapp.modules.referral.repository.*;
import com.hyrrapp.modules.referral.superadmin.dto.*;
import com.hyrrapp.modules.referral.superadmin.service.impl.SuperAdminReferralCommandCenterServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SuperAdminReferralCommandCenterServiceTest {

    @Mock
    private ReferralSubmissionRepository referralSubmissionRepository;

    @Mock
    private ReferralCampaignRepository referralCampaignRepository;

    @Mock
    private HirrCreditLedgerTransactionRepository ledgerTransactionRepository;

    @Mock
    private ReferralRewardEligibilityRepository rewardEligibilityRepository;

    @Mock
    private ReferralQuarantineRecordRepository quarantineRecordRepository;

    @Mock
    private ReferralAttributionConflictRepository attributionConflictRepository;

    @Mock
    private HirrCreditRedemptionRecoveryCaseRepository recoveryCaseRepository;

    @InjectMocks
    private SuperAdminReferralCommandCenterServiceImpl commandCenterService;

    @BeforeEach
    void setUp() {
    }

    @Test
    @DisplayName("Should build complete command center overview with accurate aggregates")
    void shouldBuildCompleteCommandCenterOverview() {
        when(referralSubmissionRepository.count()).thenReturn(150L);
        when(referralSubmissionRepository.countBySubmittedAtBetween(any(), any())).thenReturn(45L);
        when(referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.COMPLETED)).thenReturn(30L);
        when(referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.DISQUALIFIED)).thenReturn(15L);
        when(referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.SUBMITTED)).thenReturn(20L);
        when(referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.IN_RECRUITMENT)).thenReturn(25L);

        when(referralCampaignRepository.count()).thenReturn(10L);
        when(referralCampaignRepository.countByStatus(ReferralCampaignStatus.ACTIVE)).thenReturn(6L);
        when(referralCampaignRepository.countByStatus(ReferralCampaignStatus.DRAFT)).thenReturn(2L);
        when(referralCampaignRepository.countByStatus(ReferralCampaignStatus.PAUSED)).thenReturn(1L);
        when(referralCampaignRepository.countByStatus(ReferralCampaignStatus.CLOSED)).thenReturn(1L);

        when(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD))
                .thenReturn(new BigDecimal("50000.00"));
        when(ledgerTransactionRepository.sumQuantityByTransactionTypeAndCreatedAtBetween(eq(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD), any(), any()))
                .thenReturn(new BigDecimal("12000.00"));
        when(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.CREDIT_MATURATION))
                .thenReturn(new BigDecimal("35000.00"));
        when(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.CREDIT_RESERVATION))
                .thenReturn(new BigDecimal("8000.00"));
        when(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.CREDIT_CONSUMPTION))
                .thenReturn(new BigDecimal("15000.00"));
        when(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.CREDIT_EXPIRATION))
                .thenReturn(new BigDecimal("1000.00"));
        when(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.REWARD_REVERSAL))
                .thenReturn(new BigDecimal("500.00"));

        when(rewardEligibilityRepository.countByRewardStatus(RewardEligibilityStatus.QUALIFIED_PENDING_MILESTONE)).thenReturn(12L);
        when(rewardEligibilityRepository.countByRewardStatus(RewardEligibilityStatus.MILESTONE_SATISFIED)).thenReturn(8L);
        when(rewardEligibilityRepository.countByRewardStatus(RewardEligibilityStatus.REWARD_SETTLED)).thenReturn(30L);
        when(rewardEligibilityRepository.countByRewardStatus(RewardEligibilityStatus.PENDING_QUALIFICATION)).thenReturn(40L);
        when(rewardEligibilityRepository.countByRewardStatus(RewardEligibilityStatus.FORFEITED_EARLY_RESIGNATION)).thenReturn(5L);

        when(quarantineRecordRepository.countByRemediationStatus(ReferralRemediationStatus.UNRESOLVED)).thenReturn(2L);
        when(attributionConflictRepository.countByStatus(ConflictStatus.PENDING_REVIEW)).thenReturn(1L);
        when(recoveryCaseRepository.countByRecoveryState(CreditRedemptionRecoveryState.FAILED)).thenReturn(0L);
        when(recoveryCaseRepository.countByRecoveryState(CreditRedemptionRecoveryState.MANUAL_REVIEW_REQUIRED)).thenReturn(0L);
        when(recoveryCaseRepository.countByRecoveryState(CreditRedemptionRecoveryState.RETRY_PENDING)).thenReturn(1L);

        SuperAdminReferralOverviewDto overview = commandCenterService.getCommandCenterOverview(null, null, "30d");

        assertThat(overview).isNotNull();
        assertThat(overview.getReferralMetrics().getTotalReferrals()).isEqualTo(150L);
        assertThat(overview.getReferralMetrics().getPeriodReferrals()).isEqualTo(45L);
        assertThat(overview.getReferralMetrics().getHiredCount()).isEqualTo(30L);
        assertThat(overview.getReferralMetrics().getConversionRatePercent()).isEqualTo(20.0);

        assertThat(overview.getCampaignMetrics().getTotalCampaigns()).isEqualTo(10L);
        assertThat(overview.getCampaignMetrics().getActiveCampaigns()).isEqualTo(6L);

        assertThat(overview.getFinancialMetrics().getTotalCreditsIssued()).isEqualByComparingTo("50000.00");
        assertThat(overview.getFinancialMetrics().getPeriodCreditsIssued()).isEqualByComparingTo("12000.00");
        assertThat(overview.getFinancialMetrics().getUnit()).isEqualTo("HC");

        assertThat(overview.getRewardEligibilityMetrics().getEligibleRewardsCount()).isEqualTo(20L);
        assertThat(overview.getRewardEligibilityMetrics().getSettledRewardsCount()).isEqualTo(30L);

        assertThat(overview.getOperationalExceptions().getTotalExceptionsCount()).isEqualTo(4L);
        assertThat(overview.getOperationalExceptions().getSystemHealth()).isEqualTo("DEGRADED");

        assertThat(overview.getQuickLinks()).isNotEmpty();
        assertThat(overview.getQuickLinks().get(0).getPath()).contains("/app/admin/referral/");
    }

    @Test
    @DisplayName("Should handle empty database gracefully without NPE or division by zero")
    void shouldHandleEmptyDatabaseGracefully() {
        when(referralSubmissionRepository.count()).thenReturn(0L);
        when(referralCampaignRepository.count()).thenReturn(0L);
        when(rewardEligibilityRepository.countByRewardStatus(any())).thenReturn(0L);
        when(quarantineRecordRepository.countByRemediationStatus(any())).thenReturn(0L);
        when(attributionConflictRepository.countByStatus(any())).thenReturn(0L);
        when(recoveryCaseRepository.countByRecoveryState(any())).thenReturn(0L);

        SuperAdminReferralOverviewDto overview = commandCenterService.getCommandCenterOverview(null, null, "all");

        assertThat(overview).isNotNull();
        assertThat(overview.getReferralMetrics().getTotalReferrals()).isZero();
        assertThat(overview.getReferralMetrics().getConversionRatePercent()).isZero();
        assertThat(overview.getCampaignMetrics().getTotalCampaigns()).isZero();
        assertThat(overview.getFinancialMetrics().getTotalCreditsIssued()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(overview.getOperationalExceptions().getTotalExceptionsCount()).isZero();
        assertThat(overview.getOperationalExceptions().getSystemHealth()).isEqualTo("HEALTHY");
    }

    @Test
    @DisplayName("Should return accurate lifecycle breakdown with percentages and terminal indicators")
    void shouldReturnAccurateLifecycleBreakdown() {
        when(referralSubmissionRepository.count()).thenReturn(100L);
        when(referralSubmissionRepository.countGroupedBySubmissionStatus()).thenReturn(List.of(
                new Object[]{ReferralStatus.SUBMITTED, 50L},
                new Object[]{ReferralStatus.ACCEPTED, 30L},
                new Object[]{ReferralStatus.DISQUALIFIED, 20L}
        ));
        when(referralSubmissionRepository.countGroupedByLifecycleStatus()).thenReturn(List.of(
                new Object[]{ReferralLifecycleState.SUBMITTED, 40L},
                new Object[]{ReferralLifecycleState.IN_RECRUITMENT, 30L},
                new Object[]{ReferralLifecycleState.COMPLETED, 20L},
                new Object[]{ReferralLifecycleState.DISQUALIFIED, 10L}
        ));

        ReferralLifecycleBreakdownDto breakdown = commandCenterService.getLifecycleBreakdown();

        assertThat(breakdown).isNotNull();
        assertThat(breakdown.getTotalReferrals()).isEqualTo(100L);
        assertThat(breakdown.getStatusBreakdown()).hasSize(ReferralStatus.values().length);
        assertThat(breakdown.getLifecycleBreakdown()).hasSize(ReferralLifecycleState.values().length);

        // Terminal verification
        Optional<ReferralLifecycleBreakdownDto.LifecycleCountDto> completedState = breakdown.getLifecycleBreakdown().stream()
                .filter(b -> b.getLifecycleState().equals("COMPLETED"))
                .findFirst();
        assertThat(completedState).isPresent();
        assertThat(completedState.get().isTerminal()).isTrue();
        assertThat(completedState.get().getCount()).isEqualTo(20L);
        assertThat(completedState.get().getPercentage()).isEqualTo(20.0);
    }

    @Test
    @DisplayName("Should calculate campaign summary and average credit bounty correctly")
    void shouldCalculateCampaignSummary() {
        when(referralCampaignRepository.count()).thenReturn(2L);
        when(referralCampaignRepository.countByStatus(ReferralCampaignStatus.ACTIVE)).thenReturn(1L);
        when(referralCampaignRepository.countByStatus(ReferralCampaignStatus.DRAFT)).thenReturn(1L);
        when(referralCampaignRepository.findAll()).thenReturn(List.of(
                ReferralCampaignEntity.builder().defaultCreditReward(new BigDecimal("100.00")).build(),
                ReferralCampaignEntity.builder().defaultCreditReward(new BigDecimal("300.00")).build()
        ));
        when(referralSubmissionRepository.countGroupedByCampaignId()).thenReturn(Collections.emptyList());

        SuperAdminCampaignSummaryDto summary = commandCenterService.getCampaignSummary();

        assertThat(summary).isNotNull();
        assertThat(summary.getTotalCampaigns()).isEqualTo(2L);
        assertThat(summary.getAverageCreditReward()).isEqualByComparingTo("200.00");
    }

    @Test
    @DisplayName("Should calculate authoritative credit ledger summary from double-entry records")
    void shouldCalculateCreditLedgerSummary() {
        when(ledgerTransactionRepository.sumQuantityAndCountGroupedByTransactionType()).thenReturn(List.of(
                new Object[]{HirrCreditTransactionType.REFERRAL_CREDIT_AWARD, new BigDecimal("10000.00"), 50L},
                new Object[]{HirrCreditTransactionType.CREDIT_MATURATION, new BigDecimal("8000.00"), 40L},
                new Object[]{HirrCreditTransactionType.CREDIT_CONSUMPTION, new BigDecimal("3000.00"), 15L},
                new Object[]{HirrCreditTransactionType.CREDIT_EXPIRATION, new BigDecimal("500.00"), 5L}
        ));

        CreditLedgerSummaryDto summary = commandCenterService.getCreditLedgerSummary(null, null);

        assertThat(summary).isNotNull();
        assertThat(summary.getTotalCreditsAwarded()).isEqualByComparingTo("10000.00");
        assertThat(summary.getTotalCreditsMatured()).isEqualByComparingTo("8000.00");
        assertThat(summary.getTotalCreditsConsumed()).isEqualByComparingTo("3000.00");
        assertThat(summary.getTotalCreditsExpired()).isEqualByComparingTo("500.00");
        assertThat(summary.getNetCirculatingCredits()).isEqualByComparingTo("6500.00"); // 10000 - 3000 - 500
        assertThat(summary.getUnit()).isEqualTo("HC");
    }

    @Test
    @DisplayName("Should retrieve operational exceptions with strict privacy and data minimization")
    void shouldRetrieveOperationalExceptionsWithDataMinimization() {
        when(quarantineRecordRepository.countByRemediationStatus(ReferralRemediationStatus.UNRESOLVED)).thenReturn(1L);
        when(attributionConflictRepository.countByStatus(ConflictStatus.PENDING_REVIEW)).thenReturn(1L);
        when(recoveryCaseRepository.countByRecoveryState(any())).thenReturn(0L);

        when(quarantineRecordRepository.findByRemediationStatus(eq(ReferralRemediationStatus.UNRESOLVED), any()))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        when(attributionConflictRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        when(recoveryCaseRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));

        OperationalExceptionsDetailDto exceptions = commandCenterService.getOperationalExceptions();

        assertThat(exceptions).isNotNull();
        assertThat(exceptions.getActiveQuarantinesCount()).isEqualTo(1L);
        assertThat(exceptions.getPendingConflictsCount()).isEqualTo(1L);
        assertThat(exceptions.getTotalExceptionsCount()).isEqualTo(2L);
        assertThat(exceptions.getSystemHealth()).isEqualTo("DEGRADED");
    }

    @Test
    @DisplayName("Should generate continuous daily trend points without missing days")
    void shouldGenerateContinuousDailyTrends() {
        when(referralSubmissionRepository.countBySubmittedAtBetween(any(), any())).thenReturn(5L);
        when(ledgerTransactionRepository.sumQuantityByTransactionTypeAndCreatedAtBetween(any(), any(), any()))
                .thenReturn(new BigDecimal("500.00"));
        when(referralSubmissionRepository.countByLifecycleStatusAndSubmittedAtBetween(any(), any(), any()))
                .thenReturn(2L);

        List<ReferralTrendPointDto> trends = commandCenterService.getActivityTrends(null, null, 7);

        assertThat(trends).hasSize(8); // 7 days back + today
        assertThat(trends.get(0).getReferralCount()).isEqualTo(5L);
        assertThat(trends.get(0).getCreditsIssued()).isEqualByComparingTo("500.00");
        assertThat(trends.get(0).getHiredCount()).isEqualTo(2L);
    }
}
