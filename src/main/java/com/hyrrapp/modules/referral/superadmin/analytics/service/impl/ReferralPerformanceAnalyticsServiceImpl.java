package com.hyrrapp.modules.referral.superadmin.analytics.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditLedgerTransactionEntity;
import com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditTransactionType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditWalletStatus;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditLedgerTransactionRepository;
import com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.ReferralStatus;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.superadmin.analytics.dto.*;
import com.hyrrapp.modules.referral.superadmin.analytics.service.ReferralPerformanceAnalyticsService;
import com.hyrrapp.modules.referral.superadmin.audit.util.CsvComplianceExportUtil;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Implementation of Module 89: Referral Performance Analytics & Enterprise Reporting Dashboard.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralPerformanceAnalyticsServiceImpl implements ReferralPerformanceAnalyticsService {

    private final ReferralSubmissionRepository referralSubmissionRepository;
    private final ReferralCampaignRepository referralCampaignRepository;
    private final ReferralCreditAwardRecordRepository creditAwardRecordRepository;
    private final HirrCreditLedgerTransactionRepository ledgerTransactionRepository;
    private final HirrCreditAccountPositionRepository accountPositionRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public ReferralAnalyticsOverviewDto getOverview(Authentication auth, ReferralAnalyticsFilterRequest filter) {
        validateTenantAccess(auth, filter);

        List<ReferralSubmissionEntity> submissions = getFilteredSubmissions(filter);
        long totalReferrals = submissions.size();

        long applicationsLinked = submissions.stream()
                .filter(s -> s.getJobApplicationId() != null || s.getLifecycleStatus() == ReferralLifecycleState.APPLICATION_LINKED)
                .count();

        long qualified = submissions.stream()
                .filter(this::isSubmissionQualified)
                .count();

        long hired = submissions.stream()
                .filter(this::isSubmissionHired)
                .count();

        List<ReferralCreditAwardRecordEntity> awards = getFilteredCreditAwards(filter);
        long rewardsIssued = awards.size();

        BigDecimal totalCreditsAwarded = awards.stream()
                .map(ReferralCreditAwardRecordEntity::getCreditQuantity)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalCreditsRedeemed = getSumOfRedeemedCredits(filter);

        long activeCampaigns = getActiveCampaignsCount(filter);

        double conversionRate = calculatePercentage(hired, totalReferrals);
        double qualificationRate = calculatePercentage(qualified, totalReferrals);
        double appLinkRate = calculatePercentage(applicationsLinked, totalReferrals);
        double rewardRate = calculatePercentage(rewardsIssued, hired > 0 ? hired : (qualified > 0 ? qualified : totalReferrals));

        Double avgTimeToQualify = calculateAverageDurationDays(submissions, true);
        Double avgTimeToHire = calculateAverageDurationDays(submissions, false);
        Double avgTimeToReward = calculateAverageTimeToRewardDays(awards, submissions);

        return ReferralAnalyticsOverviewDto.builder()
                .totalReferrals(totalReferrals)
                .totalApplicationsLinked(applicationsLinked)
                .totalQualified(qualified)
                .totalHired(hired)
                .totalRewardsIssued(rewardsIssued)
                .totalCreditsAwarded(totalCreditsAwarded)
                .totalCreditsRedeemed(totalCreditsRedeemed)
                .activeCampaigns(activeCampaigns)
                .overallConversionRate(conversionRate)
                .qualificationRate(qualificationRate)
                .applicationLinkRate(appLinkRate)
                .rewardRate(rewardRate)
                .averageTimeToQualifyDays(avgTimeToQualify)
                .averageTimeToHireDays(avgTimeToHire)
                .averageTimeToRewardDays(avgTimeToReward)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralConversionFunnelDto getConversionFunnel(Authentication auth, ReferralAnalyticsFilterRequest filter) {
        validateTenantAccess(auth, filter);

        List<ReferralSubmissionEntity> submissions = getFilteredSubmissions(filter);
        long totalSubmitted = submissions.size();

        long totalAppLinked = submissions.stream()
                .filter(s -> s.getJobApplicationId() != null || s.getLifecycleStatus() == ReferralLifecycleState.APPLICATION_LINKED)
                .count();

        long totalQualified = submissions.stream()
                .filter(this::isSubmissionQualified)
                .count();

        long totalHired = submissions.stream()
                .filter(this::isSubmissionHired)
                .count();

        List<ReferralCreditAwardRecordEntity> awards = getFilteredCreditAwards(filter);
        long totalRewarded = awards.size();

        List<ReferralFunnelStageDto> stages = new ArrayList<>();

        // Stage 1: Submitted
        stages.add(ReferralFunnelStageDto.builder()
                .stageOrder(1)
                .stageName("SUBMITTED")
                .stageDisplayName("Referral Submitted")
                .count(totalSubmitted)
                .conversionRateFromTotal(totalSubmitted > 0 ? 100.0 : 0.0)
                .conversionRateFromPrevious(100.0)
                .dropOffCount(0)
                .dropOffRate(0.0)
                .averageStageTransitDays(0.0)
                .build());

        // Stage 2: Application Linked
        long dropAfterSubmitted = Math.max(0, totalSubmitted - totalAppLinked);
        stages.add(ReferralFunnelStageDto.builder()
                .stageOrder(2)
                .stageName("APPLICATION_LINKED")
                .stageDisplayName("Application Linked")
                .count(totalAppLinked)
                .conversionRateFromTotal(calculatePercentage(totalAppLinked, totalSubmitted))
                .conversionRateFromPrevious(calculatePercentage(totalAppLinked, totalSubmitted))
                .dropOffCount(dropAfterSubmitted)
                .dropOffRate(calculatePercentage(dropAfterSubmitted, totalSubmitted))
                .averageStageTransitDays(calculateAverageAppTransitDays(submissions))
                .build());

        // Stage 3: Qualified
        long dropAfterAppLinked = Math.max(0, totalAppLinked - totalQualified);
        stages.add(ReferralFunnelStageDto.builder()
                .stageOrder(3)
                .stageName("QUALIFIED")
                .stageDisplayName("Candidate Qualified")
                .count(totalQualified)
                .conversionRateFromTotal(calculatePercentage(totalQualified, totalSubmitted))
                .conversionRateFromPrevious(calculatePercentage(totalQualified, totalAppLinked))
                .dropOffCount(dropAfterAppLinked)
                .dropOffRate(calculatePercentage(dropAfterAppLinked, totalAppLinked))
                .averageStageTransitDays(calculateAverageDurationDays(submissions, true))
                .build());

        // Stage 4: Hired
        long dropAfterQualified = Math.max(0, totalQualified - totalHired);
        stages.add(ReferralFunnelStageDto.builder()
                .stageOrder(4)
                .stageName("HIRED")
                .stageDisplayName("Placement Completed / Hired")
                .count(totalHired)
                .conversionRateFromTotal(calculatePercentage(totalHired, totalSubmitted))
                .conversionRateFromPrevious(calculatePercentage(totalHired, totalQualified))
                .dropOffCount(dropAfterQualified)
                .dropOffRate(calculatePercentage(dropAfterQualified, totalQualified))
                .averageStageTransitDays(calculateAverageDurationDays(submissions, false))
                .build());

        // Stage 5: Rewarded
        long dropAfterHired = Math.max(0, totalHired - totalRewarded);
        stages.add(ReferralFunnelStageDto.builder()
                .stageOrder(5)
                .stageName("REWARDED")
                .stageDisplayName("Credit Reward Issued")
                .count(totalRewarded)
                .conversionRateFromTotal(calculatePercentage(totalRewarded, totalSubmitted))
                .conversionRateFromPrevious(calculatePercentage(totalRewarded, totalHired > 0 ? totalHired : totalQualified))
                .dropOffCount(dropAfterHired)
                .dropOffRate(calculatePercentage(dropAfterHired, totalHired > 0 ? totalHired : totalQualified))
                .averageStageTransitDays(calculateAverageTimeToRewardDays(awards, submissions))
                .build());

        return ReferralConversionFunnelDto.builder()
                .stages(stages)
                .totalSubmissions(totalSubmitted)
                .totalHired(totalHired)
                .overallFunnelConversionRate(calculatePercentage(totalHired, totalSubmitted))
                .totalRewardsIssued(totalRewarded)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralStatusDistributionDto getStatusDistribution(Authentication auth, ReferralAnalyticsFilterRequest filter) {
        validateTenantAccess(auth, filter);

        List<ReferralSubmissionEntity> submissions = getFilteredSubmissions(filter);
        long total = submissions.size();

        Map<ReferralStatus, Long> statusCounts = submissions.stream()
                .collect(Collectors.groupingBy(ReferralSubmissionEntity::getSubmissionStatus, Collectors.counting()));

        List<StatusDistributionItemDto> statusItems = new ArrayList<>();
        for (ReferralStatus status : ReferralStatus.values()) {
            long count = statusCounts.getOrDefault(status, 0L);
            statusItems.add(StatusDistributionItemDto.builder()
                    .statusCode(status.name())
                    .displayName(formatStatusDisplayName(status.name()))
                    .count(count)
                    .percentage(calculatePercentage(count, total))
                    .build());
        }

        Map<ReferralLifecycleState, Long> lifecycleCounts = submissions.stream()
                .collect(Collectors.groupingBy(ReferralSubmissionEntity::getLifecycleStatus, Collectors.counting()));

        List<StatusDistributionItemDto> lifecycleItems = new ArrayList<>();
        for (ReferralLifecycleState state : ReferralLifecycleState.values()) {
            long count = lifecycleCounts.getOrDefault(state, 0L);
            lifecycleItems.add(StatusDistributionItemDto.builder()
                    .statusCode(state.name())
                    .displayName(formatStatusDisplayName(state.name()))
                    .count(count)
                    .percentage(calculatePercentage(count, total))
                    .build());
        }

        return ReferralStatusDistributionDto.builder()
                .totalReferrals(total)
                .statusBreakdown(statusItems)
                .lifecycleBreakdown(lifecycleItems)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralPerformanceTrendDto getTrends(Authentication auth, ReferralAnalyticsFilterRequest filter) {
        validateTenantAccess(auth, filter);

        List<ReferralSubmissionEntity> submissions = getFilteredSubmissions(filter);
        List<ReferralCreditAwardRecordEntity> awards = getFilteredCreditAwards(filter);

        String interval = filter != null && filter.getInterval() != null ? filter.getInterval().toUpperCase() : "DAILY";

        // Determine date range: default to last 30 days if null
        LocalDateTime start = filter != null && filter.getStartDate() != null ? filter.getStartDate() : LocalDateTime.now().minusDays(30);
        LocalDateTime end = filter != null && filter.getEndDate() != null ? filter.getEndDate() : LocalDateTime.now();

        List<TrendPointDto> points = buildTrendBuckets(submissions, awards, start, end, interval);

        return ReferralPerformanceTrendDto.builder()
                .interval(interval)
                .totalPeriods(points.size())
                .points(points)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CampaignPerformanceDto> getCampaignPerformance(Authentication auth, ReferralAnalyticsFilterRequest filter, Pageable pageable) {
        validateTenantAccess(auth, filter);

        Specification<ReferralCampaignEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (filter != null) {
                if (filter.getCompanyId() != null) {
                    predicates.add(cb.equal(root.get("companyId"), filter.getCompanyId()));
                }
                if (filter.getCampaignId() != null) {
                    predicates.add(cb.equal(root.get("id"), filter.getCampaignId()));
                }
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<ReferralCampaignEntity> campaignsPage = referralCampaignRepository.findAll(spec, pageable);
        Map<Long, String> companyNames = new HashMap<>();

        List<CampaignPerformanceDto> dtos = campaignsPage.getContent().stream().map(campaign -> {
            Long cId = campaign.getId();
            Long compId = campaign.getCompanyId();

            String compName = companyNames.computeIfAbsent(compId, id ->
                    companyRepository.findById(id).map(Company::getName).orElse("Company #" + id));

            List<ReferralSubmissionEntity> subs = referralSubmissionRepository.findByCampaignId(cId);
            long total = subs.size();
            long linked = subs.stream().filter(s -> s.getJobApplicationId() != null || s.getLifecycleStatus() == ReferralLifecycleState.APPLICATION_LINKED).count();
            long qualified = subs.stream().filter(this::isSubmissionQualified).count();
            long hired = subs.stream().filter(this::isSubmissionHired).count();
            double convRate = calculatePercentage(hired, total);

            List<ReferralCreditAwardRecordEntity> awards = creditAwardRecordRepository.findAll((root, query, cb) ->
                    cb.equal(root.get("campaignId"), cId));

            BigDecimal totalCredits = awards.stream()
                    .map(ReferralCreditAwardRecordEntity::getCreditQuantity)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            return CampaignPerformanceDto.builder()
                    .campaignId(cId)
                    .campaignName(campaign.getName())
                    .campaignCode(campaign.getCampaignCode())
                    .companyId(compId)
                    .companyName(compName)
                    .status(campaign.getStatus() != null ? campaign.getStatus().name() : "DRAFT")
                    .totalReferrals(total)
                    .applicationsLinked(linked)
                    .qualifiedReferrals(qualified)
                    .hiredReferrals(hired)
                    .conversionRate(convRate)
                    .totalCreditsRewarded(totalCredits)
                    .defaultCreditReward(campaign.getDefaultCreditReward() != null ? campaign.getDefaultCreditReward() : BigDecimal.ZERO)
                    .maxCreditRewardCap(campaign.getMaxCreditRewardCap())
                    .startDate(campaign.getStartDate())
                    .endDate(campaign.getEndDate())
                    .build();
        }).collect(Collectors.toList());

        return new PageImpl<>(dtos, pageable, campaignsPage.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferrerPerformanceDto> getReferrerPerformance(Authentication auth, ReferralAnalyticsFilterRequest filter, Pageable pageable) {
        validateTenantAccess(auth, filter);

        List<ReferralSubmissionEntity> submissions = getFilteredSubmissions(filter);

        Map<Long, List<ReferralSubmissionEntity>> byReferrer = submissions.stream()
                .filter(s -> s.getReferrerUserId() != null)
                .collect(Collectors.groupingBy(ReferralSubmissionEntity::getReferrerUserId));

        List<ReferrerPerformanceDto> allReferrers = byReferrer.entrySet().stream().map(entry -> {
            Long userId = entry.getKey();
            List<ReferralSubmissionEntity> userSubs = entry.getValue();

            long total = userSubs.size();
            long linked = userSubs.stream().filter(s -> s.getJobApplicationId() != null || s.getLifecycleStatus() == ReferralLifecycleState.APPLICATION_LINKED).count();
            long qualified = userSubs.stream().filter(this::isSubmissionQualified).count();
            long hired = userSubs.stream().filter(this::isSubmissionHired).count();
            double convRate = calculatePercentage(hired, total);

            LocalDateTime firstDate = userSubs.stream()
                    .map(ReferralSubmissionEntity::getCreatedAt)
                    .filter(Objects::nonNull)
                    .min(LocalDateTime::compareTo)
                    .orElse(null);

            LocalDateTime lastDate = userSubs.stream()
                    .map(ReferralSubmissionEntity::getCreatedAt)
                    .filter(Objects::nonNull)
                    .max(LocalDateTime::compareTo)
                    .orElse(null);

            // Calculate total credits awarded to this referrer
            List<ReferralCreditAwardRecordEntity> awards = creditAwardRecordRepository.findAll((root, query, cb) ->
                    cb.equal(root.get("referrerUserId"), userId));

            BigDecimal creditsEarned = awards.stream()
                    .map(ReferralCreditAwardRecordEntity::getCreditQuantity)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            // Mask PII
            String maskedName = "User #" + userId;
            String maskedEmail = "user" + userId + "@hyrrapp.internal";
            Optional<User> userOpt = userRepository.findById(userId);
            if (userOpt.isPresent()) {
                User u = userOpt.get();
                maskedName = maskName(u.getFirstName(), u.getLastName(), userId);
                maskedEmail = maskEmail(u.getEmail());
            }

            return ReferrerPerformanceDto.builder()
                    .referrerUserId(userId)
                    .maskedReferrerName(maskedName)
                    .maskedReferrerEmail(maskedEmail)
                    .totalReferrals(total)
                    .applicationsLinked(linked)
                    .qualifiedReferrals(qualified)
                    .hiredReferrals(hired)
                    .conversionRate(convRate)
                    .totalCreditsEarned(creditsEarned)
                    .firstReferralDate(firstDate)
                    .lastReferralDate(lastDate)
                    .build();
        }).sorted(Comparator.comparingLong(ReferrerPerformanceDto::getTotalReferrals).reversed()
                .thenComparing(ReferrerPerformanceDto::getTotalCreditsEarned, Comparator.reverseOrder()))
                .collect(Collectors.toList());

        // Apply in-memory paging for grouped referrer results
        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), allReferrers.size());
        List<ReferrerPerformanceDto> pageContent = start <= end ? allReferrers.subList(start, end) : Collections.emptyList();

        return new PageImpl<>(pageContent, pageable, allReferrers.size());
    }

    @Override
    @Transactional(readOnly = true)
    public HirrCreditsAnalyticsDto getCreditAnalytics(Authentication auth, ReferralAnalyticsFilterRequest filter) {
        validateTenantAccess(auth, filter);

        Long companyId = filter != null ? filter.getCompanyId() : null;
        LocalDateTime start = filter != null ? filter.getStartDate() : null;
        LocalDateTime end = filter != null ? filter.getEndDate() : null;

        // Query transactions
        Specification<HirrCreditLedgerTransactionEntity> txSpec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (companyId != null) {
                predicates.add(cb.equal(root.get("companyId"), companyId));
            }
            if (start != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), start));
            }
            if (end != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), end));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        List<HirrCreditLedgerTransactionEntity> transactions = ledgerTransactionRepository.findAll(txSpec);

        BigDecimal awarded = BigDecimal.ZERO;
        BigDecimal redeemed = BigDecimal.ZERO;
        BigDecimal reserved = BigDecimal.ZERO;
        BigDecimal released = BigDecimal.ZERO;
        BigDecimal expired = BigDecimal.ZERO;
        BigDecimal reversed = BigDecimal.ZERO;
        BigDecimal adjusted = BigDecimal.ZERO;

        for (HirrCreditLedgerTransactionEntity tx : transactions) {
            BigDecimal qty = tx.getCreditQuantity() != null ? tx.getCreditQuantity() : BigDecimal.ZERO;
            if (tx.getTransactionType() == null) continue;

            switch (tx.getTransactionType()) {
                case REFERRAL_CREDIT_AWARD, PROMOTIONAL_CREDIT_AWARD, CREDIT_MATURATION -> awarded = awarded.add(qty);
                case CREDIT_CONSUMPTION -> redeemed = redeemed.add(qty);
                case CREDIT_RESERVATION -> reserved = reserved.add(qty);
                case RESERVATION_RELEASE -> released = released.add(qty);
                case CREDIT_EXPIRATION -> expired = expired.add(qty);
                case REWARD_REVERSAL, REDEMPTION_REFUND -> reversed = reversed.add(qty);
                case ADMINISTRATIVE_CREDIT_ADJUSTMENT, CORRECTION_TRANSACTION -> adjusted = adjusted.add(qty);
            }
        }

        BigDecimal netCreditFlow = awarded.add(adjusted).add(released)
                .subtract(redeemed).subtract(reserved).subtract(expired).subtract(reversed);

        // Snapshot balances from account positions
        BigDecimal availBal;
        BigDecimal pendBal;
        BigDecimal resvBal;
        BigDecimal expBal;
        BigDecimal revBal;
        long activeWallets;

        if (companyId != null) {
            availBal = accountPositionRepository.sumAvailableCreditsByCompanyId(companyId);
            pendBal = accountPositionRepository.sumPendingCreditsByCompanyId(companyId);
            resvBal = accountPositionRepository.sumReservedCreditsByCompanyId(companyId);
            expBal = accountPositionRepository.sumExpiredCreditsByCompanyId(companyId);
            revBal = accountPositionRepository.sumReversedCreditsByCompanyId(companyId);
            activeWallets = accountPositionRepository.countByCompanyIdAndWalletStatus(companyId, HirrCreditWalletStatus.ACTIVE);
        } else {
            availBal = accountPositionRepository.sumTotalAvailableCredits();
            pendBal = accountPositionRepository.sumTotalPendingCredits();
            resvBal = accountPositionRepository.sumTotalReservedCredits();
            expBal = accountPositionRepository.sumTotalExpiredCredits();
            revBal = accountPositionRepository.sumTotalReversedCredits();
            activeWallets = accountPositionRepository.countByWalletStatus(HirrCreditWalletStatus.ACTIVE);
        }

        return HirrCreditsAnalyticsDto.builder()
                .creditsAwarded(awarded)
                .creditsRedeemed(redeemed)
                .creditsReserved(reserved)
                .creditsReleased(released)
                .creditsExpired(expired)
                .creditsReversed(reversed)
                .creditsAdjusted(adjusted)
                .netCreditFlow(netCreditFlow)
                .totalAvailableBalance(availBal != null ? availBal : BigDecimal.ZERO)
                .totalPendingBalance(pendBal != null ? pendBal : BigDecimal.ZERO)
                .totalReservedBalance(resvBal != null ? resvBal : BigDecimal.ZERO)
                .totalExpiredBalance(expBal != null ? expBal : BigDecimal.ZERO)
                .totalReversedBalance(revBal != null ? revBal : BigDecimal.ZERO)
                .activeWalletsCount(activeWallets)
                .totalLedgerTransactionsCount(transactions.size())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public AnalyticsExportResultDto exportReport(Authentication auth, AnalyticsExportRequestDto request) {
        ReferralAnalyticsFilterRequest filter = ReferralAnalyticsFilterRequest.builder()
                .companyId(request.getCompanyId())
                .campaignId(request.getCampaignId())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .build();

        validateTenantAccess(auth, filter);

        String type = request.getReportType() != null ? request.getReportType().toUpperCase() : "OVERVIEW";
        String format = request.getFormat() != null ? request.getFormat().toUpperCase() : "CSV";

        String dateStr = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String fileName = "referral_analytics_" + type.toLowerCase() + "_" + dateStr + "." + format.toLowerCase();

        byte[] content;
        long recordCount;

        if ("JSON".equalsIgnoreCase(format)) {
            Object dataToExport = switch (type) {
                case "FUNNEL" -> getConversionFunnel(auth, filter);
                case "STATUS_DISTRIBUTION" -> getStatusDistribution(auth, filter);
                case "CAMPAIGNS" -> getCampaignPerformance(auth, filter, Pageable.unpaged()).getContent();
                case "REFERRERS" -> getReferrerPerformance(auth, filter, Pageable.unpaged()).getContent();
                case "CREDITS" -> getCreditAnalytics(auth, filter);
                default -> getOverview(auth, filter);
            };
            try {
                content = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(dataToExport);
                recordCount = 1;
            } catch (Exception e) {
                log.error("Failed to serialize analytics report to JSON", e);
                content = "{}".getBytes(StandardCharsets.UTF_8);
                recordCount = 0;
            }
        } else {
            // CSV generation with formula injection prevention
            StringBuilder csv = new StringBuilder();
            switch (type) {
                case "FUNNEL" -> {
                    ReferralConversionFunnelDto funnel = getConversionFunnel(auth, filter);
                    csv.append(CsvComplianceExportUtil.formatRow(List.of(
                            "Stage Order", "Stage Name", "Display Name", "Count", "Conversion % (Total)",
                            "Conversion % (Prev)", "Drop-off Count", "Drop-off Rate %", "Avg Transit Days"
                    ))).append("\r\n");
                    for (ReferralFunnelStageDto s : funnel.getStages()) {
                        csv.append(CsvComplianceExportUtil.formatRow(List.of(
                                String.valueOf(s.getStageOrder()),
                                s.getStageName(),
                                s.getStageDisplayName(),
                                String.valueOf(s.getCount()),
                                String.format(Locale.US, "%.2f", s.getConversionRateFromTotal()),
                                String.format(Locale.US, "%.2f", s.getConversionRateFromPrevious()),
                                String.valueOf(s.getDropOffCount()),
                                String.format(Locale.US, "%.2f", s.getDropOffRate()),
                                s.getAverageStageTransitDays() != null ? String.format(Locale.US, "%.1f", s.getAverageStageTransitDays()) : "N/A"
                        ))).append("\r\n");
                    }
                    recordCount = funnel.getStages().size();
                }
                case "STATUS_DISTRIBUTION" -> {
                    ReferralStatusDistributionDto dist = getStatusDistribution(auth, filter);
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("Category", "Status Code", "Display Name", "Count", "Percentage %"))).append("\r\n");
                    for (StatusDistributionItemDto item : dist.getStatusBreakdown()) {
                        csv.append(CsvComplianceExportUtil.formatRow(List.of(
                                "SUBMISSION_STATUS", item.getStatusCode(), item.getDisplayName(),
                                String.valueOf(item.getCount()), String.format(Locale.US, "%.2f", item.getPercentage())
                        ))).append("\r\n");
                    }
                    for (StatusDistributionItemDto item : dist.getLifecycleBreakdown()) {
                        csv.append(CsvComplianceExportUtil.formatRow(List.of(
                                "LIFECYCLE_STATUS", item.getStatusCode(), item.getDisplayName(),
                                String.valueOf(item.getCount()), String.format(Locale.US, "%.2f", item.getPercentage())
                        ))).append("\r\n");
                    }
                    recordCount = dist.getStatusBreakdown().size() + dist.getLifecycleBreakdown().size();
                }
                case "CAMPAIGNS" -> {
                    List<CampaignPerformanceDto> campaigns = getCampaignPerformance(auth, filter, Pageable.unpaged()).getContent();
                    csv.append(CsvComplianceExportUtil.formatRow(List.of(
                            "Campaign ID", "Campaign Name", "Campaign Code", "Company ID", "Company Name",
                            "Status", "Total Referrals", "Apps Linked", "Qualified", "Hired", "Conversion Rate %", "Credits Rewarded"
                    ))).append("\r\n");
                    for (CampaignPerformanceDto c : campaigns) {
                        csv.append(CsvComplianceExportUtil.formatRow(List.of(
                                String.valueOf(c.getCampaignId()),
                                c.getCampaignName(),
                                c.getCampaignCode(),
                                String.valueOf(c.getCompanyId()),
                                c.getCompanyName(),
                                c.getStatus(),
                                String.valueOf(c.getTotalReferrals()),
                                String.valueOf(c.getApplicationsLinked()),
                                String.valueOf(c.getQualifiedReferrals()),
                                String.valueOf(c.getHiredReferrals()),
                                String.format(Locale.US, "%.2f", c.getConversionRate()),
                                c.getTotalCreditsRewarded().toPlainString()
                        ))).append("\r\n");
                    }
                    recordCount = campaigns.size();
                }
                case "REFERRERS" -> {
                    List<ReferrerPerformanceDto> referrers = getReferrerPerformance(auth, filter, Pageable.unpaged()).getContent();
                    csv.append(CsvComplianceExportUtil.formatRow(List.of(
                            "Referrer ID", "Referrer Name", "Referrer Email", "Total Referrals",
                            "Apps Linked", "Qualified", "Hired", "Conversion Rate %", "Total Credits Earned"
                    ))).append("\r\n");
                    for (ReferrerPerformanceDto r : referrers) {
                        csv.append(CsvComplianceExportUtil.formatRow(List.of(
                                String.valueOf(r.getReferrerUserId()),
                                r.getMaskedReferrerName(),
                                r.getMaskedReferrerEmail(),
                                String.valueOf(r.getTotalReferrals()),
                                String.valueOf(r.getApplicationsLinked()),
                                String.valueOf(r.getQualifiedReferrals()),
                                String.valueOf(r.getHiredReferrals()),
                                String.format(Locale.US, "%.2f", r.getConversionRate()),
                                r.getTotalCreditsEarned().toPlainString()
                        ))).append("\r\n");
                    }
                    recordCount = referrers.size();
                }
                case "CREDITS" -> {
                    HirrCreditsAnalyticsDto credits = getCreditAnalytics(auth, filter);
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("Credit Metric Category", "Description", "Hirr Credits Amount"))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("PERIOD_FLOW", "Credits Awarded", credits.getCreditsAwarded().toPlainString()))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("PERIOD_FLOW", "Credits Redeemed", credits.getCreditsRedeemed().toPlainString()))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("PERIOD_FLOW", "Credits Reserved", credits.getCreditsReserved().toPlainString()))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("PERIOD_FLOW", "Credits Released", credits.getCreditsReleased().toPlainString()))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("PERIOD_FLOW", "Credits Expired", credits.getCreditsExpired().toPlainString()))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("PERIOD_FLOW", "Credits Reversed", credits.getCreditsReversed().toPlainString()))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("PERIOD_FLOW", "Credits Adjusted", credits.getCreditsAdjusted().toPlainString()))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("PERIOD_FLOW", "Net Credit Flow", credits.getNetCreditFlow().toPlainString()))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("SNAPSHOT_BALANCE", "Total Available Credits", credits.getTotalAvailableBalance().toPlainString()))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("SNAPSHOT_BALANCE", "Total Pending Credits", credits.getTotalPendingBalance().toPlainString()))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("SNAPSHOT_BALANCE", "Total Reserved Credits", credits.getTotalReservedBalance().toPlainString()))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("SNAPSHOT_BALANCE", "Total Expired Credits", credits.getTotalExpiredBalance().toPlainString()))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("SNAPSHOT_BALANCE", "Total Reversed Credits", credits.getTotalReversedBalance().toPlainString()))).append("\r\n");
                    recordCount = 13;
                }
                default -> {
                    ReferralAnalyticsOverviewDto overview = getOverview(auth, filter);
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("Metric", "Value"))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("Total Referrals", String.valueOf(overview.getTotalReferrals())))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("Applications Linked", String.valueOf(overview.getTotalApplicationsLinked())))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("Qualified Referrals", String.valueOf(overview.getTotalQualified())))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("Placements / Hired", String.valueOf(overview.getTotalHired())))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("Rewards Issued", String.valueOf(overview.getTotalRewardsIssued())))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("Total Credits Awarded", overview.getTotalCreditsAwarded().toPlainString()))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("Total Credits Redeemed", overview.getTotalCreditsRedeemed().toPlainString()))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("Active Campaigns", String.valueOf(overview.getActiveCampaigns())))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("Overall Conversion Rate %", String.format(Locale.US, "%.2f", overview.getOverallConversionRate())))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("Qualification Rate %", String.format(Locale.US, "%.2f", overview.getQualificationRate())))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("Avg Days to Qualify", overview.getAverageTimeToQualifyDays() != null ? String.format(Locale.US, "%.1f", overview.getAverageTimeToQualifyDays()) : "N/A"))).append("\r\n");
                    csv.append(CsvComplianceExportUtil.formatRow(List.of("Avg Days to Hire", overview.getAverageTimeToHireDays() != null ? String.format(Locale.US, "%.1f", overview.getAverageTimeToHireDays()) : "N/A"))).append("\r\n");
                    recordCount = 12;
                }
            }
            content = csv.toString().getBytes(StandardCharsets.UTF_8);
        }

        String checksum = calculateSha256(content);
        String contentType = "JSON".equalsIgnoreCase(format) ? "application/json" : "text/csv; charset=UTF-8";

        return AnalyticsExportResultDto.builder()
                .fileName(fileName)
                .contentType(contentType)
                .content(content)
                .recordCount(recordCount)
                .checksumSha256(checksum)
                .build();
    }

    // =========================================================================
    // Internal Helper Methods & Aggregations
    // =========================================================================

    private void validateTenantAccess(Authentication auth, ReferralAnalyticsFilterRequest filter) {
        if (auth == null || !auth.isAuthenticated()) {
            throw new AccessDeniedException("Authentication is required to access referral analytics");
        }

        UserPrincipal principal = (UserPrincipal) auth.getPrincipal();
        boolean isGlobalAdmin = principal.getRole() == Role.SUPER_ADMIN ||
                principal.getRole() == Role.SYSTEM_ADMIN ||
                principal.getRole() == Role.ADMIN ||
                principal.getAuthorities().stream()
                        .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") ||
                                a.getAuthority().equals("ROLE_SYSTEM_ADMIN") ||
                                a.getAuthority().equals("ROLE_ADMIN") ||
                                a.getAuthority().equals("REFERRAL_ANALYTICS_READ") ||
                                a.getAuthority().equals("REFERRAL_SYSTEM_READ"));

        Long requestedCompanyId = filter != null ? filter.getCompanyId() : null;

        if (!isGlobalAdmin) {
            if (requestedCompanyId == null) {
                throw new AccessDeniedException("Tenant company ID must be specified for non-superadmin users");
            }
            tenantAuthorizationService.validateTenantAccess(requestedCompanyId, principal);
        }
    }

    private List<ReferralSubmissionEntity> getFilteredSubmissions(ReferralAnalyticsFilterRequest filter) {
        Specification<ReferralSubmissionEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (filter != null) {
                if (filter.getCompanyId() != null) {
                    predicates.add(cb.equal(root.get("companyId"), filter.getCompanyId()));
                }
                if (filter.getCampaignId() != null) {
                    predicates.add(cb.equal(root.get("campaignId"), filter.getCampaignId()));
                }
                if (filter.getStartDate() != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), filter.getStartDate()));
                }
                if (filter.getEndDate() != null) {
                    predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), filter.getEndDate()));
                }
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return referralSubmissionRepository.findAll(spec);
    }

    private List<ReferralCreditAwardRecordEntity> getFilteredCreditAwards(ReferralAnalyticsFilterRequest filter) {
        Specification<ReferralCreditAwardRecordEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (filter != null) {
                if (filter.getCompanyId() != null) {
                    predicates.add(cb.equal(root.get("companyId"), filter.getCompanyId()));
                }
                if (filter.getCampaignId() != null) {
                    predicates.add(cb.equal(root.get("campaignId"), filter.getCampaignId()));
                }
                if (filter.getStartDate() != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), filter.getStartDate()));
                }
                if (filter.getEndDate() != null) {
                    predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), filter.getEndDate()));
                }
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return creditAwardRecordRepository.findAll(spec);
    }

    private BigDecimal getSumOfRedeemedCredits(ReferralAnalyticsFilterRequest filter) {
        Specification<HirrCreditLedgerTransactionEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("transactionType"), HirrCreditTransactionType.CREDIT_CONSUMPTION));
            if (filter != null) {
                if (filter.getCompanyId() != null) {
                    predicates.add(cb.equal(root.get("companyId"), filter.getCompanyId()));
                }
                if (filter.getStartDate() != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), filter.getStartDate()));
                }
                if (filter.getEndDate() != null) {
                    predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), filter.getEndDate()));
                }
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return ledgerTransactionRepository.findAll(spec).stream()
                .map(HirrCreditLedgerTransactionEntity::getCreditQuantity)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private long getActiveCampaignsCount(ReferralAnalyticsFilterRequest filter) {
        Specification<ReferralCampaignEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("status"), ReferralCampaignStatus.ACTIVE));
            if (filter != null && filter.getCompanyId() != null) {
                predicates.add(cb.equal(root.get("companyId"), filter.getCompanyId()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return referralCampaignRepository.count(spec);
    }

    private boolean isSubmissionQualified(ReferralSubmissionEntity s) {
        if (s == null) return false;
        if (s.getSubmissionStatus() == ReferralStatus.ACCEPTED) return true;
        if (s.getLifecycleStatus() == ReferralLifecycleState.ELIGIBLE ||
                s.getLifecycleStatus() == ReferralLifecycleState.APPLICATION_LINKED ||
                s.getLifecycleStatus() == ReferralLifecycleState.IN_RECRUITMENT ||
                s.getLifecycleStatus() == ReferralLifecycleState.COMPLETED) {
            return true;
        }
        return false;
    }

    private boolean isSubmissionHired(ReferralSubmissionEntity s) {
        if (s == null) return false;
        return s.getLifecycleStatus() == ReferralLifecycleState.COMPLETED;
    }

    private double calculatePercentage(long numerator, long denominator) {
        if (denominator <= 0) {
            return 0.0;
        }
        return BigDecimal.valueOf((double) numerator / denominator * 100.0)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    private Double calculateAverageDurationDays(List<ReferralSubmissionEntity> submissions, boolean toQualify) {
        List<Long> secondsList = new ArrayList<>();
        for (ReferralSubmissionEntity s : submissions) {
            if (s.getCreatedAt() != null) {
                if (toQualify && isSubmissionQualified(s)) {
                    LocalDateTime qualifiedTime = s.getReviewedAt() != null ? s.getReviewedAt() : s.getUpdatedAt();
                    if (qualifiedTime != null && qualifiedTime.isAfter(s.getCreatedAt())) {
                        secondsList.add(Duration.between(s.getCreatedAt(), qualifiedTime).getSeconds());
                    }
                } else if (!toQualify && isSubmissionHired(s)) {
                    LocalDateTime hiredTime = s.getUpdatedAt() != null ? s.getUpdatedAt() : s.getReviewedAt();
                    if (hiredTime != null && hiredTime.isAfter(s.getCreatedAt())) {
                        secondsList.add(Duration.between(s.getCreatedAt(), hiredTime).getSeconds());
                    }
                }
            }
        }

        if (secondsList.isEmpty()) {
            return null;
        }

        double avgSeconds = secondsList.stream().mapToLong(Long::longValue).average().orElse(0.0);
        return BigDecimal.valueOf(avgSeconds / 86400.0).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private Double calculateAverageAppTransitDays(List<ReferralSubmissionEntity> submissions) {
        List<Long> secondsList = new ArrayList<>();
        for (ReferralSubmissionEntity s : submissions) {
            if (s.getJobApplicationId() != null && s.getCreatedAt() != null && s.getUpdatedAt() != null) {
                if (s.getUpdatedAt().isAfter(s.getCreatedAt())) {
                    secondsList.add(Duration.between(s.getCreatedAt(), s.getUpdatedAt()).getSeconds());
                }
            }
        }
        if (secondsList.isEmpty()) return null;
        double avg = secondsList.stream().mapToLong(Long::longValue).average().orElse(0.0);
        return BigDecimal.valueOf(avg / 86400.0).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private Double calculateAverageTimeToRewardDays(List<ReferralCreditAwardRecordEntity> awards, List<ReferralSubmissionEntity> submissions) {
        if (awards.isEmpty() || submissions.isEmpty()) return null;

        Map<Long, LocalDateTime> subCreationTimes = submissions.stream()
                .filter(s -> s.getId() != null && s.getCreatedAt() != null)
                .collect(Collectors.toMap(ReferralSubmissionEntity::getId, ReferralSubmissionEntity::getCreatedAt, (a, b) -> a));

        List<Long> secondsList = new ArrayList<>();
        for (ReferralCreditAwardRecordEntity award : awards) {
            if (award.getReferralSubmissionId() != null && award.getCreatedAt() != null) {
                LocalDateTime subCreated = subCreationTimes.get(award.getReferralSubmissionId());
                if (subCreated != null && award.getCreatedAt().isAfter(subCreated)) {
                    secondsList.add(Duration.between(subCreated, award.getCreatedAt()).getSeconds());
                }
            }
        }

        if (secondsList.isEmpty()) return null;
        double avg = secondsList.stream().mapToLong(Long::longValue).average().orElse(0.0);
        return BigDecimal.valueOf(avg / 86400.0).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private List<TrendPointDto> buildTrendBuckets(List<ReferralSubmissionEntity> submissions,
                                                 List<ReferralCreditAwardRecordEntity> awards,
                                                 LocalDateTime start,
                                                 LocalDateTime end,
                                                 String interval) {
        List<TrendPointDto> points = new ArrayList<>();
        DateTimeFormatter labelFormatter = "MONTHLY".equalsIgnoreCase(interval)
                ? DateTimeFormatter.ofPattern("yyyy-MM")
                : DateTimeFormatter.ofPattern("yyyy-MM-dd");

        LocalDateTime cursor = start;
        while (!cursor.isAfter(end)) {
            LocalDateTime next;
            if ("MONTHLY".equalsIgnoreCase(interval)) {
                next = cursor.plusMonths(1);
            } else if ("WEEKLY".equalsIgnoreCase(interval)) {
                next = cursor.plusWeeks(1);
            } else {
                next = cursor.plusDays(1);
            }

            final LocalDateTime bucketStart = cursor;
            final LocalDateTime bucketEnd = next;

            List<ReferralSubmissionEntity> bucketSubs = submissions.stream()
                    .filter(s -> s.getCreatedAt() != null && !s.getCreatedAt().isBefore(bucketStart) && s.getCreatedAt().isBefore(bucketEnd))
                    .toList();

            long subCount = bucketSubs.size();
            long appCount = bucketSubs.stream().filter(s -> s.getJobApplicationId() != null || s.getLifecycleStatus() == ReferralLifecycleState.APPLICATION_LINKED).count();
            long qualCount = bucketSubs.stream().filter(this::isSubmissionQualified).count();
            long hireCount = bucketSubs.stream().filter(this::isSubmissionHired).count();

            List<ReferralCreditAwardRecordEntity> bucketAwards = awards.stream()
                    .filter(a -> a.getCreatedAt() != null && !a.getCreatedAt().isBefore(bucketStart) && a.getCreatedAt().isBefore(bucketEnd))
                    .toList();

            long rewCount = bucketAwards.size();
            BigDecimal credAwarded = bucketAwards.stream()
                    .map(ReferralCreditAwardRecordEntity::getCreditQuantity)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            points.add(TrendPointDto.builder()
                    .periodLabel(cursor.format(labelFormatter))
                    .periodStart(cursor)
                    .submissionsCount(subCount)
                    .applicationsLinkedCount(appCount)
                    .qualifiedCount(qualCount)
                    .hiredCount(hireCount)
                    .rewardsIssuedCount(rewCount)
                    .creditsAwarded(credAwarded)
                    .build());

            cursor = next;
        }

        return points;
    }

    private String formatStatusDisplayName(String code) {
        if (code == null) return "";
        return Arrays.stream(code.split("_"))
                .map(word -> word.isEmpty() ? "" : Character.toUpperCase(word.charAt(0)) + word.substring(1).toLowerCase())
                .collect(Collectors.joining(" "));
    }

    private String maskName(String firstName, String lastName, Long userId) {
        if ((firstName == null || firstName.isBlank()) && (lastName == null || lastName.isBlank())) {
            return "User #" + userId;
        }
        String first = (firstName != null && !firstName.isBlank())
                ? firstName.charAt(0) + "***"
                : "";
        String last = (lastName != null && !lastName.isBlank())
                ? lastName.charAt(0) + "***"
                : "";
        return (first + " " + last).trim();
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "user***@masked.domain";
        }
        int atIdx = email.indexOf('@');
        String namePart = email.substring(0, atIdx);
        String domainPart = email.substring(atIdx + 1);

        if (namePart.length() <= 2) {
            return namePart.charAt(0) + "***@" + domainPart;
        }
        return namePart.charAt(0) + "***" + namePart.charAt(namePart.length() - 1) + "@" + domainPart;
    }

    private String calculateSha256(byte[] data) {
        if (data == null) return "";
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data);
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            return "";
        }
    }
}

