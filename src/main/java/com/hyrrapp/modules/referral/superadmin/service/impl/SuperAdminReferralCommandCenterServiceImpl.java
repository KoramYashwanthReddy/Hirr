package com.hyrrapp.modules.referral.superadmin.service.impl;

import com.hyrrapp.modules.referral.credits.entity.HirrCreditLedgerTransactionEntity;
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
import com.hyrrapp.modules.referral.superadmin.service.SuperAdminReferralCommandCenterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SuperAdminReferralCommandCenterServiceImpl implements SuperAdminReferralCommandCenterService {

    private final ReferralSubmissionRepository referralSubmissionRepository;
    private final ReferralCampaignRepository referralCampaignRepository;
    private final HirrCreditLedgerTransactionRepository ledgerTransactionRepository;
    private final ReferralRewardEligibilityRepository rewardEligibilityRepository;
    private final ReferralQuarantineRecordRepository quarantineRecordRepository;
    private final ReferralAttributionConflictRepository attributionConflictRepository;
    private final HirrCreditRedemptionRecoveryCaseRepository recoveryCaseRepository;

    private static final String CREDIT_UNIT = "HC";

    @Override
    public SuperAdminReferralOverviewDto getCommandCenterOverview(LocalDateTime startDate, LocalDateTime endDate, String preset) {
        log.debug("Building Super Admin Referral Command Center overview. preset={}, start={}, end={}", preset, startDate, endDate);

        ResolvedDateRange range = resolveDateRange(startDate, endDate, preset);

        // 1. Referral Metrics
        long totalReferrals = referralSubmissionRepository.count();
        long periodReferrals = range.start() != null
                ? referralSubmissionRepository.countBySubmittedAtBetween(range.start(), range.end())
                : totalReferrals;

        long hiredCount = referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.COMPLETED);
        long disqualifiedCount = referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.DISQUALIFIED);

        long activeInPipeline = countActiveInPipeline();
        double conversionRate = totalReferrals > 0
                ? BigDecimal.valueOf((double) hiredCount / totalReferrals * 100.0)
                .setScale(1, RoundingMode.HALF_UP).doubleValue()
                : 0.0;

        SuperAdminReferralOverviewDto.ReferralMetricSummaryDto referralMetrics =
                SuperAdminReferralOverviewDto.ReferralMetricSummaryDto.builder()
                        .totalReferrals(totalReferrals)
                        .periodReferrals(periodReferrals)
                        .activeInPipeline(activeInPipeline)
                        .hiredCount(hiredCount)
                        .disqualifiedCount(disqualifiedCount)
                        .conversionRatePercent(conversionRate)
                        .build();

        // 2. Campaign Metrics
        long totalCampaigns = referralCampaignRepository.count();
        long activeCampaigns = referralCampaignRepository.countByStatus(ReferralCampaignStatus.ACTIVE);
        long draftCampaigns = referralCampaignRepository.countByStatus(ReferralCampaignStatus.DRAFT);
        long pausedCampaigns = referralCampaignRepository.countByStatus(ReferralCampaignStatus.PAUSED);
        long closedCampaigns = referralCampaignRepository.countByStatus(ReferralCampaignStatus.CLOSED);

        SuperAdminReferralOverviewDto.CampaignMetricSummaryDto campaignMetrics =
                SuperAdminReferralOverviewDto.CampaignMetricSummaryDto.builder()
                        .totalCampaigns(totalCampaigns)
                        .activeCampaigns(activeCampaigns)
                        .draftCampaigns(draftCampaigns)
                        .pausedCampaigns(pausedCampaigns)
                        .closedCampaigns(closedCampaigns)
                        .totalCampaignVolume(totalReferrals)
                        .build();

        // 3. Financial Metrics (authoritative double-entry ledger queries)
        BigDecimal totalCreditsIssued = safeBigDecimal(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD));
        BigDecimal periodCreditsIssued = range.start() != null
                ? safeBigDecimal(ledgerTransactionRepository.sumQuantityByTransactionTypeAndCreatedAtBetween(
                        HirrCreditTransactionType.REFERRAL_CREDIT_AWARD, range.start(), range.end()))
                : totalCreditsIssued;

        BigDecimal creditsMatured = safeBigDecimal(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.CREDIT_MATURATION));
        BigDecimal creditsReserved = safeBigDecimal(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.CREDIT_RESERVATION));
        BigDecimal creditsConsumed = safeBigDecimal(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.CREDIT_CONSUMPTION));
        BigDecimal creditsExpired = safeBigDecimal(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.CREDIT_EXPIRATION));
        BigDecimal creditsReversed = safeBigDecimal(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.REWARD_REVERSAL));

        SuperAdminReferralOverviewDto.FinancialCreditSummaryDto financialMetrics =
                SuperAdminReferralOverviewDto.FinancialCreditSummaryDto.builder()
                        .totalCreditsIssued(totalCreditsIssued)
                        .periodCreditsIssued(periodCreditsIssued)
                        .creditsMatured(creditsMatured)
                        .creditsReserved(creditsReserved)
                        .creditsConsumed(creditsConsumed)
                        .creditsExpired(creditsExpired)
                        .creditsReversed(creditsReversed)
                        .unit(CREDIT_UNIT)
                        .build();

        // 4. Reward Eligibility Metrics
        long qualifiedPending = rewardEligibilityRepository.countByRewardStatus(RewardEligibilityStatus.QUALIFIED_PENDING_MILESTONE);
        long milestoneSatisfied = rewardEligibilityRepository.countByRewardStatus(RewardEligibilityStatus.MILESTONE_SATISFIED);
        long eligibleRewards = qualifiedPending + milestoneSatisfied;
        long settledRewards = rewardEligibilityRepository.countByRewardStatus(RewardEligibilityStatus.REWARD_SETTLED);
        long pendingRewards = rewardEligibilityRepository.countByRewardStatus(RewardEligibilityStatus.PENDING_QUALIFICATION);
        long forfeitedRewards = rewardEligibilityRepository.countByRewardStatus(RewardEligibilityStatus.FORFEITED_EARLY_RESIGNATION);

        SuperAdminReferralOverviewDto.RewardEligibilitySummaryDto rewardEligibilityMetrics =
                SuperAdminReferralOverviewDto.RewardEligibilitySummaryDto.builder()
                        .eligibleRewardsCount(eligibleRewards)
                        .settledRewardsCount(settledRewards)
                        .pendingRewardsCount(pendingRewards)
                        .forfeitedRewardsCount(forfeitedRewards)
                        .build();

        // 5. Pipeline Outcomes
        long inProgressCount = referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.IN_RECRUITMENT)
                + referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.REQUIRES_REVIEW)
                + referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.APPLICATION_LINKED);

        long qualifiedCount = referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.ELIGIBLE)
                + referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.CANDIDATE_ACCEPTED);

        long terminalCount = referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.COMPLETED)
                + referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.DISQUALIFIED)
                + referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.EXPIRED)
                + referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.CANCELLED);

        SuperAdminReferralOverviewDto.PipelineOutcomeSummaryDto pipelineOutcomes =
                SuperAdminReferralOverviewDto.PipelineOutcomeSummaryDto.builder()
                        .inProgressCount(inProgressCount)
                        .qualifiedCount(qualifiedCount)
                        .hiredCount(hiredCount)
                        .terminalCount(terminalCount)
                        .build();

        // 6. Operational Exceptions
        long activeQuarantines = quarantineRecordRepository.countByRemediationStatus(ReferralRemediationStatus.UNRESOLVED);
        long attributionConflicts = attributionConflictRepository.countByStatus(ConflictStatus.PENDING_REVIEW);
        long recoveryCases = recoveryCaseRepository.countByRecoveryState(CreditRedemptionRecoveryState.FAILED)
                + recoveryCaseRepository.countByRecoveryState(CreditRedemptionRecoveryState.MANUAL_REVIEW_REQUIRED)
                + recoveryCaseRepository.countByRecoveryState(CreditRedemptionRecoveryState.RETRY_PENDING);

        long totalExceptions = activeQuarantines + attributionConflicts + recoveryCases;
        String systemHealth = totalExceptions == 0 ? "HEALTHY" : (totalExceptions <= 5 ? "DEGRADED" : "ATTENTION_REQUIRED");

        SuperAdminReferralOverviewDto.OperationalExceptionsSummaryDto operationalExceptions =
                SuperAdminReferralOverviewDto.OperationalExceptionsSummaryDto.builder()
                        .activeQuarantines(activeQuarantines)
                        .attributionConflicts(attributionConflicts)
                        .redemptionRecoveryCases(recoveryCases)
                        .totalExceptionsCount(totalExceptions)
                        .systemHealth(systemHealth)
                        .build();

        // 7. Navigation Quick Links
        List<SuperAdminReferralOverviewDto.AdminQuickLinkDto> quickLinks = buildQuickLinks();

        return SuperAdminReferralOverviewDto.builder()
                .referralMetrics(referralMetrics)
                .campaignMetrics(campaignMetrics)
                .financialMetrics(financialMetrics)
                .rewardEligibilityMetrics(rewardEligibilityMetrics)
                .pipelineOutcomes(pipelineOutcomes)
                .operationalExceptions(operationalExceptions)
                .quickLinks(quickLinks)
                .filterWindow(SuperAdminReferralOverviewDto.DateRangeFilterDto.builder()
                        .startDate(range.start())
                        .endDate(range.end())
                        .preset(range.preset())
                        .build())
                .generatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    public List<ReferralTrendPointDto> getActivityTrends(LocalDateTime startDate, LocalDateTime endDate, Integer days) {
        int windowDays = (days != null && days > 0) ? days : 30;
        ResolvedDateRange range = (startDate != null && endDate != null)
                ? new ResolvedDateRange(startDate, endDate, "custom")
                : resolveDateRange(null, null, windowDays + "d");

        LocalDate cur = range.start().toLocalDate();
        LocalDate endLimit = range.end().toLocalDate();

        List<ReferralTrendPointDto> points = new ArrayList<>();
        while (!cur.isAfter(endLimit)) {
            LocalDateTime dayStart = cur.atStartOfDay();
            LocalDateTime dayEnd = cur.atTime(LocalTime.MAX);

            long referralCount = referralSubmissionRepository.countBySubmittedAtBetween(dayStart, dayEnd);
            BigDecimal credits = safeBigDecimal(ledgerTransactionRepository.sumQuantityByTransactionTypeAndCreatedAtBetween(
                    HirrCreditTransactionType.REFERRAL_CREDIT_AWARD, dayStart, dayEnd));
            long hired = referralSubmissionRepository.countByLifecycleStatusAndSubmittedAtBetween(
                    ReferralLifecycleState.COMPLETED, dayStart, dayEnd);

            points.add(ReferralTrendPointDto.builder()
                    .date(cur)
                    .referralCount(referralCount)
                    .creditsIssued(credits)
                    .hiredCount(hired)
                    .build());

            cur = cur.plusDays(1);
        }

        return points;
    }

    @Override
    public ReferralLifecycleBreakdownDto getLifecycleBreakdown() {
        long totalReferrals = referralSubmissionRepository.count();

        // Map status counts
        Map<ReferralStatus, Long> statusCounts = new EnumMap<>(ReferralStatus.class);
        List<Object[]> rawStatus = referralSubmissionRepository.countGroupedBySubmissionStatus();
        for (Object[] row : rawStatus) {
            if (row[0] instanceof ReferralStatus s && row[1] instanceof Number n) {
                statusCounts.put(s, n.longValue());
            }
        }

        List<ReferralLifecycleBreakdownDto.StatusCountDto> statusBreakdown = Arrays.stream(ReferralStatus.values())
                .map(status -> {
                    long count = statusCounts.getOrDefault(status, 0L);
                    double pct = totalReferrals > 0
                            ? BigDecimal.valueOf((double) count / totalReferrals * 100.0)
                            .setScale(1, RoundingMode.HALF_UP).doubleValue()
                            : 0.0;
                    return ReferralLifecycleBreakdownDto.StatusCountDto.builder()
                            .status(status.name())
                            .displayName(formatEnumDisplayName(status.name()))
                            .count(count)
                            .percentage(pct)
                            .build();
                })
                .collect(Collectors.toList());

        // Map lifecycle counts
        Map<ReferralLifecycleState, Long> lifecycleCounts = new EnumMap<>(ReferralLifecycleState.class);
        List<Object[]> rawLifecycle = referralSubmissionRepository.countGroupedByLifecycleStatus();
        for (Object[] row : rawLifecycle) {
            if (row[0] instanceof ReferralLifecycleState s && row[1] instanceof Number n) {
                lifecycleCounts.put(s, n.longValue());
            }
        }

        List<ReferralLifecycleBreakdownDto.LifecycleCountDto> lifecycleBreakdown = Arrays.stream(ReferralLifecycleState.values())
                .map(state -> {
                    long count = lifecycleCounts.getOrDefault(state, 0L);
                    double pct = totalReferrals > 0
                            ? BigDecimal.valueOf((double) count / totalReferrals * 100.0)
                            .setScale(1, RoundingMode.HALF_UP).doubleValue()
                            : 0.0;
                    return ReferralLifecycleBreakdownDto.LifecycleCountDto.builder()
                            .lifecycleState(state.name())
                            .displayName(formatEnumDisplayName(state.name()))
                            .count(count)
                            .percentage(pct)
                            .terminal(state.isTerminal())
                            .build();
                })
                .collect(Collectors.toList());

        return ReferralLifecycleBreakdownDto.builder()
                .totalReferrals(totalReferrals)
                .statusBreakdown(statusBreakdown)
                .lifecycleBreakdown(lifecycleBreakdown)
                .build();
    }

    @Override
    public SuperAdminCampaignSummaryDto getCampaignSummary() {
        long totalCampaigns = referralCampaignRepository.count();
        long activeCampaigns = referralCampaignRepository.countByStatus(ReferralCampaignStatus.ACTIVE);
        long draftCampaigns = referralCampaignRepository.countByStatus(ReferralCampaignStatus.DRAFT);
        long pausedCampaigns = referralCampaignRepository.countByStatus(ReferralCampaignStatus.PAUSED);
        long closedCampaigns = referralCampaignRepository.countByStatus(ReferralCampaignStatus.CLOSED);

        Map<String, Long> statusDistribution = new LinkedHashMap<>();
        for (ReferralCampaignStatus status : ReferralCampaignStatus.values()) {
            statusDistribution.put(status.name(), referralCampaignRepository.countByStatus(status));
        }

        // Top campaigns by referral volume
        List<SuperAdminCampaignSummaryDto.TopCampaignItemDto> topCampaigns = new ArrayList<>();
        List<Object[]> groupedCampaigns = referralSubmissionRepository.countGroupedByCampaignId();
        int limit = Math.min(5, groupedCampaigns.size());
        for (int i = 0; i < limit; i++) {
            Object[] row = groupedCampaigns.get(i);
            if (row[0] instanceof Long campaignId && row[1] instanceof Number count) {
                referralCampaignRepository.findById(campaignId).ifPresent(c -> {
                    topCampaigns.add(SuperAdminCampaignSummaryDto.TopCampaignItemDto.builder()
                            .campaignId(c.getId())
                            .campaignCode(c.getCampaignCode())
                            .name(c.getName())
                            .companyId(c.getCompanyId())
                            .status(c.getStatus().name())
                            .creditReward(c.getDefaultCreditReward() != null ? c.getDefaultCreditReward() : BigDecimal.ZERO)
                            .referralCount(count.longValue())
                            .build());
                });
            }
        }

        // Average bounty
        BigDecimal avgReward = BigDecimal.ZERO;
        List<ReferralCampaignEntity> allCampaigns = referralCampaignRepository.findAll();
        if (!allCampaigns.isEmpty()) {
            BigDecimal sum = allCampaigns.stream()
                    .map(c -> c.getDefaultCreditReward() != null ? c.getDefaultCreditReward() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            avgReward = sum.divide(BigDecimal.valueOf(allCampaigns.size()), 2, RoundingMode.HALF_UP);
        }

        return SuperAdminCampaignSummaryDto.builder()
                .totalCampaigns(totalCampaigns)
                .activeCampaigns(activeCampaigns)
                .draftCampaigns(draftCampaigns)
                .pausedCampaigns(pausedCampaigns)
                .closedCampaigns(closedCampaigns)
                .averageCreditReward(avgReward)
                .statusDistribution(statusDistribution)
                .topCampaigns(topCampaigns)
                .build();
    }

    @Override
    public CreditLedgerSummaryDto getCreditLedgerSummary(LocalDateTime startDate, LocalDateTime endDate) {
        ResolvedDateRange range = (startDate != null && endDate != null)
                ? new ResolvedDateRange(startDate, endDate, "custom")
                : resolveDateRange(null, null, "all");

        List<Object[]> typeSums = range.start() != null
                ? ledgerTransactionRepository.sumQuantityAndCountGroupedByTransactionTypeAndCreatedAtBetween(range.start(), range.end())
                : ledgerTransactionRepository.sumQuantityAndCountGroupedByTransactionType();

        Map<HirrCreditTransactionType, QuantityAndCount> breakdownMap = new EnumMap<>(HirrCreditTransactionType.class);
        for (Object[] row : typeSums) {
            if (row[0] instanceof HirrCreditTransactionType type && row[1] instanceof BigDecimal qty && row[2] instanceof Number count) {
                breakdownMap.put(type, new QuantityAndCount(qty, count.longValue()));
            }
        }

        List<CreditLedgerSummaryDto.TransactionTypeBreakdownDto> breakdownList = new ArrayList<>();
        BigDecimal totalAwarded = BigDecimal.ZERO;
        BigDecimal totalMatured = BigDecimal.ZERO;
        BigDecimal totalReserved = BigDecimal.ZERO;
        BigDecimal totalConsumed = BigDecimal.ZERO;
        BigDecimal totalExpired = BigDecimal.ZERO;
        BigDecimal totalReversed = BigDecimal.ZERO;
        long totalTransactionsCount = 0;

        for (HirrCreditTransactionType type : HirrCreditTransactionType.values()) {
            QuantityAndCount qc = breakdownMap.getOrDefault(type, new QuantityAndCount(BigDecimal.ZERO, 0L));
            breakdownList.add(CreditLedgerSummaryDto.TransactionTypeBreakdownDto.builder()
                    .transactionType(type.name())
                    .displayName(formatEnumDisplayName(type.name()))
                    .totalQuantity(qc.quantity())
                    .count(qc.count())
                    .balanceIncreasing(type.isIncreasesAvailableBalance())
                    .build());

            totalTransactionsCount += qc.count();

            switch (type) {
                case REFERRAL_CREDIT_AWARD -> totalAwarded = totalAwarded.add(qc.quantity());
                case CREDIT_MATURATION -> totalMatured = totalMatured.add(qc.quantity());
                case CREDIT_RESERVATION -> totalReserved = totalReserved.add(qc.quantity());
                case CREDIT_CONSUMPTION -> totalConsumed = totalConsumed.add(qc.quantity());
                case CREDIT_EXPIRATION -> totalExpired = totalExpired.add(qc.quantity());
                case REWARD_REVERSAL -> totalReversed = totalReversed.add(qc.quantity());
                default -> { }
            }
        }

        BigDecimal netCirculatingCredits = totalAwarded
                .subtract(totalConsumed)
                .subtract(totalExpired)
                .subtract(totalReversed);

        if (netCirculatingCredits.compareTo(BigDecimal.ZERO) < 0) {
            netCirculatingCredits = BigDecimal.ZERO;
        }

        return CreditLedgerSummaryDto.builder()
                .totalCreditsAwarded(totalAwarded)
                .totalCreditsMatured(totalMatured)
                .totalCreditsReserved(totalReserved)
                .totalCreditsConsumed(totalConsumed)
                .totalCreditsExpired(totalExpired)
                .totalCreditsReversed(totalReversed)
                .netCirculatingCredits(netCirculatingCredits)
                .totalTransactionsCount(totalTransactionsCount)
                .unit(CREDIT_UNIT)
                .breakdownByType(breakdownList)
                .build();
    }

    @Override
    public OperationalExceptionsDetailDto getOperationalExceptions() {
        long activeQuarantines = quarantineRecordRepository.countByRemediationStatus(ReferralRemediationStatus.UNRESOLVED);
        long pendingConflicts = attributionConflictRepository.countByStatus(ConflictStatus.PENDING_REVIEW);
        long recoveryCases = recoveryCaseRepository.countByRecoveryState(CreditRedemptionRecoveryState.FAILED)
                + recoveryCaseRepository.countByRecoveryState(CreditRedemptionRecoveryState.MANUAL_REVIEW_REQUIRED)
                + recoveryCaseRepository.countByRecoveryState(CreditRedemptionRecoveryState.RETRY_PENDING);

        long totalExceptions = activeQuarantines + pendingConflicts + recoveryCases;
        String systemHealth = totalExceptions == 0 ? "HEALTHY" : (totalExceptions <= 5 ? "DEGRADED" : "ATTENTION_REQUIRED");

        // 1. Recent quarantines (anonymized, data minimized)
        List<OperationalExceptionsDetailDto.QuarantineSummaryItemDto> recentQuarantines =
                quarantineRecordRepository.findByRemediationStatus(
                                ReferralRemediationStatus.UNRESOLVED, PageRequest.of(0, 10, Sort.by("quarantinedAt").descending()))
                        .map(q -> OperationalExceptionsDetailDto.QuarantineSummaryItemDto.builder()
                                .id(q.getId())
                                .quarantineUuid(q.getQuarantineUuid())
                                .entityType(q.getEntityType())
                                .recordId(q.getRecordId())
                                .companyId(q.getCompanyId())
                                .defectCategory(q.getDefectCategory() != null ? q.getDefectCategory().name() : null)
                                .defectDescription(q.getDefectDescription())
                                .remediationStatus(q.getRemediationStatus().name())
                                .quarantinedAt(q.getQuarantinedAt())
                                .build())
                        .getContent();

        // 2. Recent conflicts (anonymized, data minimized)
        List<OperationalExceptionsDetailDto.ConflictSummaryItemDto> recentConflicts =
                attributionConflictRepository.findAll(PageRequest.of(0, 10, Sort.by("id").descending()))
                        .map(c -> OperationalExceptionsDetailDto.ConflictSummaryItemDto.builder()
                                .id(c.getId())
                                .companyId(c.getCompanyId())
                                .campaignId(c.getCampaignId())
                                .jobId(c.getJobId())
                                .conflictClassification(c.getConflictClassification() != null ? c.getConflictClassification().name() : null)
                                .status(c.getStatus() != null ? c.getStatus().name() : null)
                                .createdAt(LocalDateTime.now()) // Safe fallback
                                .build())
                        .getContent();

        // 3. Recent recovery cases (anonymized, data minimized)
        List<OperationalExceptionsDetailDto.RecoveryCaseSummaryItemDto> recentRecoveryCases =
                recoveryCaseRepository.findAll(PageRequest.of(0, 10, Sort.by("id").descending()))
                        .map(r -> OperationalExceptionsDetailDto.RecoveryCaseSummaryItemDto.builder()
                                .id(r.getId())
                                .caseReference(r.getCaseReference())
                                .workflowType(r.getWorkflowType() != null ? r.getWorkflowType().name() : null)
                                .recoveryState(r.getRecoveryState() != null ? r.getRecoveryState().name() : null)
                                .expectedCredits(r.getExpectedCredits() != null ? r.getExpectedCredits() : BigDecimal.ZERO)
                                .failureClassification(r.getFailureClassification() != null ? r.getFailureClassification().name() : null)
                                .updatedAt(LocalDateTime.now())
                                .build())
                        .getContent();

        return OperationalExceptionsDetailDto.builder()
                .activeQuarantinesCount(activeQuarantines)
                .pendingConflictsCount(pendingConflicts)
                .activeRecoveryCasesCount(recoveryCases)
                .totalExceptionsCount(totalExceptions)
                .systemHealth(systemHealth)
                .recentQuarantines(recentQuarantines)
                .recentConflicts(recentConflicts)
                .recentRecoveryCases(recentRecoveryCases)
                .build();
    }

    private long countActiveInPipeline() {
        return referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.SUBMITTED)
                + referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.PENDING_CANDIDATE_ACTION)
                + referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.CANDIDATE_ACCEPTED)
                + referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.ELIGIBILITY_PENDING)
                + referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.ELIGIBLE)
                + referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.APPLICATION_LINKED)
                + referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.IN_RECRUITMENT)
                + referralSubmissionRepository.countByLifecycleStatus(ReferralLifecycleState.REQUIRES_REVIEW);
    }

    private List<SuperAdminReferralOverviewDto.AdminQuickLinkDto> buildQuickLinks() {
        return List.of(
                SuperAdminReferralOverviewDto.AdminQuickLinkDto.builder()
                        .title("Referral Review Queue")
                        .description("Inspect pending referral submissions, evaluate candidate profiles, and approve/disqualify")
                        .path("/app/admin/referral/review-queue.html")
                        .category("OPERATIONS")
                        .icon("clipboard-check")
                        .build(),
                SuperAdminReferralOverviewDto.AdminQuickLinkDto.builder()
                        .title("Campaign Management")
                        .description("Manage company referral campaigns, bounty rules, and tier allocations")
                        .path("/app/admin/referral/campaigns.html")
                        .category("CAMPAIGNS")
                        .icon("megaphone")
                        .build(),
                SuperAdminReferralOverviewDto.AdminQuickLinkDto.builder()
                        .title("Credits & Ledger Audit")
                        .description("Inspect immutable double-entry credit ledger, audit trails, and payouts")
                        .path("/app/admin/referral/payouts.html")
                        .category("FINANCIAL")
                        .icon("coins")
                        .build(),
                SuperAdminReferralOverviewDto.AdminQuickLinkDto.builder()
                        .title("Budget & Bounty Analytics")
                        .description("Monitor referral budget consumption, forecasting, and ROI")
                        .path("/app/admin/referral/budget.html")
                        .category("ANALYTICS")
                        .icon("chart-bar")
                        .build(),
                SuperAdminReferralOverviewDto.AdminQuickLinkDto.builder()
                        .title("Attribution Conflicts")
                        .description("Review and arbitrate multi-channel candidate attribution conflicts")
                        .path("/app/admin/referral/conflicts.html")
                        .category("GOVERNANCE")
                        .icon("scale")
                        .build(),
                SuperAdminReferralOverviewDto.AdminQuickLinkDto.builder()
                        .title("Global Referral Policies & Reward Governance")
                        .description("Configure centralized referral policies, credit reward matrix, and rule lifecycles")
                        .path("/app/superadmin/referrals/policies/")
                        .category("GOVERNANCE")
                        .icon("sliders")
                        .build(),
                SuperAdminReferralOverviewDto.AdminQuickLinkDto.builder()
                        .title("Fraud & Risk Investigation Console")
                        .description("Review flagged anomalies, inspect defensible evidence dossiers, and adjudicate cases")
                        .path("/app/superadmin/referrals/investigations/")
                        .category("SECURITY")
                        .icon("shield-alert")
                        .build(),
                SuperAdminReferralOverviewDto.AdminQuickLinkDto.builder()
                        .title("Referral Architecture Readiness")
                        .description("View module roadmap, system integration health, and diagnostics")
                        .path("/app/admin/referral/readiness.html")
                        .category("SYSTEM")
                        .icon("server")
                        .build()
        );
    }

    private ResolvedDateRange resolveDateRange(LocalDateTime startDate, LocalDateTime endDate, String preset) {
        LocalDateTime now = LocalDateTime.now();
        if (startDate != null && endDate != null) {
            return new ResolvedDateRange(startDate, endDate, "custom");
        }
        if ("7d".equalsIgnoreCase(preset)) {
            return new ResolvedDateRange(now.minusDays(7), now, "7d");
        }
        if ("90d".equalsIgnoreCase(preset)) {
            return new ResolvedDateRange(now.minusDays(90), now, "90d");
        }
        if ("all".equalsIgnoreCase(preset)) {
            return new ResolvedDateRange(null, now, "all");
        }
        // Default to 30 days
        return new ResolvedDateRange(now.minusDays(30), now, "30d");
    }

    private BigDecimal safeBigDecimal(BigDecimal val) {
        return val != null ? val : BigDecimal.ZERO;
    }

    private String formatEnumDisplayName(String enumName) {
        if (enumName == null) return "";
        return Arrays.stream(enumName.split("_"))
                .map(word -> word.isEmpty() ? "" : word.substring(0, 1).toUpperCase() + word.substring(1).toLowerCase())
                .collect(Collectors.joining(" "));
    }

    private record ResolvedDateRange(LocalDateTime start, LocalDateTime end, String preset) {}
    private record QuantityAndCount(BigDecimal quantity, long count) {}
}

