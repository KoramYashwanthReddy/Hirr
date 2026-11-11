package com.hyrrapp.modules.referral.service.impl;

import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.budget.dto.AllocateCampaignBudgetRequest;
import com.hyrrapp.modules.referral.budget.dto.CampaignBudgetDto;
import com.hyrrapp.modules.referral.budget.entity.CampaignBudgetAllocationEntity;
import com.hyrrapp.modules.referral.budget.entity.CampaignReferralBudgetEntity;
import com.hyrrapp.modules.referral.budget.repository.CampaignBudgetAllocationRepository;
import com.hyrrapp.modules.referral.budget.repository.CampaignReferralBudgetRepository;
import com.hyrrapp.modules.referral.budget.service.CampaignBudgetReservationService;
import com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.funding.entity.CompanyReferralFundingAccountEntity;
import com.hyrrapp.modules.referral.funding.repository.CompanyReferralFundingAccountRepository;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.ReferralErrorCode;
import com.hyrrapp.modules.referral.model.ReferralPermission;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralBudgetAnalyticsService;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Production implementation of Module 80:
 * Company Referral Budget, Bounty & Campaign Analytics.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralBudgetAnalyticsServiceImpl implements ReferralBudgetAnalyticsService {

    private final ReferralCampaignRepository campaignRepository;
    private final CampaignReferralBudgetRepository budgetRepository;
    private final CampaignBudgetAllocationRepository allocationRepository;
    private final CompanyReferralFundingAccountRepository fundingAccountRepository;
    private final ReferralSubmissionRepository submissionRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final ReferralCreditAwardRecordRepository creditAwardRepository;
    private final UserRepository userRepository;
    private final CampaignBudgetReservationService budgetReservationService;
    private final ReferralAuthorizationService authorizationService;
    private final ReferralTenantIsolationService tenantIsolationService;

    @Override
    @Transactional(readOnly = true)
    public CompanyReferralBudgetOverviewDto getCompanyBudgetOverview(Authentication authentication, Long companyId, String currency) {
        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);
        String resolvedCurrency = (currency != null && !currency.isBlank()) ? currency.trim().toUpperCase() : "USD";
        log.info("Computing company referral budget overview: companyId={}, currency={}", effectiveCompanyId, resolvedCurrency);

        // 1. Funding Account Balance
        Optional<CompanyReferralFundingAccountEntity> fundingOpt = fundingAccountRepository.findByCompanyIdAndCurrency(effectiveCompanyId, resolvedCurrency);
        BigDecimal totalFunded = fundingOpt.map(CompanyReferralFundingAccountEntity::getTotalFundedBalance).orElse(BigDecimal.ZERO);
        BigDecimal availableFunding = fundingOpt.map(CompanyReferralFundingAccountEntity::getAvailableBalance).orElse(BigDecimal.ZERO);

        // 2. Campaign Budget Allocations
        List<CampaignReferralBudgetEntity> budgets = budgetRepository.findByCompanyId(effectiveCompanyId);
        BigDecimal allocatedSum = BigDecimal.ZERO;
        BigDecimal reservedSum = BigDecimal.ZERO;
        BigDecimal consumedSum = BigDecimal.ZERO;
        BigDecimal campaignAvailableSum = BigDecimal.ZERO;

        for (CampaignReferralBudgetEntity b : budgets) {
            allocatedSum = allocatedSum.add(b.getAllocatedBudget() != null ? b.getAllocatedBudget() : BigDecimal.ZERO);
            reservedSum = reservedSum.add(b.getReservedAmount() != null ? b.getReservedAmount() : BigDecimal.ZERO);
            consumedSum = consumedSum.add(b.getConsumedAmount() != null ? b.getConsumedAmount() : BigDecimal.ZERO);
            campaignAvailableSum = campaignAvailableSum.add(b.getAvailableBudget() != null ? b.getAvailableBudget() : BigDecimal.ZERO);
        }

        // Available budget combines unallocated company funding and available campaign reserves
        BigDecimal totalAvailable = availableFunding.add(campaignAvailableSum);

        // 3. Authoritative Credit Rewards
        List<ReferralCreditAwardRecordEntity> awards = creditAwardRepository.findByCompanyIdOrderByCreatedAtDesc(effectiveCompanyId);
        BigDecimal creditsIssued = BigDecimal.ZERO;
        BigDecimal creditsPending = BigDecimal.ZERO;
        BigDecimal creditsReversed = BigDecimal.ZERO;

        for (ReferralCreditAwardRecordEntity award : awards) {
            CreditRewardLifecycleState state = award.getLifecycleState();
            BigDecimal qty = award.getCreditQuantity() != null ? award.getCreditQuantity() : BigDecimal.ZERO;

            if (state == CreditRewardLifecycleState.APPROVED
                    || state == CreditRewardLifecycleState.AVAILABLE
                    || state == CreditRewardLifecycleState.RESERVED
                    || state == CreditRewardLifecycleState.REDEEMED) {
                creditsIssued = creditsIssued.add(qty);
            } else if (state == CreditRewardLifecycleState.PENDING) {
                creditsPending = creditsPending.add(qty);
            } else if (state == CreditRewardLifecycleState.REVERSED || state == CreditRewardLifecycleState.CANCELLED) {
                BigDecimal revQty = award.getReversedCreditQuantity() != null ? award.getReversedCreditQuantity() : qty;
                creditsReversed = creditsReversed.add(revQty);
            }
        }

        // 4. Campaign & Referral Counts
        List<ReferralCampaignEntity> campaigns = campaignRepository.findByCompanyId(effectiveCompanyId);
        int activeCount = (int) campaigns.stream().filter(c -> c.getStatus() == ReferralCampaignStatus.ACTIVE).count();
        long totalReferrals = submissionRepository.countByCompanyId(effectiveCompanyId);
        List<ReferralSubmissionEntity> submissions = submissionRepository.findByCompanyId(effectiveCompanyId);
        long hiredCount = submissions.stream()
                .filter(s -> s.getLifecycleStatus() == ReferralLifecycleState.COMPLETED)
                .count();

        return CompanyReferralBudgetOverviewDto.builder()
                .companyId(effectiveCompanyId)
                .currency(resolvedCurrency)
                .totalFundedBalance(totalFunded)
                .allocatedBudget(allocatedSum)
                .availableBudget(totalAvailable)
                .reservedBudget(reservedSum)
                .consumedBudget(consumedSum)
                .totalCreditRewardsIssued(creditsIssued)
                .pendingCreditRewards(creditsPending)
                .reversedCreditRewards(creditsReversed)
                .activeCampaignsCount(activeCount)
                .totalCampaignsCount(campaigns.size())
                .totalAttributedReferrals(totalReferrals)
                .totalHiredReferrals(hiredCount)
                .generatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CampaignBudgetPerformanceDto> listCampaignsPerformance(
            Authentication authentication,
            Long companyId,
            String search,
            ReferralCampaignStatus status,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);
        log.info("Listing campaign budget performance: companyId={}, search='{}', status={}", effectiveCompanyId, search, status);

        List<ReferralCampaignEntity> allCampaigns = campaignRepository.findByCompanyId(effectiveCompanyId);

        // Filter by status
        if (status != null) {
            allCampaigns = allCampaigns.stream()
                    .filter(c -> c.getStatus() == status)
                    .collect(Collectors.toList());
        }

        // Filter by keyword search
        if (search != null && !search.trim().isEmpty()) {
            String term = search.trim().toLowerCase();
            allCampaigns = allCampaigns.stream()
                    .filter(c -> (c.getName() != null && c.getName().toLowerCase().contains(term))
                            || (c.getCampaignCode() != null && c.getCampaignCode().toLowerCase().contains(term))
                            || (c.getDescription() != null && c.getDescription().toLowerCase().contains(term)))
                    .collect(Collectors.toList());
        }

        int total = allCampaigns.size();
        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), total);

        if (start > total) {
            return new PageImpl<>(Collections.emptyList(), pageable, total);
        }

        List<ReferralCampaignEntity> pagedCampaigns = allCampaigns.subList(start, end);
        List<CampaignBudgetPerformanceDto> dtoList = pagedCampaigns.stream()
                .map(c -> calculateCampaignPerformance(c, effectiveCompanyId, startDate, endDate))
                .collect(Collectors.toList());

        return new PageImpl<>(dtoList, pageable, total);
    }

    @Override
    @Transactional(readOnly = true)
    public CampaignBudgetPerformanceDto getCampaignPerformance(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            LocalDateTime startDate,
            LocalDateTime endDate) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);
        ReferralCampaignEntity campaign = campaignRepository.findByIdAndCompanyId(campaignId, effectiveCompanyId)
                .orElseThrow(() -> new ReferralNotFoundException("Referral campaign not found with ID: " + campaignId));

        return calculateCampaignPerformance(campaign, effectiveCompanyId, startDate, endDate);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CampaignAllocationHistoryItemDto> getCampaignAllocations(
            Authentication authentication,
            Long companyId,
            Long campaignId) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);
        if (!campaignRepository.existsByIdAndCompanyId(campaignId, effectiveCompanyId)) {
            throw new ReferralNotFoundException("Referral campaign not found with ID: " + campaignId);
        }

        List<CampaignBudgetAllocationEntity> allocations = allocationRepository.findByCompanyIdAndCampaignId(effectiveCompanyId, campaignId);
        if (allocations.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Long> userIds = allocations.stream()
                .map(CampaignBudgetAllocationEntity::getAllocatedByUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, User> userMap = userIds.isEmpty()
                ? Collections.emptyMap()
                : userRepository.findAllById(userIds).stream().collect(Collectors.toMap(User::getId, Function.identity()));

        return allocations.stream()
                .sorted(Comparator.comparing(CampaignBudgetAllocationEntity::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(a -> {
                    User actor = a.getAllocatedByUserId() != null ? userMap.get(a.getAllocatedByUserId()) : null;
                    String actorName = actor != null ? (actor.getFirstName() + " " + actor.getLastName()).trim() : "System";
                    return CampaignAllocationHistoryItemDto.builder()
                            .id(a.getId())
                            .allocationReference(a.getAllocationReference())
                            .campaignId(a.getCampaignId())
                            .allocationType(a.getAllocationType() != null ? a.getAllocationType().name() : "ALLOCATION")
                            .amount(a.getAmount())
                            .currency(a.getCurrency())
                            .previousAllocatedBudget(a.getPreviousAllocatedBudget())
                            .newAllocatedBudget(a.getNewAllocatedBudget())
                            .notes(a.getNotes())
                            .allocatedByUserId(a.getAllocatedByUserId())
                            .allocatedByUserName(actorName)
                            .createdAt(a.getCreatedAt())
                            .build();
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CampaignBudgetDto allocateCampaignBudget(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            AllocateCampaignBudgetRequest request) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);
        if (!campaignRepository.existsByIdAndCompanyId(campaignId, effectiveCompanyId)) {
            throw new ReferralNotFoundException("Referral campaign not found with ID: " + campaignId);
        }

        log.info("Allocating budget: companyId={}, campaignId={}, amount={}", effectiveCompanyId, campaignId, request.getAmount());
        budgetReservationService.allocateBudget(effectiveCompanyId, campaignId, request, authentication);
        return budgetReservationService.getCampaignBudget(effectiveCompanyId, campaignId, authentication);
    }

    @Override
    @Transactional
    public CampaignBudgetPerformanceDto updateCampaignRewardConfig(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            CampaignRewardConfigUpdateRequest request) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);
        ReferralCampaignEntity campaign = campaignRepository.findByIdAndCompanyId(campaignId, effectiveCompanyId)
                .orElseThrow(() -> new ReferralNotFoundException("Referral campaign not found with ID: " + campaignId));

        if (campaign.getStatus().isTerminal()) {
            throw new ReferralDomainException(
                    "REF-CAMP-002",
                    ReferralErrorCode.REFERRAL_POLICY_VIOLATION,
                    "Campaign #" + campaignId + " is in terminal status " + campaign.getStatus() + " and cannot be modified."
            );
        }

        // Strictly verify historical term immutability
        long attributedCount = submissionRepository.countByCompanyIdAndCampaignId(effectiveCompanyId, campaignId);
        if (attributedCount > 0) {
            throw new ReferralDomainException(
                    "REF-CAMP-003",
                    ReferralErrorCode.REFERRAL_POLICY_VIOLATION,
                    "Reward configuration cannot be modified after referrals have been attributed to campaign #" + campaignId + "."
            );
        }

        if (request.getMaxCreditRewardCap() != null
                && request.getDefaultCreditReward() != null
                && request.getMaxCreditRewardCap().compareTo(request.getDefaultCreditReward()) < 0) {
            throw new ReferralValidationException(
                    "Maximum credit reward cap cannot be lower than default credit reward",
                    Map.of("maxCreditRewardCap", "Must be >= defaultCreditReward")
            );
        }

        campaign.setDefaultCreditReward(request.getDefaultCreditReward());
        if (request.getMaxCreditRewardCap() != null) {
            campaign.setMaxCreditRewardCap(request.getMaxCreditRewardCap());
        }
        if (request.getBountyAmount() != null) {
            campaign.setBountyAmount(request.getBountyAmount());
        } else {
            campaign.setBountyAmount(request.getDefaultCreditReward());
        }

        ReferralCampaignEntity saved = campaignRepository.save(campaign);
        log.info("Updated reward configuration for campaign id={}, newDefaultReward={}", campaignId, saved.getDefaultCreditReward());

        return calculateCampaignPerformance(saved, effectiveCompanyId, null, null);
    }

    @Override
    @Transactional(readOnly = true)
    public CampaignComparisonSummaryDto compareCampaigns(
            Authentication authentication,
            Long companyId,
            List<Long> campaignIds) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);
        List<ReferralCampaignEntity> targets;

        if (campaignIds == null || campaignIds.isEmpty()) {
            // Default to top 5 active or recent campaigns
            targets = campaignRepository.findByCompanyId(effectiveCompanyId).stream()
                    .sorted(Comparator.comparing(ReferralCampaignEntity::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                    .limit(5)
                    .collect(Collectors.toList());
        } else {
            targets = campaignRepository.findByIdInAndCompanyId(campaignIds, effectiveCompanyId);
        }

        if (targets.isEmpty()) {
            return CampaignComparisonSummaryDto.builder()
                    .campaigns(Collections.emptyList())
                    .generatedAt(LocalDateTime.now())
                    .build();
        }

        List<CampaignBudgetPerformanceDto> performances = targets.stream()
                .map(c -> calculateCampaignPerformance(c, effectiveCompanyId, null, null))
                .collect(Collectors.toList());

        // Top performing (highest hires)
        Long topPerformingId = performances.stream()
                .max(Comparator.comparingLong(CampaignBudgetPerformanceDto::getHiredCount)
                        .thenComparingLong(CampaignBudgetPerformanceDto::getAttributedReferralsCount))
                .map(CampaignBudgetPerformanceDto::getCampaignId)
                .orElse(null);

        // Top converting (highest conversion rate)
        Long topConvertingId = performances.stream()
                .filter(p -> p.getAttributedReferralsCount() > 0)
                .max(Comparator.comparingDouble(CampaignBudgetPerformanceDto::getHiringConversionRate))
                .map(CampaignBudgetPerformanceDto::getCampaignId)
                .orElse(topPerformingId);

        // Most cost effective (lowest credits per hire with >= 1 hire)
        Long mostCostEffectiveId = performances.stream()
                .filter(p -> p.getHiredCount() > 0)
                .min(Comparator.comparing(CampaignBudgetPerformanceDto::getEfficiencyCreditsPerHire))
                .map(CampaignBudgetPerformanceDto::getCampaignId)
                .orElse(null);

        return CampaignComparisonSummaryDto.builder()
                .campaigns(performances)
                .topPerformingCampaignId(topPerformingId)
                .topConvertingCampaignId(topConvertingId)
                .mostCostEffectiveCampaignId(mostCostEffectiveId)
                .generatedAt(LocalDateTime.now())
                .build();
    }

    private CampaignBudgetPerformanceDto calculateCampaignPerformance(
            ReferralCampaignEntity campaign,
            Long companyId,
            LocalDateTime startDate,
            LocalDateTime endDate) {

        Long campId = campaign.getId();

        // 1. Budget Information
        Optional<CampaignReferralBudgetEntity> budgetOpt = budgetRepository.findByCompanyIdAndCampaignId(companyId, campId);
        BigDecimal allocated = budgetOpt.map(CampaignReferralBudgetEntity::getAllocatedBudget).orElse(BigDecimal.ZERO);
        BigDecimal reserved = budgetOpt.map(CampaignReferralBudgetEntity::getReservedAmount).orElse(BigDecimal.ZERO);
        BigDecimal consumed = budgetOpt.map(CampaignReferralBudgetEntity::getConsumedAmount).orElse(BigDecimal.ZERO);
        BigDecimal available = budgetOpt.map(CampaignReferralBudgetEntity::getAvailableBudget).orElse(BigDecimal.ZERO);
        boolean isExhausted = budgetOpt.map(CampaignReferralBudgetEntity::isExhausted).orElse(false);

        // 2. Submissions and Funnel
        List<ReferralSubmissionEntity> submissions = submissionRepository.findByCompanyIdAndCampaignId(companyId, campId);
        if (startDate != null) {
            submissions = submissions.stream()
                    .filter(s -> (s.getSubmittedAt() != null && !s.getSubmittedAt().isBefore(startDate))
                            || (s.getCreatedAt() != null && !s.getCreatedAt().isBefore(startDate)))
                    .collect(Collectors.toList());
        }
        if (endDate != null) {
            submissions = submissions.stream()
                    .filter(s -> (s.getSubmittedAt() != null && !s.getSubmittedAt().isAfter(endDate))
                            || (s.getCreatedAt() != null && !s.getCreatedAt().isAfter(endDate)))
                    .collect(Collectors.toList());
        }

        long attributedCount = submissions.size();

        // Unique candidates
        Set<String> uniqueCandidateKeys = new HashSet<>();
        Set<Long> appIds = new HashSet<>();
        long disqualifiedCount = 0;
        long hiredFromSubCount = 0;

        for (ReferralSubmissionEntity s : submissions) {
            if (s.getCandidateUserId() != null) {
                uniqueCandidateKeys.add("UID:" + s.getCandidateUserId());
            } else if (s.getCandidateEmail() != null) {
                uniqueCandidateKeys.add("EML:" + s.getCandidateEmail().trim().toLowerCase());
            }

            if (s.getJobApplicationId() != null) {
                appIds.add(s.getJobApplicationId());
            }

            if (s.getLifecycleStatus() == ReferralLifecycleState.COMPLETED) {
                hiredFromSubCount++;
            } else if (s.getLifecycleStatus().isTerminal()) {
                disqualifiedCount++;
            }
        }

        long uniqueCandidatesCount = uniqueCandidateKeys.size();
        long applicationsCount = appIds.size();

        // Application Funnel progression
        long screeningCount = 0;
        long interviewCount = 0;
        long offerCount = 0;
        long hiredCount = hiredFromSubCount;

        if (!appIds.isEmpty()) {
            List<JobApplication> apps = jobApplicationRepository.findAllById(appIds);
            for (JobApplication app : apps) {
                ApplicationStatus st = app.getStatus();
                if (st == null) continue;

                if (st == ApplicationStatus.SCREENING
                        || st == ApplicationStatus.SHORTLISTED
                        || st == ApplicationStatus.INTERVIEW
                        || st == ApplicationStatus.OFFER
                        || st == ApplicationStatus.HIRED) {
                    screeningCount++;
                }

                if (st == ApplicationStatus.INTERVIEW
                        || st == ApplicationStatus.OFFER
                        || st == ApplicationStatus.HIRED) {
                    interviewCount++;
                }

                if (st == ApplicationStatus.OFFER || st == ApplicationStatus.HIRED) {
                    offerCount++;
                }

                if (st == ApplicationStatus.HIRED && hiredFromSubCount == 0) {
                    hiredCount++;
                }

                if (st == ApplicationStatus.REJECTED || st == ApplicationStatus.WITHDRAWN) {
                    disqualifiedCount++;
                }
            }
        }

        double appConvRate = uniqueCandidatesCount > 0
                ? Math.round(((double) applicationsCount / uniqueCandidatesCount) * 1000.0) / 10.0
                : 0.0;
        double hireConvRate = attributedCount > 0
                ? Math.round(((double) hiredCount / attributedCount) * 1000.0) / 10.0
                : 0.0;

        // 3. Rewards & Credits Metrics
        List<ReferralCreditAwardRecordEntity> awards = creditAwardRepository.findByCompanyIdAndCampaignIdOrderByCreatedAtDesc(companyId, campId);
        long rewardsEligibleCount = 0;
        long rewardsIssuedCount = 0;
        BigDecimal creditsIssued = BigDecimal.ZERO;
        long pendingRewardsCount = 0;
        BigDecimal pendingCredits = BigDecimal.ZERO;
        long reversedRewardsCount = 0;
        BigDecimal reversedCredits = BigDecimal.ZERO;

        for (ReferralCreditAwardRecordEntity award : awards) {
            CreditRewardLifecycleState state = award.getLifecycleState();
            BigDecimal qty = award.getCreditQuantity() != null ? award.getCreditQuantity() : BigDecimal.ZERO;

            if (state == CreditRewardLifecycleState.ELIGIBLE || state == CreditRewardLifecycleState.PENDING) {
                rewardsEligibleCount++;
            }

            if (state == CreditRewardLifecycleState.APPROVED
                    || state == CreditRewardLifecycleState.AVAILABLE
                    || state == CreditRewardLifecycleState.RESERVED
                    || state == CreditRewardLifecycleState.REDEEMED) {
                rewardsIssuedCount++;
                creditsIssued = creditsIssued.add(qty);
            } else if (state == CreditRewardLifecycleState.PENDING) {
                pendingRewardsCount++;
                pendingCredits = pendingCredits.add(qty);
            } else if (state == CreditRewardLifecycleState.REVERSED || state == CreditRewardLifecycleState.CANCELLED) {
                reversedRewardsCount++;
                BigDecimal revQty = award.getReversedCreditQuantity() != null ? award.getReversedCreditQuantity() : qty;
                reversedCredits = reversedCredits.add(revQty);
            }
        }

        BigDecimal efficiency = (hiredCount > 0 && creditsIssued.compareTo(BigDecimal.ZERO) > 0)
                ? creditsIssued.divide(BigDecimal.valueOf(hiredCount), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        return CampaignBudgetPerformanceDto.builder()
                .campaignId(campId)
                .companyId(companyId)
                .campaignCode(campaign.getCampaignCode())
                .campaignName(campaign.getName())
                .description(campaign.getDescription())
                .status(campaign.getStatus())
                .startDate(campaign.getStartDate())
                .endDate(campaign.getEndDate())
                .rewardUnitType(campaign.getRewardUnitType())
                .defaultCreditReward(campaign.getDefaultCreditReward())
                .maxCreditRewardCap(campaign.getMaxCreditRewardCap())
                .bountyAmount(campaign.getBountyAmount())
                .currency(campaign.getCurrency())
                .allocatedBudget(allocated)
                .reservedAmount(reserved)
                .consumedAmount(consumed)
                .availableBudget(available)
                .isExhausted(isExhausted)
                .attributedReferralsCount(attributedCount)
                .uniqueCandidatesCount(uniqueCandidatesCount)
                .applicationsCount(applicationsCount)
                .applicationConversionRate(appConvRate)
                .screeningCount(screeningCount)
                .interviewCount(interviewCount)
                .offerCount(offerCount)
                .hiredCount(hiredCount)
                .hiringConversionRate(hireConvRate)
                .disqualifiedCount(disqualifiedCount)
                .rewardsEligibleCount(rewardsEligibleCount)
                .rewardsIssuedCount(rewardsIssuedCount)
                .creditsIssued(creditsIssued)
                .pendingRewardsCount(pendingRewardsCount)
                .pendingCredits(pendingCredits)
                .reversedRewardsCount(reversedRewardsCount)
                .reversedCredits(reversedCredits)
                .efficiencyCreditsPerHire(efficiency)
                .canModifyRewardTerms(attributedCount == 0 && (campaign.getStatus() != null && !campaign.getStatus().isTerminal()))
                .build();
    }

    private Long resolveAuthorizedCompanyId(Authentication authentication, Long requestedCompanyId, ReferralPermission permission) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        boolean isPlatformAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN;

        Long effectiveCompanyId = requestedCompanyId;
        if (effectiveCompanyId == null) {
            effectiveCompanyId = TenantContextHolder.getTenantId();
        }

        if (effectiveCompanyId == null) {
            if (isPlatformAdmin) {
                throw new ReferralValidationException(
                        "Company ID is required for platform admin targeting referral budget analytics",
                        Map.of("companyId", "Must provide target companyId")
                );
            }
            throw new ReferralAccessDeniedException(
                    "REF-TENANT-001",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "No active company tenant context found"
            );
        }

        if (!isPlatformAdmin) {
            tenantIsolationService.resolveTrustedTenantContext(authentication, effectiveCompanyId);
            if (permission != null && !authorizationService.hasCompanyPermission(authentication, permission, effectiveCompanyId)) {
                throw new ReferralAccessDeniedException(
                        "REF-AUTH-001",
                        ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        "User lacks permission " + permission.name() + " for company #" + effectiveCompanyId
                );
            }
        }

        return effectiveCompanyId;
    }

    private UserPrincipal extractPrincipalOrThrow(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new ReferralAccessDeniedException(
                    "REF-AUTH-002",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "Valid authenticated user session required"
            );
        }
        return principal;
    }
}
