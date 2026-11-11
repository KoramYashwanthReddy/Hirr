package com.hyrrapp.modules.referral.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.*;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.*;
import com.hyrrapp.modules.referral.security.SecureReferralTokenGenerator;
import com.hyrrapp.modules.referral.service.*;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralAttributionServiceImpl implements ReferralAttributionService {

    private final ReferralAttributionRepository attributionRepository;
    private final ReferralTokenRepository tokenRepository;
    private final ReferralCampaignRepository campaignRepository;
    private final ReferralSubmissionRepository submissionRepository;
    private final JobPostingRepository jobPostingRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyReferralPolicyRepository policyRepository;
    private final ReferralTokenService tokenService;
    private final ReferralAuditService auditService;
    private final ReferralAuthorizationService authorizationService;
    private final ReferralTenantIsolationService tenantIsolationService;
    private final ReferralAttributionConflictService conflictService;

    @Value("${app.public-base-url:http://localhost:8080}")
    private String publicBaseUrl = "http://localhost:8080";

    @Override
    public PublicReferralTokenResolutionDto resolveLandingToken(String tokenValue) {
        log.info("Resolving public referral landing token: {}",
                tokenValue != null && tokenValue.length() >= 8 ? tokenValue.substring(0, 8) + "..." : "unknown");
        return tokenService.resolvePublicToken(tokenValue);
    }

    @Override
    @Transactional
    public AttributionEstablishmentResultDto establishAttribution(
            Authentication authentication,
            EstablishAttributionRequest request) {

        if (request == null || request.getReferralToken() == null || request.getReferralToken().trim().isEmpty()) {
            return AttributionEstablishmentResultDto.builder()
                    .outcome(AttributionOutcome.INELIGIBLE_REJECTED)
                    .message("Referral token is required")
                    .build();
        }

        String tokenValue = request.getReferralToken().trim();
        Optional<ReferralTokenEntity> tokenOpt = tokenRepository.findByTokenValue(tokenValue);
        if (tokenOpt.isEmpty()) {
            return AttributionEstablishmentResultDto.builder()
                    .outcome(AttributionOutcome.INELIGIBLE_REJECTED)
                    .message("Referral token does not exist: " + SecureReferralTokenGenerator.maskToken(tokenValue))
                    .build();
        }

        ReferralTokenEntity token = tokenOpt.get();

        // Validate token status
        if (token.getStatus() != TokenStatus.ACTIVE) {
            return AttributionEstablishmentResultDto.builder()
                    .outcome(AttributionOutcome.INELIGIBLE_REJECTED)
                    .message("Referral token is not active. Status: " + token.getStatus())
                    .build();
        }

        // Validate token expiration
        if (token.isExpired()) {
            return AttributionEstablishmentResultDto.builder()
                    .outcome(AttributionOutcome.INELIGIBLE_REJECTED)
                    .message("Referral token has expired")
                    .build();
        }

        // Validate campaign
        Optional<ReferralCampaignEntity> campaignOpt = campaignRepository.findById(token.getCampaignId());
        if (campaignOpt.isEmpty()) {
            return AttributionEstablishmentResultDto.builder()
                    .outcome(AttributionOutcome.INELIGIBLE_REJECTED)
                    .message("Associated referral campaign not found")
                    .build();
        }

        ReferralCampaignEntity campaign = campaignOpt.get();
        if (campaign.getStatus() != ReferralCampaignStatus.ACTIVE) {
            return AttributionEstablishmentResultDto.builder()
                    .outcome(AttributionOutcome.INELIGIBLE_REJECTED)
                    .message("Referral campaign is not active. Status: " + campaign.getStatus())
                    .build();
        }

        Long companyId = token.getCompanyId();
        Long referrerUserId = token.getCreatedByUserId();

        // Resolve candidate identity from authenticated principal or request
        Long candidateUserId = null;
        String candidateEmail = null;

        if (authentication != null && authentication.isAuthenticated() && authentication.getPrincipal() instanceof UserPrincipal principal) {
            candidateUserId = principal.getId();
            candidateEmail = principal.getEmail() != null ? principal.getEmail().trim().toLowerCase() : null;
        }

        if (candidateUserId == null && request.getCandidateUserId() != null) {
            candidateUserId = request.getCandidateUserId();
        }

        if (candidateEmail == null && request.getCandidateEmail() != null && !request.getCandidateEmail().isBlank()) {
            candidateEmail = request.getCandidateEmail().trim().toLowerCase();
        }

        // Anti-Self-Referral Check (REF-DOM-010)
        if (referrerUserId != null) {
            if (candidateUserId != null && candidateUserId.equals(referrerUserId)) {
                log.warn("Anti-self-referral rejected: candidateUserId {} equals referrerUserId {}", candidateUserId, referrerUserId);
                return AttributionEstablishmentResultDto.builder()
                        .outcome(AttributionOutcome.INELIGIBLE_REJECTED)
                        .message("Anti-self-referral violation: A referrer cannot refer themselves")
                        .build();
            }

            if (candidateEmail != null) {
                User referrer = userRepository.findById(referrerUserId).orElse(null);
                if (referrer != null && referrer.getEmail() != null && referrer.getEmail().equalsIgnoreCase(candidateEmail)) {
                    log.warn("Anti-self-referral rejected: candidateEmail {} matches referrer email", candidateEmail);
                    return AttributionEstablishmentResultDto.builder()
                            .outcome(AttributionOutcome.INELIGIBLE_REJECTED)
                            .message("Anti-self-referral violation: Candidate email matches referrer account email")
                            .build();
                }
            }
        }

        // Determine Attribution Scope
        AttributionScope scope;
        Long jobId = null;
        if (token.getTokenScope() == TokenScope.JOB_SPECIFIC || token.getJobId() != null) {
            scope = AttributionScope.JOB_SPECIFIC;
            jobId = token.getJobId() != null ? token.getJobId() : request.getJobId();
        } else {
            scope = AttributionScope.CAMPAIGN;
            jobId = request.getJobId();
        }

        // Check Idempotency Key
        String idempotencyKey = request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()
                ? request.getIdempotencyKey().trim()
                : null;
        if (idempotencyKey != null) {
            Optional<ReferralAttributionEntity> cached = attributionRepository.findByCompanyIdAndIdempotencyKey(companyId, idempotencyKey);
            if (cached.isPresent()) {
                log.info("Idempotent referral attribution returned for key: {}", idempotencyKey);
                return AttributionEstablishmentResultDto.builder()
                        .outcome(AttributionOutcome.EXISTING_PRESERVED)
                        .message("Attribution returned from idempotent request cache")
                        .attribution(mapToDto(cached.get(), campaign))
                        .firstInteractionAt(cached.get().getFirstInteractionAt())
                        .build();
            }
        }

        // Core First-Touch Invariant Check: Lookup existing attribution for candidate within scope
        Optional<ReferralAttributionEntity> existingOpt = findExistingAttribution(companyId, scope, campaign.getId(), jobId, candidateUserId, candidateEmail);

        if (existingOpt.isPresent()) {
            ReferralAttributionEntity existing = existingOpt.get();

            // Same Referrer: existing attribution preserved
            if (referrerUserId != null && referrerUserId.equals(existing.getReferrerUserId())) {
                log.info("Existing referral attribution found for candidate {} with same referrer {}. Preserving record.",
                        candidateUserId != null ? candidateUserId : candidateEmail, referrerUserId);

                conflictService.recordInteraction(
                        companyId,
                        campaign.getId(),
                        jobId,
                        token.getId(),
                        token.getId(),
                        referrerUserId,
                        candidateUserId,
                        candidateEmail,
                        existing.getId(),
                        ReferralInteractionType.REFERRAL_CONTEXT_REUSED,
                        ReferralInteractionOutcome.PROCESSED,
                        request.getVisitorContextToken(),
                        null,
                        null,
                        idempotencyKey
                );

                return AttributionEstablishmentResultDto.builder()
                        .outcome(AttributionOutcome.EXISTING_PRESERVED)
                        .message("Valid first-touch attribution already established for this referrer")
                        .attribution(mapToDto(existing, campaign))
                        .firstInteractionAt(existing.getFirstInteractionAt())
                        .build();
            }

            // Competing Referrer: FIRST-TOUCH INVARIANT ENFORCED!
            log.warn("Referral attribution conflict detected! Candidate {} was already referred by user {}. Competing referrer {} blocked.",
                    candidateUserId != null ? candidateUserId : candidateEmail, existing.getReferrerUserId(), referrerUserId);

            // Record Conflict Ledger Record and Interaction Telemetry (Module 17)
            conflictService.recordCompetingClaim(
                    companyId,
                    existing,
                    token,
                    referrerUserId,
                    candidateUserId,
                    candidateEmail,
                    ConflictClassification.COMPETING_REFERRER
            );

            conflictService.recordInteraction(
                    companyId,
                    campaign.getId(),
                    jobId,
                    token.getId(),
                    token.getId(),
                    referrerUserId != null ? referrerUserId : 0L,
                    candidateUserId,
                    candidateEmail,
                    existing.getId(),
                    ReferralInteractionType.ATTRIBUTION_CONFLICT_DETECTED,
                    ReferralInteractionOutcome.CONFLICT_RECORDED,
                    request.getVisitorContextToken(),
                    null,
                    null,
                    idempotencyKey
            );

            // Record Conflict Audit Event
            recordConflictAuditEvent(companyId, existing, referrerUserId, token.getId());

            return AttributionEstablishmentResultDto.builder()
                    .outcome(AttributionOutcome.CONFLICT_DETECTED)
                    .message("First-touch attribution already established for referrer #" + existing.getReferrerUserId()
                            + ". Competing referral attempt blocked and original attribution preserved.")
                    .attribution(mapToDto(existing, campaign))
                    .preservedOriginalReferrerId(existing.getReferrerUserId())
                    .firstInteractionAt(existing.getFirstInteractionAt())
                    .build();
        }

        // Retrieve Company Referral Policy configuration
        int windowDays = 90;
        int coolingDays = 180;
        Optional<CompanyReferralPolicyEntity> policyOpt = policyRepository.findByCompanyId(companyId);
        if (policyOpt.isPresent()) {
            CompanyReferralPolicyEntity policy = policyOpt.get();
            if (policy.getAttributionWindowDays() != null && policy.getAttributionWindowDays() > 0) {
                windowDays = policy.getAttributionWindowDays();
            }
            if (policy.getCoolingOffPeriodDays() != null && policy.getCoolingOffPeriodDays() >= 0) {
                coolingDays = policy.getCoolingOffPeriodDays();
            }
        }

        // Build and persist new first-touch attribution record
        LocalDateTime now = LocalDateTime.now();
        ReferralAttributionEntity attribution = ReferralAttributionEntity.builder()
                .companyId(companyId)
                .campaignId(campaign.getId())
                .jobId(jobId)
                .tokenId(token.getId())
                .referralLinkId(token.getId())
                .referrerUserId(referrerUserId != null ? referrerUserId : 0L)
                .candidateUserId(candidateUserId)
                .candidateEmail(candidateEmail)
                .attributionScope(scope)
                .attributionSource(request.getAttributionSource() != null ? request.getAttributionSource() : AttributionSource.REFERRAL_LINK_CLICK)
                .status(candidateUserId != null ? AttributionStatus.ATTRIBUTED : AttributionStatus.PENDING_IDENTITY)
                .firstInteractionAt(now)
                .attributedAt(now)
                .attributionWindowDays(windowDays)
                .coolingOffPeriodDays(coolingDays)
                .visitorContextToken(request.getVisitorContextToken())
                .idempotencyKey(idempotencyKey)
                .build();

        ReferralAttributionEntity saved;
        try {
            saved = attributionRepository.saveAndFlush(attribution);
        } catch (DataIntegrityViolationException dive) {
            log.warn("Concurrent first-touch attribution insertion race for company {}, scope {}, candidate {}: {}",
                    companyId, scope, candidateUserId != null ? candidateUserId : candidateEmail, dive.getMessage());

            // Handle concurrency race: re-query winning persisted record
            Optional<ReferralAttributionEntity> winnerOpt = findExistingAttribution(companyId, scope, campaign.getId(), jobId, candidateUserId, candidateEmail);
            if (winnerOpt.isPresent()) {
                ReferralAttributionEntity winner = winnerOpt.get();
                boolean sameReferrer = referrerUserId != null && referrerUserId.equals(winner.getReferrerUserId());

                if (!sameReferrer) {
                    conflictService.recordCompetingClaim(
                            companyId,
                            winner,
                            token,
                            referrerUserId,
                            candidateUserId,
                            candidateEmail,
                            ConflictClassification.CONCURRENT_ATTRIBUTION_CLAIM
                    );
                }

                return AttributionEstablishmentResultDto.builder()
                        .outcome(sameReferrer ? AttributionOutcome.EXISTING_PRESERVED : AttributionOutcome.CONFLICT_DETECTED)
                        .message(sameReferrer
                                ? "Attribution established concurrently by same referrer"
                                : "First-touch attribution won by concurrent earlier referrer #" + winner.getReferrerUserId())
                        .attribution(mapToDto(winner, campaign))
                        .preservedOriginalReferrerId(winner.getReferrerUserId())
                        .firstInteractionAt(winner.getFirstInteractionAt())
                        .build();
            }
            throw dive;
        }

        // Record Audit Event: First-Touch Attribution Established
        recordEstablishedAuditEvent(companyId, saved);

        // Record Initial Interaction Telemetry (Module 17)
        conflictService.recordInteraction(
                companyId,
                saved.getCampaignId(),
                saved.getJobId(),
                saved.getTokenId(),
                saved.getReferralLinkId(),
                saved.getReferrerUserId(),
                saved.getCandidateUserId(),
                saved.getCandidateEmail(),
                saved.getId(),
                ReferralInteractionType.ATTRIBUTION_ESTABLISHED,
                ReferralInteractionOutcome.PROCESSED,
                request.getVisitorContextToken(),
                null,
                null,
                idempotencyKey
        );

        log.info("First-touch referral attribution successfully established: id={}, scope={}, candidate={}, referrer={}",
                saved.getId(), scope, candidateUserId != null ? candidateUserId : candidateEmail, referrerUserId);

        return AttributionEstablishmentResultDto.builder()
                .outcome(AttributionOutcome.NEWLY_ESTABLISHED)
                .message("First-touch referral attribution successfully established")
                .attribution(mapToDto(saved, campaign))
                .firstInteractionAt(saved.getFirstInteractionAt())
                .build();
    }

    @Override
    @Transactional
    public ReferralAttributionDto associateApplication(
            Long candidateUserId,
            Long companyId,
            Long jobId,
            Long applicationId,
            String referralToken) {

        if (applicationId == null) {
            throw new IllegalArgumentException("Job application ID is required for attribution association");
        }

        log.info("Associating referral attribution for candidateUserId={}, companyId={}, jobId={}, applicationId={}",
                candidateUserId, companyId, jobId, applicationId);

        // Check if application is already associated
        Optional<ReferralAttributionEntity> existingAppOpt = attributionRepository.findByJobApplicationId(applicationId);
        if (existingAppOpt.isPresent()) {
            log.info("Application {} already has referral attribution {}. Returning existing association.",
                    applicationId, existingAppOpt.get().getId());
            return mapToDto(existingAppOpt.get(), null);
        }

        // Find candidate attribution for this job or campaign
        Optional<ReferralAttributionEntity> candidateAttrOpt = Optional.empty();

        if (candidateUserId != null) {
            // Priority 1: Job-specific attribution
            if (jobId != null) {
                candidateAttrOpt = attributionRepository.findFirstByCompanyIdAndJobIdAndCandidateUserIdAndStatusInOrderByFirstInteractionAtAsc(
                        companyId, jobId, candidateUserId, List.of(AttributionStatus.ATTRIBUTED, AttributionStatus.PENDING_IDENTITY));
            }

            // Priority 2: Campaign-wide attribution
            if (candidateAttrOpt.isEmpty()) {
                List<ReferralAttributionEntity> campAttrs = attributionRepository.findByCompanyIdAndCandidateUserIdAndStatusIn(
                        companyId, candidateUserId, List.of(AttributionStatus.ATTRIBUTED));
                if (!campAttrs.isEmpty()) {
                    candidateAttrOpt = Optional.of(campAttrs.get(0));
                }
            }
        }

        // Priority 3: Fallback using referralToken provided during application submission
        if (candidateAttrOpt.isEmpty() && referralToken != null && !referralToken.isBlank()) {
            EstablishAttributionRequest establishReq = EstablishAttributionRequest.builder()
                    .referralToken(referralToken.trim())
                    .candidateUserId(candidateUserId)
                    .jobId(jobId)
                    .attributionSource(AttributionSource.APPLICATION_SUBMISSION)
                    .build();
            AttributionEstablishmentResultDto result = establishAttribution(null, establishReq);
            if (result.getAttribution() != null && result.getAttribution().getId() != null) {
                candidateAttrOpt = attributionRepository.findById(result.getAttribution().getId());
            }
        }

        if (candidateAttrOpt.isEmpty()) {
            log.info("No eligible referral attribution found to associate for candidate {} on job {}", candidateUserId, jobId);
            return null;
        }

        ReferralAttributionEntity attribution = candidateAttrOpt.get();

        // Check if referralToken was provided during application and conflicts with established attribution (Rule F)
        if (referralToken != null && !referralToken.isBlank()) {
            tokenRepository.findByTokenValue(referralToken.trim()).ifPresent(subToken -> {
                Long subReferrerId = subToken.getCreatedByUserId();
                if (subReferrerId != null && !subReferrerId.equals(attribution.getReferrerUserId())) {
                    log.warn("Application attribution mismatch: candidate {} submitted application {} with token of referrer {}, but has authoritative attribution to referrer {}",
                            candidateUserId, applicationId, subReferrerId, attribution.getReferrerUserId());

                    conflictService.recordCompetingClaim(
                            companyId,
                            attribution,
                            subToken,
                            subReferrerId,
                            candidateUserId,
                            attribution.getCandidateEmail(),
                            ConflictClassification.APPLICATION_ATTRIBUTION_MISMATCH
                    );
                }
            });
        }

        // Enforce attribution window
        if (attribution.isExpired()) {
            log.warn("Attribution {} has expired. Attribution window ({} days) exceeded since first interaction {}.",
                    attribution.getId(), attribution.getAttributionWindowDays(), attribution.getFirstInteractionAt());
            attribution.setStatus(AttributionStatus.EXPIRED);
            attributionRepository.saveAndFlush(attribution);
            return mapToDto(attribution, null);
        }

        // Associate application
        attribution.setJobApplicationId(applicationId);
        attribution.setApplicationAssociatedAt(LocalDateTime.now());
        attribution.setStatus(AttributionStatus.ATTRIBUTED);
        ReferralAttributionEntity saved = attributionRepository.saveAndFlush(attribution);

        // Update corresponding ReferralSubmissionEntity if present
        syncWithReferralSubmission(saved, applicationId);

        // Record Audit Event: Attribution Associated
        recordAssociatedAuditEvent(companyId, saved, applicationId);

        // Record Interaction Telemetry (Module 17)
        conflictService.recordInteraction(
                companyId,
                saved.getCampaignId(),
                saved.getJobId(),
                saved.getTokenId(),
                saved.getReferralLinkId(),
                saved.getReferrerUserId(),
                saved.getCandidateUserId(),
                saved.getCandidateEmail(),
                saved.getId(),
                ReferralInteractionType.ATTRIBUTION_ASSOCIATED_WITH_APPLICATION,
                ReferralInteractionOutcome.PROCESSED,
                null,
                null,
                null,
                null
        );

        log.info("Referral attribution {} successfully associated to job application {}", saved.getId(), applicationId);
        return mapToDto(saved, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CandidateAttributionSummaryDto> getMyAttributions(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated() || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            return Collections.emptyList();
        }

        Long candidateUserId = principal.getId();
        List<ReferralAttributionEntity> attributions = attributionRepository.findByCandidateUserId(candidateUserId);

        List<CandidateAttributionSummaryDto> summaries = new ArrayList<>();
        for (ReferralAttributionEntity attr : attributions) {
            Company company = companyRepository.findById(attr.getCompanyId()).orElse(null);
            ReferralCampaignEntity campaign = campaignRepository.findById(attr.getCampaignId()).orElse(null);
            JobPosting job = attr.getJobId() != null ? jobPostingRepository.findById(attr.getJobId()).orElse(null) : null;

            summaries.add(CandidateAttributionSummaryDto.builder()
                    .attributionId(attr.getId())
                    .companyId(attr.getCompanyId())
                    .companyName(company != null ? company.getName() : "Company #" + attr.getCompanyId())
                    .campaignId(attr.getCampaignId())
                    .campaignName(campaign != null ? campaign.getName() : "Campaign #" + attr.getCampaignId())
                    .jobId(attr.getJobId())
                    .jobTitle(job != null ? job.getTitle() : "All Job Vacancies")
                    .attributionScope(attr.getAttributionScope())
                    .status(attr.getStatus())
                    .firstInteractionAt(attr.getFirstInteractionAt())
                    .attributedAt(attr.getAttributedAt())
                    .applicationAssociated(attr.isApplicationAssociated())
                    .jobApplicationId(attr.getJobApplicationId())
                    .build());
        }

        return summaries;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReferralAttributionDto> getCompanyAttributions(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            Long jobId,
            Long candidateUserId,
            AttributionStatus status) {

        tenantIsolationService.resolveTrustedTenantContext(authentication, companyId);

        List<ReferralAttributionEntity> attributions = attributionRepository.searchAttributions(
                companyId, campaignId, jobId, candidateUserId, status);

        List<ReferralAttributionDto> dtos = new ArrayList<>();
        for (ReferralAttributionEntity attr : attributions) {
            dtos.add(mapToDto(attr, null));
        }
        return dtos;
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralAttributionDto getAttributionById(
            Authentication authentication,
            Long companyId,
            Long attributionId) {

        tenantIsolationService.resolveTrustedTenantContext(authentication, companyId);

        ReferralAttributionEntity attribution = attributionRepository.findById(attributionId)
                .orElseThrow(() -> new ResourceNotFoundException("ReferralAttribution", "id", attributionId));

        if (!attribution.getCompanyId().equals(companyId)) {
            throw new com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException(
                    "REF-TEN-001",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "Cross-tenant access violation: attribution does not belong to company #" + companyId
            );
        }

        return mapToDto(attribution, null);
    }

    // Helper: Find existing first-touch attribution by user ID or email
    private Optional<ReferralAttributionEntity> findExistingAttribution(
            Long companyId,
            AttributionScope scope,
            Long campaignId,
            Long jobId,
            Long candidateUserId,
            String candidateEmail) {

        List<AttributionStatus> activeStatuses = List.of(AttributionStatus.ATTRIBUTED, AttributionStatus.PENDING_IDENTITY);

        // 1. Check by candidateUserId
        if (candidateUserId != null) {
            if (scope == AttributionScope.JOB_SPECIFIC && jobId != null) {
                Optional<ReferralAttributionEntity> opt = attributionRepository
                        .findFirstByCompanyIdAndJobIdAndCandidateUserIdAndStatusInOrderByFirstInteractionAtAsc(
                                companyId, jobId, candidateUserId, activeStatuses);
                if (opt.isPresent()) return opt;
            } else {
                Optional<ReferralAttributionEntity> opt = attributionRepository
                        .findFirstByCompanyIdAndCampaignIdAndCandidateUserIdAndStatusInOrderByFirstInteractionAtAsc(
                                companyId, campaignId, candidateUserId, activeStatuses);
                if (opt.isPresent()) return opt;
            }
        }

        // 2. Check by candidateEmail
        if (candidateEmail != null && !candidateEmail.isBlank()) {
            String normEmail = candidateEmail.trim().toLowerCase();
            if (scope == AttributionScope.JOB_SPECIFIC && jobId != null) {
                return attributionRepository
                        .findFirstByCompanyIdAndJobIdAndCandidateEmailIgnoreCaseAndStatusInOrderByFirstInteractionAtAsc(
                                companyId, jobId, normEmail, activeStatuses);
            } else {
                return attributionRepository
                        .findFirstByCompanyIdAndCampaignIdAndCandidateEmailIgnoreCaseAndStatusInOrderByFirstInteractionAtAsc(
                                companyId, campaignId, normEmail, activeStatuses);
            }
        }

        return Optional.empty();
    }

    // Helper: Synchronize with existing ReferralSubmissionEntity if present
    private void syncWithReferralSubmission(ReferralAttributionEntity attribution, Long applicationId) {
        try {
            if (attribution.getCandidateUserId() != null && attribution.getJobId() != null) {
                Optional<ReferralSubmissionEntity> subOpt = submissionRepository
                        .findByCompanyIdAndCandidateUserIdAndJobId(
                                attribution.getCompanyId(), attribution.getCandidateUserId(), attribution.getJobId());
                if (subOpt.isPresent()) {
                    ReferralSubmissionEntity sub = subOpt.get();
                    if (sub.getJobApplicationId() == null) {
                        sub.setJobApplicationId(applicationId);
                        submissionRepository.save(sub);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to synchronize referral submission with application ID {}: {}", applicationId, e.getMessage());
        }
    }

    // Helper: Map Entity to DTO
    private ReferralAttributionDto mapToDto(ReferralAttributionEntity entity, ReferralCampaignEntity campaignOverride) {
        ReferralCampaignEntity campaign = campaignOverride != null
                ? campaignOverride
                : campaignRepository.findById(entity.getCampaignId()).orElse(null);

        JobPosting job = entity.getJobId() != null
                ? jobPostingRepository.findById(entity.getJobId()).orElse(null)
                : null;

        User referrer = entity.getReferrerUserId() != null
                ? userRepository.findById(entity.getReferrerUserId()).orElse(null)
                : null;

        ReferralTokenEntity token = entity.getTokenId() != null
                ? tokenRepository.findById(entity.getTokenId()).orElse(null)
                : null;

        return ReferralAttributionDto.builder()
                .id(entity.getId())
                .companyId(entity.getCompanyId())
                .campaignId(entity.getCampaignId())
                .campaignName(campaign != null ? campaign.getName() : "Campaign #" + entity.getCampaignId())
                .jobId(entity.getJobId())
                .jobTitle(job != null ? job.getTitle() : "All Job Vacancies")
                .tokenId(entity.getTokenId())
                .maskedToken(token != null ? SecureReferralTokenGenerator.maskToken(token.getTokenValue()) : "ref_***")
                .tokenScope(token != null ? token.getTokenScope() : TokenScope.CAMPAIGN)
                .referrerUserId(entity.getReferrerUserId())
                .referrerName(referrer != null ? referrer.getName() : "Referrer #" + entity.getReferrerUserId())
                .referrerEmail(referrer != null ? referrer.getEmail() : null)
                .candidateUserId(entity.getCandidateUserId())
                .candidateEmail(entity.getCandidateEmail())
                .jobApplicationId(entity.getJobApplicationId())
                .attributionScope(entity.getAttributionScope())
                .attributionSource(entity.getAttributionSource())
                .status(entity.getStatus())
                .firstInteractionAt(entity.getFirstInteractionAt())
                .attributedAt(entity.getAttributedAt())
                .applicationAssociatedAt(entity.getApplicationAssociatedAt())
                .attributionWindowDays(entity.getAttributionWindowDays())
                .coolingOffPeriodDays(entity.getCoolingOffPeriodDays())
                .applicationAssociated(entity.isApplicationAssociated())
                .expired(entity.isExpired())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    // Helper: Audit event for established attribution
    private void recordEstablishedAuditEvent(Long companyId, ReferralAttributionEntity attribution) {
        try {
            Map<String, Object> state = new HashMap<>();
            state.put("attributionId", attribution.getId());
            state.put("scope", attribution.getAttributionScope().name());
            state.put("campaignId", attribution.getCampaignId());
            state.put("jobId", attribution.getJobId());
            state.put("referrerUserId", attribution.getReferrerUserId());
            state.put("candidateUserId", attribution.getCandidateUserId());
            state.put("candidateEmail", attribution.getCandidateEmail());
            state.put("firstInteractionAt", attribution.getFirstInteractionAt().toString());

            auditService.recordEvent(
                    null,
                    ReferralAuditEventType.REFERRAL_ATTRIBUTION_ESTABLISHED,
                    "REFERRAL_ATTRIBUTION",
                    attribution.getId(),
                    null,
                    attribution.getCampaignId(),
                    companyId,
                    ReferralAuditOutcome.SUCCESS,
                    "First-touch referral attribution established for candidate",
                    Collections.emptyMap(),
                    state,
                    null,
                    attribution.getIdempotencyKey(),
                    "ReferralAttributionService",
                    Collections.emptyMap()
            );
        } catch (Exception e) {
            log.warn("Failed to record attribution establishment audit event: {}", e.getMessage());
        }
    }

    // Helper: Audit event for application association
    private void recordAssociatedAuditEvent(Long companyId, ReferralAttributionEntity attribution, Long applicationId) {
        try {
            Map<String, Object> state = new HashMap<>();
            state.put("attributionId", attribution.getId());
            state.put("applicationId", applicationId);
            state.put("associatedAt", LocalDateTime.now().toString());

            auditService.recordEvent(
                    null,
                    ReferralAuditEventType.REFERRAL_ATTRIBUTION_ASSOCIATED,
                    "REFERRAL_ATTRIBUTION",
                    attribution.getId(),
                    null,
                    attribution.getCampaignId(),
                    companyId,
                    ReferralAuditOutcome.SUCCESS,
                    "Referral attribution associated with job application #" + applicationId,
                    Collections.emptyMap(),
                    state,
                    null,
                    null,
                    "ReferralAttributionService",
                    Collections.emptyMap()
            );
        } catch (Exception e) {
            log.warn("Failed to record attribution application association audit event: {}", e.getMessage());
        }
    }

    // Helper: Audit event for conflict detection
    private void recordConflictAuditEvent(Long companyId, ReferralAttributionEntity existing, Long competingReferrerId, Long tokenId) {
        try {
            Map<String, Object> state = new HashMap<>();
            state.put("attributionId", existing.getId());
            state.put("existingReferrerId", existing.getReferrerUserId());
            state.put("competingReferrerId", competingReferrerId);
            state.put("competingTokenId", tokenId);
            state.put("firstInteractionAt", existing.getFirstInteractionAt().toString());

            auditService.recordEvent(
                    null,
                    ReferralAuditEventType.REFERRAL_ATTRIBUTION_CONFLICT_DETECTED,
                    "REFERRAL_ATTRIBUTION",
                    existing.getId(),
                    null,
                    existing.getCampaignId(),
                    companyId,
                    ReferralAuditOutcome.REJECTED,
                    "Competing referral attempt blocked to enforce first-touch invariant",
                    Collections.emptyMap(),
                    state,
                    "First-touch attribution already held by referrer #" + existing.getReferrerUserId(),
                    null,
                    "ReferralAttributionService",
                    Collections.emptyMap()
            );
        } catch (Exception e) {
            log.warn("Failed to record attribution conflict audit event: {}", e.getMessage());
        }
    }
}
