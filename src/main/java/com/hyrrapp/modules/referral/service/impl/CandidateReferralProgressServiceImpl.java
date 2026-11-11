package com.hyrrapp.modules.referral.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository;
import com.hyrrapp.modules.referral.dto.CandidateReferralProgressItemDto;
import com.hyrrapp.modules.referral.dto.CandidateReferralProgressSummaryDto;
import com.hyrrapp.modules.referral.dto.ReferralProgressMilestoneDto;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.lifecycle.entity.ReferralLifecycleHistoryEntity;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.lifecycle.repository.ReferralLifecycleHistoryRepository;
import com.hyrrapp.modules.referral.model.ReferralStatus;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.service.CandidateReferralProgressService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Production implementation of Module 75: Referral Progress Tracker & Candidate Lifecycle Visualization.
 *
 * Guarantees:
 * 1. Read-only operation: never mutates recruitment, referral, or financial state.
 * 2. Strict Object-Level Ownership: Candidates can only query progress for referrals they submitted.
 * 3. Privacy Preservation: Confidential recruiter notes, interview feedback, and internal fraud signals are excluded.
 * 4. Authoritative Progression: Milestones and timelines are reconstructed strictly from persisted submissions,
 *    lifecycle history, and verified credit award records.
 * 5. Safe Unknown Status Fallback: Unrecognized states fall back to safe generic representations.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CandidateReferralProgressServiceImpl implements CandidateReferralProgressService {

    private final ReferralSubmissionRepository referralSubmissionRepository;
    private final ReferralLifecycleHistoryRepository lifecycleHistoryRepository;
    private final ReferralCreditAwardRecordRepository creditAwardRepository;
    private final ReferralCampaignRepository campaignRepository;
    private final JobPostingRepository jobPostingRepository;
    private final CompanyRepository companyRepository;

    @Override
    @Transactional(readOnly = true)
    public CandidateReferralProgressSummaryDto getProgressSummary(Authentication authentication) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        Long userId = principal.getId();

        List<ReferralSubmissionEntity> submissions = referralSubmissionRepository.findByReferrerUserId(userId);
        List<ReferralCreditAwardRecordEntity> awards = creditAwardRepository.findByReferrerUserIdOrderByCreatedAtDesc(userId);

        long total = submissions.size();
        long inProgress = 0;
        long qualifiedOrHired = 0;

        for (ReferralSubmissionEntity sub : submissions) {
            ReferralLifecycleState state = sub.getLifecycleStatus();
            if (state == ReferralLifecycleState.COMPLETED || sub.getSubmissionStatus() == ReferralStatus.ACCEPTED) {
                qualifiedOrHired++;
            } else if (!state.isTerminal()) {
                inProgress++;
            }
        }

        long rewardsActive = awards.stream()
                .filter(a -> a.getLifecycleState() == CreditRewardLifecycleState.AVAILABLE
                        || a.getLifecycleState() == CreditRewardLifecycleState.PENDING)
                .count();

        return CandidateReferralProgressSummaryDto.builder()
                .totalReferrals(total)
                .progressing(inProgress)
                .qualifiedOrHired(qualifiedOrHired)
                .rewardsMaturedOrAvailable(rewardsActive)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CandidateReferralProgressItemDto> getReferralProgressList(
            Authentication authentication,
            String stageFilter,
            Pageable pageable
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        Long userId = principal.getId();

        List<ReferralSubmissionEntity> allSubmissions = referralSubmissionRepository.findByReferrerUserId(userId);

        // Pre-fetch awards for this referrer
        List<ReferralCreditAwardRecordEntity> allAwards = creditAwardRepository.findByReferrerUserIdOrderByCreatedAtDesc(userId);
        Map<Long, ReferralCreditAwardRecordEntity> awardMap = new HashMap<>();
        for (ReferralCreditAwardRecordEntity award : allAwards) {
            if (award.getReferralSubmissionId() != null) {
                awardMap.putIfAbsent(award.getReferralSubmissionId(), award);
            }
        }

        // Sort descending by submittedAt
        List<ReferralSubmissionEntity> sorted = new ArrayList<>(allSubmissions);
        sorted.sort((a, b) -> {
            if (a.getSubmittedAt() == null && b.getSubmittedAt() == null) return 0;
            if (a.getSubmittedAt() == null) return 1;
            if (b.getSubmittedAt() == null) return -1;
            return b.getSubmittedAt().compareTo(a.getSubmittedAt());
        });

        // Filter by stage
        List<CandidateReferralProgressItemDto> items = new ArrayList<>();
        for (ReferralSubmissionEntity sub : sorted) {
            if (!matchesFilter(sub, awardMap.get(sub.getId()), stageFilter)) {
                continue;
            }
            items.add(mapToProgressItemDto(sub, awardMap.get(sub.getId()), false));
        }

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), items.size());
        List<CandidateReferralProgressItemDto> pageContent = (start <= items.size()) ? items.subList(start, end) : Collections.emptyList();

        return new PageImpl<>(pageContent, pageable, items.size());
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateReferralProgressItemDto getReferralProgressDetail(
            Authentication authentication,
            Long submissionId
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        Long userId = principal.getId();

        if (submissionId == null) {
            throw new IllegalArgumentException("Submission ID cannot be null");
        }

        ReferralSubmissionEntity sub = referralSubmissionRepository.findById(submissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Referral record not found with id: " + submissionId));

        // Strict Ownership Enforcement
        if (!Objects.equals(sub.getReferrerUserId(), userId)) {
            log.warn("Security violation: User id={} attempted to inspect referral id={} owned by userId={}",
                    userId, submissionId, sub.getReferrerUserId());
            throw new AccessDeniedException("Unauthorized to view referral progress for submission id: " + submissionId);
        }

        // Fetch associated reward if any
        Optional<ReferralCreditAwardRecordEntity> awardOpt = creditAwardRepository.findByReferrerUserIdOrderByCreatedAtDesc(userId).stream()
                .filter(a -> Objects.equals(a.getReferralSubmissionId(), submissionId))
                .findFirst();

        // Build item with full chronological milestone timeline
        return mapToProgressItemDto(sub, awardOpt.orElse(null), true);
    }

    private CandidateReferralProgressItemDto mapToProgressItemDto(
            ReferralSubmissionEntity sub,
            ReferralCreditAwardRecordEntity award,
            boolean includeDetailedTimeline
    ) {
        String safeLabel = maskCandidateName(sub.getCandidateFirstName(), sub.getCandidateLastName(), sub.getCandidateEmail());
        String compName = resolveCompanyName(sub.getCompanyId());
        String campName = resolveCampaignName(sub.getCampaignId());
        String jobTitle = resolveJobTitle(sub.getJobId());

        ReferralLifecycleState state = sub.getLifecycleStatus();
        boolean isTerminal = state != null && state.isTerminal();
        boolean isHired = state == ReferralLifecycleState.COMPLETED;

        String stageCode = state != null ? state.name() : "SUBMITTED";
        String stageLabel = resolveUserFacingStageLabel(state, sub.getSubmissionStatus());
        String nextGuidance = resolveNextGuidance(state);

        RewardProjection reward = resolveRewardProjection(award, sub.getCampaignId(), isHired, isTerminal);

        // Fetch lifecycle history events to compute milestone timestamps
        List<ReferralLifecycleHistoryEntity> history = includeDetailedTimeline
                ? lifecycleHistoryRepository.findByReferralSubmissionIdOrderByOccurredAtDesc(sub.getId())
                : Collections.emptyList();

        LocalDateTime latestUpdate = sub.getReviewedAt() != null ? sub.getReviewedAt() : sub.getSubmittedAt();
        if (!history.isEmpty() && history.get(0).getOccurredAt() != null) {
            latestUpdate = history.get(0).getOccurredAt();
        }

        List<ReferralProgressMilestoneDto> timeline = includeDetailedTimeline
                ? buildChronologicalTimeline(sub, history, award, state)
                : Collections.emptyList();

        return CandidateReferralProgressItemDto.builder()
                .submissionId(sub.getId())
                .displayCandidateLabel(safeLabel)
                .campaignId(sub.getCampaignId())
                .campaignName(campName)
                .companyId(sub.getCompanyId())
                .companyName(compName)
                .jobId(sub.getJobId())
                .jobTitle(jobTitle)
                .submittedAt(sub.getSubmittedAt())
                .latestUpdateAt(latestUpdate)
                .currentStageCode(stageCode)
                .currentStageLabel(stageLabel)
                .nextMilestoneGuidance(nextGuidance)
                .isTerminal(isTerminal)
                .isSuccessful(isHired)
                .rewardStatus(reward.status())
                .rewardDescription(reward.description())
                .rewardCredits(reward.credits())
                .timeline(timeline)
                .build();
    }

    private List<ReferralProgressMilestoneDto> buildChronologicalTimeline(
            ReferralSubmissionEntity sub,
            List<ReferralLifecycleHistoryEntity> history,
            ReferralCreditAwardRecordEntity award,
            ReferralLifecycleState state
    ) {
        // Map history events by destination state for authoritative timestamps
        Map<ReferralLifecycleState, LocalDateTime> stateTimeMap = new HashMap<>();
        for (ReferralLifecycleHistoryEntity h : history) {
            if (h.getToState() != null && h.getOccurredAt() != null) {
                stateTimeMap.putIfAbsent(h.getToState(), h.getOccurredAt());
            }
        }

        List<ReferralProgressMilestoneDto> milestones = new ArrayList<>();

        // 1. Referral Received & Recorded
        milestones.add(ReferralProgressMilestoneDto.builder()
                .stepNumber(1)
                .milestoneKey("REFERRAL_RECORDED")
                .title("Referral Submitted & Verified")
                .description("Referral received with verified candidate attribution.")
                .status("COMPLETED")
                .occurredAt(sub.getSubmittedAt())
                .build());

        // 2. Application & Eligibility Review
        boolean m2Done = state == ReferralLifecycleState.COMPLETED
                || state == ReferralLifecycleState.IN_RECRUITMENT
                || state == ReferralLifecycleState.ELIGIBLE
                || state == ReferralLifecycleState.APPLICATION_LINKED
                || state == ReferralLifecycleState.CANDIDATE_ACCEPTED;

        boolean m2Current = state == ReferralLifecycleState.SUBMITTED
                || state == ReferralLifecycleState.PENDING_CANDIDATE_ACTION
                || state == ReferralLifecycleState.ELIGIBILITY_PENDING
                || state == ReferralLifecycleState.REQUIRES_REVIEW
                || sub.getSubmissionStatus() == ReferralStatus.UNDER_REVIEW;

        boolean m2Failed = (state == ReferralLifecycleState.DISQUALIFIED || state == ReferralLifecycleState.CANCELLED) && !m2Done;

        LocalDateTime m2Time = stateTimeMap.get(ReferralLifecycleState.ELIGIBLE);
        if (m2Time == null) m2Time = stateTimeMap.get(ReferralLifecycleState.APPLICATION_LINKED);
        if (m2Time == null) m2Time = sub.getReviewedAt();

        milestones.add(ReferralProgressMilestoneDto.builder()
                .stepNumber(2)
                .milestoneKey("APPLICATION_REVIEW")
                .title("Profile & Eligibility Review")
                .description(m2Failed ? "Referral did not meet initial screening criteria." : "Recruiting team verifies profile suitability and eligibility.")
                .status(m2Done ? "COMPLETED" : (m2Failed ? "INELIGIBLE" : (m2Current ? "CURRENT" : "UPCOMING")))
                .occurredAt(m2Done || m2Failed ? m2Time : null)
                .build());

        // 3. Interview & Assessment
        boolean m3Done = state == ReferralLifecycleState.COMPLETED;
        boolean m3Current = state == ReferralLifecycleState.IN_RECRUITMENT;
        boolean m3Failed = (state == ReferralLifecycleState.DISQUALIFIED || state == ReferralLifecycleState.CANCELLED) && m2Done && !m3Done;
        LocalDateTime m3Time = stateTimeMap.get(ReferralLifecycleState.IN_RECRUITMENT);

        milestones.add(ReferralProgressMilestoneDto.builder()
                .stepNumber(3)
                .milestoneKey("INTERVIEW_ASSESSMENT")
                .title("Interviews & Assessment")
                .description(m3Failed ? "Interviews concluded without hiring offer." : "Candidate participates in structured evaluation with the hiring team.")
                .status(m3Done ? "COMPLETED" : (m3Failed ? "INELIGIBLE" : (m3Current ? "CURRENT" : "UPCOMING")))
                .occurredAt(m3Done || m3Current || m3Failed ? m3Time : null)
                .build());

        // 4. Hiring Outcome & Offer
        boolean m4Done = state == ReferralLifecycleState.COMPLETED;
        boolean m4Failed = (state == ReferralLifecycleState.DISQUALIFIED || state == ReferralLifecycleState.CANCELLED || state == ReferralLifecycleState.EXPIRED);
        LocalDateTime m4Time = stateTimeMap.get(ReferralLifecycleState.COMPLETED);

        milestones.add(ReferralProgressMilestoneDto.builder()
                .stepNumber(4)
                .milestoneKey("HIRING_OUTCOME")
                .title("Hiring Outcome")
                .description(m4Done ? "Offer accepted and joining confirmed!" : (m4Failed ? "Referral closed without placement." : "Awaiting final hiring decision."))
                .status(m4Done ? "COMPLETED" : (m4Failed ? "INELIGIBLE" : "UPCOMING"))
                .occurredAt(m4Done ? m4Time : null)
                .build());

        // 5. Reward Processing & Maturation
        String m5Status = "UPCOMING";
        String m5Desc = "Reward will be confirmed upon successful candidate placement.";
        LocalDateTime m5Time = null;

        if (award != null) {
            m5Time = award.getCreatedAt();
            CreditRewardLifecycleState rState = award.getLifecycleState();
            BigDecimal creds = safeScale(award.getCreditQuantity());
            if (rState == CreditRewardLifecycleState.AVAILABLE) {
                m5Status = "COMPLETED";
                m5Desc = "+" + creds + " Hirr Credits available in your wallet.";
            } else if (rState == CreditRewardLifecycleState.PENDING) {
                m5Status = "CURRENT";
                m5Desc = "+" + creds + " Hirr Credits approved and currently maturing.";
            } else if (rState == CreditRewardLifecycleState.APPROVED || rState == CreditRewardLifecycleState.ELIGIBLE) {
                m5Status = "CURRENT";
                m5Desc = "Reward approved for " + creds + " Hirr Credits; pending maturation hold.";
            } else if (rState == CreditRewardLifecycleState.REVERSED) {
                m5Status = "INELIGIBLE";
                m5Desc = "Credit award was adjusted or reversed.";
            }
        } else if (m4Failed) {
            m5Status = "INELIGIBLE";
            m5Desc = "Referral closed without qualifying for rewards.";
        }

        milestones.add(ReferralProgressMilestoneDto.builder()
                .stepNumber(5)
                .milestoneKey("REWARD_CONFIRMATION")
                .title("Hirr Credits Reward")
                .description(m5Desc)
                .status(m5Status)
                .occurredAt(m5Time)
                .build());

        return milestones;
    }

    private RewardProjection resolveRewardProjection(
            ReferralCreditAwardRecordEntity award,
            Long campaignId,
            boolean isHired,
            boolean isTerminal
    ) {
        if (award != null) {
            BigDecimal qty = safeScale(award.getCreditQuantity());
            CreditRewardLifecycleState state = award.getLifecycleState();
            if (state == CreditRewardLifecycleState.AVAILABLE) {
                return new RewardProjection("AVAILABLE", "+" + qty + " Credits Available in Wallet", qty);
            }
            if (state == CreditRewardLifecycleState.PENDING) {
                return new RewardProjection("PENDING_MATURATION", "+" + qty + " Credits Maturing", qty);
            }
            if (state == CreditRewardLifecycleState.APPROVED || state == CreditRewardLifecycleState.ELIGIBLE) {
                return new RewardProjection("PENDING_EVALUATION", "+" + qty + " Credits Approved", qty);
            }
            if (state == CreditRewardLifecycleState.REVERSED) {
                return new RewardProjection("REVERSED", "Reward Reversed", BigDecimal.ZERO);
            }
        }

        if (isTerminal && !isHired) {
            return new RewardProjection("NOT_QUALIFIED", "Closed — Not Qualified", BigDecimal.ZERO);
        }

        BigDecimal projectedBounty = BigDecimal.ZERO;
        if (campaignId != null) {
            try {
                projectedBounty = campaignRepository.findById(campaignId)
                        .map(c -> c.getBountyAmount() != null ? safeScale(c.getBountyAmount()) : BigDecimal.ZERO)
                        .orElse(BigDecimal.ZERO);
            } catch (Exception ex) {
                log.debug("Unable to resolve projected bounty for campaignId={}", campaignId);
            }
        }

        return new RewardProjection(
                "NOT_YET_QUALIFIED",
                projectedBounty.compareTo(BigDecimal.ZERO) > 0
                        ? "+" + projectedBounty + " Credits upon Milestone Maturation"
                        : "Awaiting Milestone Qualification",
                projectedBounty
        );
    }

    private String resolveUserFacingStageLabel(ReferralLifecycleState state, ReferralStatus status) {
        if (state == null) return "Submitted — Under Review";
        return switch (state) {
            case DRAFT, SUBMITTED, PENDING_CANDIDATE_ACTION -> "Submitted — Under Review";
            case CANDIDATE_ACCEPTED, ELIGIBILITY_PENDING -> "Initial Screening";
            case ELIGIBLE, APPLICATION_LINKED -> "Profile Qualified & Linked";
            case IN_RECRUITMENT -> "Interview Process Active";
            case REQUIRES_REVIEW -> "In Verification";
            case COMPLETED -> "Successfully Hired!";
            case DISQUALIFIED -> "Closed — Not Eligible";
            case EXPIRED -> "Campaign Closed";
            case CANCELLED -> "Application Withdrawn / Cancelled";
        };
    }

    private String resolveNextGuidance(ReferralLifecycleState state) {
        if (state == null) return "Initial screening review in progress";
        return switch (state) {
            case DRAFT, SUBMITTED, PENDING_CANDIDATE_ACTION, ELIGIBILITY_PENDING -> "Initial candidate profile screening by recruiter";
            case CANDIDATE_ACCEPTED, ELIGIBLE, APPLICATION_LINKED -> "Candidate application linked; team scheduling initial interviews";
            case IN_RECRUITMENT -> "Candidate participating in interviews with hiring managers";
            case REQUIRES_REVIEW -> "Reviewing recruitment verification evidence";
            case COMPLETED -> "Milestone achieved; reward credited to wallet";
            case DISQUALIFIED, CANCELLED, EXPIRED -> "No further action pending";
        };
    }

    private boolean matchesFilter(
            ReferralSubmissionEntity sub,
            ReferralCreditAwardRecordEntity award,
            String stageFilter
    ) {
        if (stageFilter == null || stageFilter.isBlank() || "ALL".equalsIgnoreCase(stageFilter.trim())) {
            return true;
        }
        String filter = stageFilter.trim().toUpperCase();
        ReferralLifecycleState state = sub.getLifecycleStatus();
        boolean isTerminal = state != null && state.isTerminal();

        return switch (filter) {
            case "ACTIVE", "IN_PROGRESS" -> !isTerminal;
            case "COMPLETED", "QUALIFIED" -> state == ReferralLifecycleState.COMPLETED || sub.getSubmissionStatus() == ReferralStatus.ACCEPTED;
            case "CLOSED", "DISQUALIFIED", "TERMINAL" -> isTerminal;
            case "REWARDS" -> award != null && (award.getLifecycleState() == CreditRewardLifecycleState.AVAILABLE
                    || award.getLifecycleState() == CreditRewardLifecycleState.PENDING
                    || award.getLifecycleState() == CreditRewardLifecycleState.APPROVED);
            default -> true;
        };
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

    private String resolveJobTitle(Long jobId) {
        if (jobId == null) return "General Referral";
        return jobPostingRepository.findById(jobId).map(JobPosting::getTitle).orElse("Job #" + jobId);
    }

    private String resolveCompanyName(Long companyId) {
        if (companyId == null) return "Partner Company";
        return companyRepository.findById(companyId).map(Company::getName).orElse("Company #" + companyId);
    }

    private String resolveCampaignName(Long campaignId) {
        if (campaignId == null) return "Referral Campaign";
        return campaignRepository.findById(campaignId).map(ReferralCampaignEntity::getName).orElse("Campaign #" + campaignId);
    }

    private BigDecimal safeScale(BigDecimal val) {
        return val != null ? val.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    private UserPrincipal requireAuthenticatedPrincipal(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authenticated candidate session is required");
        }
        return principal;
    }

    private record RewardProjection(String status, String description, BigDecimal credits) {}
}

