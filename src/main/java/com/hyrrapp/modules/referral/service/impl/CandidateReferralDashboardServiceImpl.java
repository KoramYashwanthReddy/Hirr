package com.hyrrapp.modules.referral.service.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralBountyRuleEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralLinkEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.model.BountyRuleStatus;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.ReferralStatus;
import com.hyrrapp.modules.referral.repository.ReferralBountyRuleRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralLinkRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.service.CandidateReferralDashboardService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

/**
 * Production implementation of Module 73 — Candidate Referral Center & Personalized Referral Dashboard.
 *
 * Guarantees:
 * 1. Derives all data from the authenticated user security context (UserPrincipal).
 * 2. Cross-user isolation: Submissions and awards are strictly filtered by referrerUserId.
 * 3. Privacy Preservation: Candidate referral names and phone/email are masked in referrer view.
 * 4. Authoritative Financial Accounting: Wallet and credit metrics are read directly from Modules 60–63 records.
 * 5. Dynamic Opportunities: Active campaigns and published bounty rules are surfaced with shareable token links.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CandidateReferralDashboardServiceImpl implements CandidateReferralDashboardService {

    private final ReferralSubmissionRepository referralSubmissionRepository;
    private final ReferralCampaignRepository referralCampaignRepository;
    private final ReferralBountyRuleRepository bountyRuleRepository;
    private final ReferralLinkRepository referralLinkRepository;
    private final ReferralCreditAwardRecordRepository creditAwardRepository;
    private final HirrCreditAccountPositionRepository accountPositionRepository;
    private final JobPostingRepository jobPostingRepository;
    private final CompanyRepository companyRepository;

    @Override
    @Transactional(readOnly = true)
    public CandidateReferralDashboardDto getCandidateReferralDashboard(
            LocalDateTime fromDate,
            LocalDateTime toDate,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        Long userId = principal.getId();

        // 1. Resolve Greeting and Display Context
        String greeting = resolveGreeting();
        String displayName = (principal.getFirstName() != null ? principal.getFirstName() : "")
                + (principal.getLastName() != null && !principal.getLastName().isBlank() ? " " + principal.getLastName() : "");
        displayName = displayName.trim();
        if (displayName.isBlank()) {
            displayName = principal.getUsername() != null ? principal.getUsername() : "Candidate";
        }

        // 2. Fetch Referrals Submitted by this User
        List<ReferralSubmissionEntity> allSubmissions = referralSubmissionRepository.findByReferrerUserId(userId);
        List<ReferralSubmissionEntity> filteredSubmissions = filterByDate(allSubmissions, fromDate, toDate);

        // 3. Fetch Hirr Credit Awards for this User
        List<ReferralCreditAwardRecordEntity> allAwards = creditAwardRepository.findByReferrerUserIdOrderByCreatedAtDesc(userId);

        // 4. Resolve Authoritative Individual Credit Wallet (Module 60)
        Optional<HirrCreditAccountPositionEntity> walletOpt = accountPositionRepository
                .findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, userId);

        BigDecimal availableCredits = walletOpt.map(HirrCreditAccountPositionEntity::getAvailableCredits)
                .orElse(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal pendingCredits = walletOpt.map(HirrCreditAccountPositionEntity::getPendingCredits)
                .orElse(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal reservedCredits = walletOpt.map(HirrCreditAccountPositionEntity::getReservedCredits)
                .orElse(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        boolean restrictionActive = walletOpt.map(HirrCreditAccountPositionEntity::getRecoveryRestrictionActive)
                .orElse(false);
        String walletRef = walletOpt.map(HirrCreditAccountPositionEntity::getAccountReference).orElse("HCA-USR-" + userId);

        // 5. Calculate Referral Performance Metrics
        CandidateReferralMetricsDto metrics = calculateMetrics(filteredSubmissions, allAwards, walletOpt.orElse(null));

        // 6. Build Recent Activity Stream (Latest 10 submissions, masked PII)
        List<CandidateReferralActivityItemDto> recentActivity = buildRecentActivity(filteredSubmissions, allAwards);

        // 7. Discover Eligible Referral Opportunities (Active Campaigns & Reward Bounties)
        List<CandidateReferralCampaignOpportunityDto> opportunities = buildCampaignOpportunities(userId);

        return CandidateReferralDashboardDto.builder()
                .candidateUserId(userId)
                .candidateDisplayName(displayName)
                .candidateEmail(principal.getEmail())
                .greeting(greeting)
                .metrics(metrics)
                .walletReference(walletRef)
                .availableCredits(availableCredits)
                .pendingCredits(pendingCredits)
                .reservedCredits(reservedCredits)
                .lifetimeEarnedCredits(metrics.getHirrCreditsEarned())
                .recoveryRestrictionActive(restrictionActive)
                .recentActivity(recentActivity)
                .eligibleCampaignOpportunities(opportunities)
                .build();
    }

    private CandidateReferralMetricsDto calculateMetrics(
            List<ReferralSubmissionEntity> submissions,
            List<ReferralCreditAwardRecordEntity> awards,
            HirrCreditAccountPositionEntity wallet
    ) {
        long totalSubmitted = submissions.size();
        long inProgress = 0;
        long qualified = 0;
        long hired = 0;

        for (ReferralSubmissionEntity sub : submissions) {
            ReferralStatus status = sub.getSubmissionStatus();
            ReferralLifecycleState lifecycle = sub.getLifecycleStatus();
            if (lifecycle == ReferralLifecycleState.COMPLETED) {
                hired++;
                qualified++;
            } else if (lifecycle == ReferralLifecycleState.ELIGIBLE
                    || lifecycle == ReferralLifecycleState.APPLICATION_LINKED
                    || status == ReferralStatus.ACCEPTED) {
                qualified++;
            } else if (status == ReferralStatus.SUBMITTED || status == ReferralStatus.UNDER_REVIEW
                    || lifecycle == ReferralLifecycleState.IN_RECRUITMENT
                    || lifecycle == ReferralLifecycleState.REQUIRES_REVIEW) {
                inProgress++;
            }
        }

        long rewardsEligible = awards.stream()
                .filter(a -> a.getLifecycleState() == CreditRewardLifecycleState.APPROVED
                        || a.getLifecycleState() == CreditRewardLifecycleState.PENDING
                        || a.getLifecycleState() == CreditRewardLifecycleState.AVAILABLE)
                .count();

        long rewardsPendingMaturation = awards.stream()
                .filter(a -> a.getLifecycleState() == CreditRewardLifecycleState.PENDING)
                .count();

        BigDecimal earnedFromAwards = awards.stream()
                .filter(a -> a.getLifecycleState() != CreditRewardLifecycleState.CANCELLED
                        && a.getLifecycleState() != CreditRewardLifecycleState.REVERSED)
                .map(ReferralCreditAwardRecordEntity::getCreditQuantity)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal avail = wallet != null ? safeScale(wallet.getAvailableCredits()) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal pend = wallet != null ? safeScale(wallet.getPendingCredits()) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal resv = wallet != null ? safeScale(wallet.getReservedCredits()) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        return CandidateReferralMetricsDto.builder()
                .totalReferralsSubmitted(totalSubmitted)
                .referralsInProgress(inProgress)
                .referralsQualified(qualified)
                .referralsHired(hired)
                .rewardsEligible(rewardsEligible)
                .rewardsPendingMaturation(rewardsPendingMaturation)
                .hirrCreditsEarned(earnedFromAwards)
                .hirrCreditsAvailable(avail)
                .hirrCreditsPending(pend)
                .hirrCreditsReserved(resv)
                .build();
    }

    private List<CandidateReferralActivityItemDto> buildRecentActivity(
            List<ReferralSubmissionEntity> submissions,
            List<ReferralCreditAwardRecordEntity> awards
    ) {
        // Map submissionId -> Award
        Map<Long, ReferralCreditAwardRecordEntity> awardMap = new HashMap<>();
        for (ReferralCreditAwardRecordEntity award : awards) {
            if (award.getReferralSubmissionId() != null) {
                awardMap.put(award.getReferralSubmissionId(), award);
            }
        }

        // Sort descending by submittedAt
        List<ReferralSubmissionEntity> sorted = new ArrayList<>(submissions);
        sorted.sort((a, b) -> {
            if (a.getSubmittedAt() == null && b.getSubmittedAt() == null) return 0;
            if (a.getSubmittedAt() == null) return 1;
            if (b.getSubmittedAt() == null) return -1;
            return b.getSubmittedAt().compareTo(a.getSubmittedAt());
        });

        List<CandidateReferralActivityItemDto> items = new ArrayList<>();
        int count = 0;
        for (ReferralSubmissionEntity sub : sorted) {
            if (count++ >= 10) break; // Limit to latest 10 items for the dashboard summary

            String safeLabel = maskCandidateName(sub.getCandidateFirstName(), sub.getCandidateLastName(), sub.getCandidateEmail());
            String jobTitle = resolveJobTitle(sub.getJobId());
            String compName = resolveCompanyName(sub.getCompanyId());
            String campName = resolveCampaignName(sub.getCampaignId());
            String userStatusLabel = resolveUserFacingStatus(sub.getSubmissionStatus(), sub.getLifecycleStatus());

            ReferralCreditAwardRecordEntity award = awardMap.get(sub.getId());
            String rewardStatus = "NONE";
            BigDecimal estCredits = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

            if (award != null) {
                estCredits = safeScale(award.getCreditQuantity());
                if (award.getLifecycleState() == CreditRewardLifecycleState.PENDING) {
                    rewardStatus = "PENDING_MATURATION";
                } else if (award.getLifecycleState() == CreditRewardLifecycleState.AVAILABLE) {
                    rewardStatus = "AVAILABLE";
                } else if (award.getLifecycleState() == CreditRewardLifecycleState.APPROVED) {
                    rewardStatus = "APPROVED";
                } else if (award.getLifecycleState() == CreditRewardLifecycleState.REVERSED) {
                    rewardStatus = "REVERSED";
                }
            } else if (sub.getSubmissionStatus() == ReferralStatus.SUBMITTED || sub.getSubmissionStatus() == ReferralStatus.UNDER_REVIEW) {
                rewardStatus = "QUALIFICATION_PENDING";
            }

            items.add(CandidateReferralActivityItemDto.builder()
                    .submissionId(sub.getId())
                    .safeDisplayLabel(safeLabel)
                    .jobId(sub.getJobId())
                    .jobTitle(jobTitle)
                    .companyId(sub.getCompanyId())
                    .companyName(compName)
                    .campaignId(sub.getCampaignId())
                    .campaignName(campName)
                    .submissionStatus(sub.getSubmissionStatus())
                    .userFacingStatusLabel(userStatusLabel)
                    .eligibilityStatus(sub.getEligibilityStatus())
                    .submittedAt(sub.getSubmittedAt())
                    .reviewedAt(sub.getReviewedAt())
                    .rewardStatus(rewardStatus)
                    .estimatedRewardCredits(estCredits)
                    .build());
        }

        return items;
    }

    private List<CandidateReferralCampaignOpportunityDto> buildCampaignOpportunities(Long userId) {
        // Query active campaigns
        List<ReferralCampaignEntity> activeCampaigns = referralCampaignRepository.findAll().stream()
                .filter(c -> c.getStatus() == ReferralCampaignStatus.ACTIVE)
                .limit(6)
                .toList();

        List<CandidateReferralCampaignOpportunityDto> result = new ArrayList<>();
        for (ReferralCampaignEntity camp : activeCampaigns) {
            String compName = resolveCompanyName(camp.getCompanyId());

            // Look up primary bounty rule to show reward headline
            List<ReferralBountyRuleEntity> rules = bountyRuleRepository
                    .findByCompanyIdAndCampaignIdOrderByRulePriorityDescCreatedAtDesc(camp.getCompanyId(), camp.getId());
            BigDecimal rewardCredits = camp.getBountyAmount() != null && camp.getBountyAmount().compareTo(BigDecimal.ZERO) > 0
                    ? camp.getBountyAmount().setScale(2, RoundingMode.HALF_UP)
                    : new BigDecimal("500.00");
            if (!rules.isEmpty()) {
                ReferralBountyRuleEntity rule = rules.stream()
                        .filter(r -> r.getStatus() == BountyRuleStatus.ACTIVE)
                        .findFirst()
                        .orElse(rules.get(0));
                if (rule.getCreditRewardQuantity() != null && rule.getCreditRewardQuantity().compareTo(BigDecimal.ZERO) > 0) {
                    rewardCredits = rule.getCreditRewardQuantity().setScale(2, RoundingMode.HALF_UP);
                } else if (rule.getBountyAmount() != null && rule.getBountyAmount().compareTo(BigDecimal.ZERO) > 0) {
                    rewardCredits = rule.getBountyAmount().setScale(2, RoundingMode.HALF_UP);
                }
            }

            // Find or resolve shareable token for this user
            Optional<ReferralLinkEntity> linkOpt = referralLinkRepository
                    .findByCompanyIdAndReferrerUserId(camp.getCompanyId(), userId)
                    .stream()
                    .filter(l -> Objects.equals(l.getCampaignId(), camp.getId()))
                    .findFirst();

            String token = linkOpt.map(ReferralLinkEntity::getToken).orElse(null);
            String shareUrl = token != null ? "/referral/claim?token=" + token : null;

            result.add(CandidateReferralCampaignOpportunityDto.builder()
                    .campaignId(camp.getId())
                    .campaignCode(camp.getCampaignCode())
                    .name(camp.getName())
                    .description(camp.getDescription())
                    .companyId(camp.getCompanyId())
                    .companyName(compName)
                    .rewardHeadline("Earn " + rewardCredits + " Hirr Credits")
                    .rewardCredits(rewardCredits)
                    .startDate(camp.getStartDate())
                    .endDate(camp.getEndDate())
                    .status(camp.getStatus().name())
                    .shareableToken(token)
                    .shareableUrl(shareUrl)
                    .build());
        }

        return result;
    }

    private String maskCandidateName(String firstName, String lastName, String email) {
        if (firstName != null && !firstName.isBlank()) {
            String fn = firstName.trim();
            String maskedFn = fn.length() > 1 ? fn.charAt(0) + "***" : fn;
            if (lastName != null && !lastName.isBlank()) {
                String ln = lastName.trim();
                String maskedLn = ln.length() > 1 ? ln.charAt(0) + "***" : ln;
                return maskedFn + " " + maskedLn;
            }
            return maskedFn;
        }
        if (email != null && email.contains("@")) {
            String[] parts = email.split("@", 2);
            String userPart = parts[0];
            String maskedUser = userPart.length() > 2 ? userPart.substring(0, 2) + "***" : userPart + "***";
            return maskedUser + "@" + parts[1];
        }
        return "Referred Candidate";
    }

    private String resolveUserFacingStatus(ReferralStatus status, ReferralLifecycleState lifecycle) {
        if (lifecycle == ReferralLifecycleState.COMPLETED) {
            return "Successfully Hired!";
        }
        if (lifecycle == ReferralLifecycleState.IN_RECRUITMENT) {
            return "Interviewing";
        }
        if (lifecycle == ReferralLifecycleState.ELIGIBLE || lifecycle == ReferralLifecycleState.APPLICATION_LINKED) {
            return "Milestone Qualified";
        }
        if (status == null) return "Submitted";
        return switch (status) {
            case SUBMITTED -> "Submitted — Under Review";
            case UNDER_REVIEW -> "In Review";
            case ACCEPTED -> "Referral Accepted";
            case DISQUALIFIED -> "Not Eligible";
            case EXPIRED -> "Campaign Closed";
            case ARCHIVED -> "Archived";
        };
    }

    private String resolveJobTitle(Long jobId) {
        if (jobId == null) return "General Referral";
        return jobPostingRepository.findById(jobId).map(JobPosting::getTitle).orElse("Job #" + jobId);
    }

    private String resolveCompanyName(Long companyId) {
        if (companyId == null) return "Partner Company";
        return companyRepository.findById(companyId).map(Company::getName).orElse("Company #" + companyId);
    }

    private String resolveCampaignName(Long campaignId) {
        if (campaignId == null) return "Standard Referral Program";
        return referralCampaignRepository.findById(campaignId).map(ReferralCampaignEntity::getName).orElse("Campaign #" + campaignId);
    }

    private List<ReferralSubmissionEntity> filterByDate(List<ReferralSubmissionEntity> subs, LocalDateTime from, LocalDateTime to) {
        if (from == null && to == null) return subs;
        return subs.stream().filter(s -> {
            if (s.getSubmittedAt() == null) return false;
            if (from != null && s.getSubmittedAt().isBefore(from)) return false;
            if (to != null && s.getSubmittedAt().isAfter(to)) return false;
            return true;
        }).toList();
    }

    private String resolveGreeting() {
        int hour = LocalTime.now().getHour();
        if (hour < 12) return "Good morning";
        if (hour < 17) return "Good afternoon";
        return "Good evening";
    }

    private BigDecimal safeScale(BigDecimal val) {
        return val != null ? val.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    private UserPrincipal requireAuthenticatedPrincipal(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authenticated candidate UserPrincipal is required");
        }
        return principal;
    }
}
