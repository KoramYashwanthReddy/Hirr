package com.hyrrapp.modules.referral.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.RateLimitExceededException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.referral.dto.CandidateCampaignDiscoveryDto;
import com.hyrrapp.modules.referral.dto.CandidateReferralLinkResponseDto;
import com.hyrrapp.modules.referral.dto.CreateOrGetReferralLinkRequest;
import com.hyrrapp.modules.referral.entity.ReferralBountyRuleEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignJobEntity;
import com.hyrrapp.modules.referral.entity.ReferralLinkEntity;
import com.hyrrapp.modules.referral.entity.ReferralTokenEntity;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.model.BountyRuleStatus;
import com.hyrrapp.modules.referral.model.ReferralAttributionType;
import com.hyrrapp.modules.referral.model.ReferralCampaignJobStatus;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.TokenScope;
import com.hyrrapp.modules.referral.model.TokenStatus;
import com.hyrrapp.modules.referral.repository.ReferralBountyRuleRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignJobRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralLinkRepository;
import com.hyrrapp.modules.referral.repository.ReferralTokenRepository;
import com.hyrrapp.modules.referral.security.SecureReferralTokenGenerator;
import com.hyrrapp.modules.referral.security.SecureTokenGenerationResult;
import com.hyrrapp.modules.referral.service.CandidateReferralSharingService;
import com.hyrrapp.modules.velocity.dto.VelocityCheckRequest;
import com.hyrrapp.modules.velocity.dto.VelocityDecisionDto;
import com.hyrrapp.modules.velocity.model.VelocityActivityType;
import com.hyrrapp.modules.velocity.service.ReferralVelocityService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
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

/**
 * Production implementation of Module 74: Referral Link Creation, Sharing Drawer & Campaign Discovery UI.
 *
 * Guarantees:
 * 1. Derives referrer identity exclusively from authenticated UserPrincipal context.
 * 2. Idempotent link retrieval: prevents creating duplicate referral links on repeated clicks.
 * 3. Enforces campaign eligibility, publication, and date boundary checks server-side.
 * 4. Generates cryptographically secure referral tokens preserving existing attribution model.
 * 5. Pre-composes safe, customizable sharing templates for Email, WhatsApp, LinkedIn, and Web Share.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CandidateReferralSharingServiceImpl implements CandidateReferralSharingService {

    private final ReferralCampaignRepository referralCampaignRepository;
    private final ReferralCampaignJobRepository campaignJobRepository;
    private final ReferralLinkRepository referralLinkRepository;
    private final ReferralTokenRepository referralTokenRepository;
    private final ReferralBountyRuleRepository bountyRuleRepository;
    private final JobPostingRepository jobPostingRepository;
    private final CompanyRepository companyRepository;
    private final SecureReferralTokenGenerator tokenGenerator;
    private final ReferralVelocityService velocityService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.referral.superadmin.killswitch.service.ReferralEmergencyControlService> emergencyControlServiceProvider;

    @Value("${hyrrapp.referral.public-base-url:http://localhost:8080}")
    private String publicBaseUrl = "http://localhost:8080";

    @Override
    @Transactional(readOnly = true)
    public Page<CandidateCampaignDiscoveryDto> discoverCampaigns(
            Authentication authentication,
            String search,
            Long companyId,
            Pageable pageable
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        Long userId = principal.getId();
        LocalDateTime now = LocalDateTime.now();

        var emergencyService = emergencyControlServiceProvider != null ? emergencyControlServiceProvider.getIfAvailable() : null;
        if (emergencyService != null && emergencyService.isOperationSuspended(
                com.hyrrapp.modules.referral.superadmin.killswitch.model.ReferralEmergencyControlType.CAMPAIGN_PARTICIPATION, null)) {
            return new PageImpl<>(Collections.emptyList(), pageable, 0);
        }

        // 1. Fetch all active campaigns
        List<ReferralCampaignEntity> activeCampaigns = referralCampaignRepository.findAll().stream()
                .filter(c -> c.getStatus() == ReferralCampaignStatus.ACTIVE)
                .filter(c -> c.getStartDate() == null || !now.isBefore(c.getStartDate()))
                .filter(c -> c.getEndDate() == null || !now.isAfter(c.getEndDate()))
                .filter(c -> companyId == null || Objects.equals(c.getCompanyId(), companyId))
                .filter(c -> emergencyService == null || !emergencyService.isOperationSuspended(
                        com.hyrrapp.modules.referral.superadmin.killswitch.model.ReferralEmergencyControlType.CAMPAIGN_PARTICIPATION, c.getId()))
                .toList();

        // 2. Resolve candidate existing links for fast lookup
        List<ReferralLinkEntity> candidateLinks = referralLinkRepository.findByReferrerUserId(userId);
        Map<Long, ReferralLinkEntity> campaignLinkMap = new HashMap<>();
        for (ReferralLinkEntity link : candidateLinks) {
            if ("ACTIVE".equalsIgnoreCase(link.getStatus())) {
                campaignLinkMap.putIfAbsent(link.getCampaignId(), link);
            }
        }

        // 3. Map to DTOs
        List<CandidateCampaignDiscoveryDto> dtos = new ArrayList<>();
        for (ReferralCampaignEntity camp : activeCampaigns) {
            Company company = companyRepository.findById(camp.getCompanyId()).orElse(null);
            String companyName = company != null ? company.getName() : "Partner Company";
            String companyLogo = company != null ? company.getLogoUrl() : null;

            // Resolve primary job
            Long jobId = null;
            String jobTitle = "All Opportunities";
            String jobLocation = "Remote / Multiple";
            String jobType = "Full-time";

            List<ReferralCampaignJobEntity> campJobs = campaignJobRepository
                    .findByCampaignIdAndCompanyIdAndStatusOrderByDisplayPriorityDescCreatedAtDesc(
                            camp.getId(), camp.getCompanyId(), ReferralCampaignJobStatus.ACTIVE);
            if (!campJobs.isEmpty()) {
                jobId = campJobs.get(0).getJobId();
                JobPosting job = jobPostingRepository.findById(jobId).orElse(null);
                if (job != null) {
                    jobTitle = job.getTitle();
                    jobLocation = job.getLocation() != null ? job.getLocation() : jobLocation;
                    jobType = job.getEmploymentType() != null ? job.getEmploymentType() : jobType;
                }
            }

            // Resolve published bounty rule
            BountyDetails bounty = resolveBountyDetails(camp);

            // Existing link check
            ReferralLinkEntity existingLink = campaignLinkMap.get(camp.getId());
            boolean hasLink = existingLink != null;
            String token = hasLink ? existingLink.getToken() : null;
            String shareUrl = hasLink ? "/referral/claim?token=" + token : null;

            // Search filter keyword
            if (search != null && !search.isBlank()) {
                String q = search.trim().toLowerCase();
                boolean matches = camp.getName().toLowerCase().contains(q)
                        || (camp.getDescription() != null && camp.getDescription().toLowerCase().contains(q))
                        || companyName.toLowerCase().contains(q)
                        || jobTitle.toLowerCase().contains(q);
                if (!matches) {
                    continue;
                }
            }

            dtos.add(CandidateCampaignDiscoveryDto.builder()
                    .campaignId(camp.getId())
                    .campaignCode(camp.getCampaignCode())
                    .campaignName(camp.getName())
                    .description(camp.getDescription())
                    .companyId(camp.getCompanyId())
                    .companyName(companyName)
                    .companyLogoUrl(companyLogo)
                    .jobId(jobId)
                    .jobTitle(jobTitle)
                    .jobLocation(jobLocation)
                    .employmentType(jobType)
                    .rewardHeadline("Earn " + bounty.credits() + " " + bounty.currency())
                    .rewardCredits(bounty.credits())
                    .rewardCurrency(bounty.currency())
                    .startDate(camp.getStartDate())
                    .endDate(camp.getEndDate())
                    .status(camp.getStatus().name())
                    .hasActiveLink(hasLink)
                    .existingToken(token)
                    .shareableUrl(shareUrl)
                    .build());
        }

        // Apply pagination
        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), dtos.size());
        List<CandidateCampaignDiscoveryDto> pageContent = (start <= dtos.size()) ? dtos.subList(start, end) : Collections.emptyList();

        return new PageImpl<>(pageContent, pageable, dtos.size());
    }

    @Override
    @Transactional
    public CandidateReferralLinkResponseDto createOrGetReferralLink(
            Authentication authentication,
            CreateOrGetReferralLinkRequest request
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        Long userId = principal.getId();

        if (request == null || request.getCampaignId() == null) {
            throw new ReferralValidationException("Campaign ID must be provided");
        }

        ReferralCampaignEntity campaign = referralCampaignRepository.findById(request.getCampaignId())
                .orElseThrow(() -> new ResourceNotFoundException("Referral campaign not found with id: " + request.getCampaignId()));

        // Server-side eligibility enforcement
        if (campaign.getStatus() != ReferralCampaignStatus.ACTIVE) {
            throw new ReferralValidationException("Referral campaign is not currently active");
        }
        if (campaign.getEndDate() != null && LocalDateTime.now().isAfter(campaign.getEndDate())) {
            throw new ReferralValidationException("Referral campaign has expired");
        }

        var emergencyService = emergencyControlServiceProvider != null ? emergencyControlServiceProvider.getIfAvailable() : null;
        if (emergencyService != null) {
            emergencyService.assertOperationAllowed(
                    com.hyrrapp.modules.referral.superadmin.killswitch.model.ReferralEmergencyControlType.CAMPAIGN_PARTICIPATION,
                    campaign.getId()
            );
            emergencyService.assertOperationAllowed(
                    com.hyrrapp.modules.referral.superadmin.killswitch.model.ReferralEmergencyControlType.NEW_REFERRAL_SUBMISSIONS,
                    campaign.getId()
            );
        }

        Long targetJobId = request.getJobId();
        if (targetJobId == null) {
            // Pick campaign primary job if available
            List<ReferralCampaignJobEntity> campJobs = campaignJobRepository
                    .findByCampaignIdAndCompanyIdAndStatusOrderByDisplayPriorityDescCreatedAtDesc(
                            campaign.getId(), campaign.getCompanyId(), ReferralCampaignJobStatus.ACTIVE);
            if (!campJobs.isEmpty()) {
                targetJobId = campJobs.get(0).getJobId();
            }
        }

        // 1. Idempotent check: Reuse existing active link
        List<ReferralLinkEntity> existingLinks = referralLinkRepository
                .findByCompanyIdAndReferrerUserId(campaign.getCompanyId(), userId);

        final Long finalJobId = targetJobId;
        Optional<ReferralLinkEntity> existingActive = existingLinks.stream()
                .filter(l -> Objects.equals(l.getCampaignId(), campaign.getId()))
                .filter(l -> "ACTIVE".equalsIgnoreCase(l.getStatus()))
                .filter(l -> finalJobId == null || Objects.equals(l.getJobId(), finalJobId))
                .findFirst();

        ReferralLinkEntity link;
        boolean reusedExisting = false;

        if (existingActive.isPresent()) {
            link = existingActive.get();
            reusedExisting = true;
            log.info("Reusing existing referral link id={} for userId={} campaignId={}",
                    link.getId(), userId, campaign.getId());
        } else {
            VelocityDecisionDto velocityDecision = velocityService.checkVelocity(VelocityCheckRequest.builder()
                    .activityType(VelocityActivityType.REFERRAL_LINK_CREATE)
                    .actorId(userId.toString())
                    .companyId(campaign.getCompanyId())
                    .resourceId(campaign.getId().toString())
                    .build());
            if (!velocityDecision.isAllowed()) {
                throw new RateLimitExceededException(velocityDecision.getRetryAfterSeconds(),
                        "Referral link creation rate limit exceeded");
            }
            // Generate cryptographically secure token
            SecureTokenGenerationResult tokenResult = tokenGenerator.generateToken();
            String tokenValue = tokenResult.getTokenValue();

            ReferralLinkEntity newLink = ReferralLinkEntity.builder()
                    .companyId(campaign.getCompanyId())
                    .campaignId(campaign.getId())
                    .jobId(finalJobId)
                    .referrerUserId(userId)
                    .token(tokenValue)
                    .attributionType(ReferralAttributionType.DIRECT_LINK)
                    .status("ACTIVE")
                    .clickCount(0)
                    .expiresAt(campaign.getEndDate())
                    .build();

            link = referralLinkRepository.save(newLink);

            // Record in referral_tokens for unified token validation
            ReferralTokenEntity tokenEntity = ReferralTokenEntity.builder()
                    .tokenValue(tokenValue)
                    .companyId(campaign.getCompanyId())
                    .campaignId(campaign.getId())
                    .jobId(finalJobId)
                    .tokenScope(finalJobId != null ? TokenScope.JOB_SPECIFIC : TokenScope.CAMPAIGN)
                    .status(TokenStatus.ACTIVE)
                    .tokenFormatVersion(SecureReferralTokenGenerator.FORMAT_VERSION_V1)
                    .entropyBits(tokenResult.getEntropyBits())
                    .createdByUserId(userId)
                    .expiresAt(campaign.getEndDate())
                    .build();

            referralTokenRepository.save(tokenEntity);

            log.info("Generated new referral link id={} for userId={} campaignId={}",
                    link.getId(), userId, campaign.getId());
        }

        return buildResponseDto(link, campaign, principal, reusedExisting);
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateReferralLinkResponseDto getSharingDetails(
            Authentication authentication,
            Long campaignId,
            Long jobId
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        Long userId = principal.getId();

        ReferralCampaignEntity campaign = referralCampaignRepository.findById(campaignId)
                .orElseThrow(() -> new ResourceNotFoundException("Referral campaign not found with id: " + campaignId));

        // Locate existing active link
        Optional<ReferralLinkEntity> existingActive = referralLinkRepository
                .findByCompanyIdAndReferrerUserId(campaign.getCompanyId(), userId)
                .stream()
                .filter(l -> Objects.equals(l.getCampaignId(), campaign.getId()))
                .filter(l -> "ACTIVE".equalsIgnoreCase(l.getStatus()))
                .filter(l -> jobId == null || Objects.equals(l.getJobId(), jobId))
                .findFirst();

        if (existingActive.isEmpty()) {
            throw new ResourceNotFoundException("No active referral link found for campaign id: " + campaignId);
        }

        return buildResponseDto(existingActive.get(), campaign, principal, true);
    }

    private CandidateReferralLinkResponseDto buildResponseDto(
            ReferralLinkEntity link,
            ReferralCampaignEntity campaign,
            UserPrincipal principal,
            boolean reusedExisting
    ) {
        Company company = companyRepository.findById(campaign.getCompanyId()).orElse(null);
        String companyName = company != null ? company.getName() : "Partner Company";

        String jobTitle = "Open Opportunities";
        if (link.getJobId() != null) {
            jobTitle = jobPostingRepository.findById(link.getJobId()).map(JobPosting::getTitle).orElse(jobTitle);
        }

        BountyDetails bounty = resolveBountyDetails(campaign);

        String cleanBase = publicBaseUrl != null ? publicBaseUrl.replaceAll("/+$", "") : "http://localhost:8080";
        String sharePath = "/referral/claim?token=" + link.getToken();
        String canonicalUrl = cleanBase + sharePath;

        String referrerName = (principal.getFirstName() != null ? principal.getFirstName() : "")
                + (principal.getLastName() != null && !principal.getLastName().isBlank() ? " " + principal.getLastName() : "");
        referrerName = referrerName.trim().isBlank() ? "A Peer" : referrerName.trim();

        // Safe Share Content (Module 74 Section 11)
        String defaultShareText = "Check out this career opportunity for " + jobTitle + " at " + companyName
                + "! Apply here through my verified Hirr referral: " + canonicalUrl;

        String emailSubject = "Opportunity at " + companyName + ": " + jobTitle;
        String emailBody = "Hi,\n\nI thought of you for the " + jobTitle + " opportunity at " + companyName
                + ".\n\nTake a look at the position and apply through my verified referral link:\n"
                + canonicalUrl + "\n\nBest regards,\n" + referrerName;

        return CandidateReferralLinkResponseDto.builder()
                .referralLinkId(link.getId())
                .token(link.getToken())
                .shareableUrl(sharePath)
                .canonicalUrl(canonicalUrl)
                .campaignId(campaign.getId())
                .campaignName(campaign.getName())
                .companyId(campaign.getCompanyId())
                .companyName(companyName)
                .jobId(link.getJobId())
                .jobTitle(jobTitle)
                .rewardHeadline("Earn " + bounty.credits() + " " + bounty.currency())
                .rewardCredits(bounty.credits())
                .rewardCurrency(bounty.currency())
                .defaultShareText(defaultShareText)
                .emailSubject(emailSubject)
                .emailBody(emailBody)
                .reusedExisting(reusedExisting)
                .createdAt(link.getCreatedAt())
                .expiresAt(link.getExpiresAt())
                .build();
    }

    private BountyDetails resolveBountyDetails(ReferralCampaignEntity camp) {
        BigDecimal credits = camp.getBountyAmount() != null && camp.getBountyAmount().compareTo(BigDecimal.ZERO) > 0
                ? camp.getBountyAmount().setScale(2, RoundingMode.HALF_UP)
                : new BigDecimal("500.00");
        String currency = "HCRED";

        List<ReferralBountyRuleEntity> rules = bountyRuleRepository
                .findByCompanyIdAndCampaignIdOrderByRulePriorityDescCreatedAtDesc(camp.getCompanyId(), camp.getId());
        if (!rules.isEmpty()) {
            ReferralBountyRuleEntity rule = rules.stream()
                    .filter(r -> r.getStatus() == BountyRuleStatus.ACTIVE)
                    .findFirst()
                    .orElse(rules.get(0));
            if (rule.getCreditRewardQuantity() != null && rule.getCreditRewardQuantity().compareTo(BigDecimal.ZERO) > 0) {
                credits = rule.getCreditRewardQuantity().setScale(2, RoundingMode.HALF_UP);
            } else if (rule.getBountyAmount() != null && rule.getBountyAmount().compareTo(BigDecimal.ZERO) > 0) {
                credits = rule.getBountyAmount().setScale(2, RoundingMode.HALF_UP);
            }
            if (rule.getCurrency() != null && !rule.getCurrency().isBlank()) {
                currency = rule.getCurrency();
            }
        }
        return new BountyDetails(credits, currency);
    }

    private record BountyDetails(BigDecimal credits, String currency) {}

    private UserPrincipal requireAuthenticatedPrincipal(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authenticated candidate session is required");
        }
        return principal;
    }
}

