package com.hyrrapp.modules.referral.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralAttributionConflictEntity;
import com.hyrrapp.modules.referral.entity.ReferralAttributionEntity;
import com.hyrrapp.modules.referral.entity.ReferralInteractionEntity;
import com.hyrrapp.modules.referral.entity.ReferralTokenEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.model.ReferralErrorCode;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.ReferralAttributionConflictRepository;
import com.hyrrapp.modules.referral.repository.ReferralAttributionRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralInteractionRepository;
import com.hyrrapp.modules.referral.repository.ReferralTokenRepository;
import com.hyrrapp.modules.referral.security.SecureReferralTokenGenerator;
import com.hyrrapp.modules.referral.service.ReferralAttributionConflictService;
import com.hyrrapp.modules.referral.service.ReferralAuditService;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralAttributionConflictServiceImpl implements ReferralAttributionConflictService {

    private final ReferralAttributionConflictRepository conflictRepository;
    private final ReferralInteractionRepository interactionRepository;
    private final ReferralAttributionRepository attributionRepository;
    private final ReferralTokenRepository tokenRepository;
    private final ReferralCampaignRepository campaignRepository;
    private final JobPostingRepository jobPostingRepository;
    private final UserRepository userRepository;
    private final ReferralAuditService auditService;
    private final ReferralAuthorizationService authorizationService;
    private final ReferralTenantIsolationService tenantIsolationService;

    @Override
    @Transactional(readOnly = true)
    public Page<AttributionConflictDto> getCompanyConflicts(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            Long jobId,
            ConflictStatus status,
            ConflictClassification classification,
            Pageable pageable) {

        tenantIsolationService.resolveTrustedTenantContext(authentication, companyId);

        Page<ReferralAttributionConflictEntity> page = conflictRepository.searchConflicts(
                companyId, campaignId, jobId, status, classification, pageable);

        return page.map(this::mapToConflictDto);
    }

    @Override
    @Transactional(readOnly = true)
    public AttributionConflictDto getConflictById(
            Authentication authentication,
            Long companyId,
            Long conflictId) {

        tenantIsolationService.resolveTrustedTenantContext(authentication, companyId);

        ReferralAttributionConflictEntity entity = conflictRepository.findById(conflictId)
                .orElseThrow(() -> new ResourceNotFoundException("ReferralAttributionConflict", "id", conflictId));

        if (!entity.getCompanyId().equals(companyId)) {
            throw new ReferralAccessDeniedException(
                    "REF-TEN-001",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "Cross-tenant access violation: conflict does not belong to company #" + companyId
            );
        }

        return mapToConflictDto(entity);
    }

    @Override
    @Transactional
    public AttributionConflictResolutionResultDto resolveConflict(
            Authentication authentication,
            Long companyId,
            Long conflictId,
            ResolveAttributionConflictRequest request) {

        tenantIsolationService.resolveTrustedTenantContext(authentication, companyId);
        enforceManagementPermission(authentication, companyId, "resolve referral attribution conflict");

        ReferralAttributionConflictEntity conflict = conflictRepository.findById(conflictId)
                .orElseThrow(() -> new ResourceNotFoundException("ReferralAttributionConflict", "id", conflictId));

        if (!conflict.getCompanyId().equals(companyId)) {
            throw new ReferralAccessDeniedException(
                    "REF-TEN-001",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "Cross-tenant access violation: conflict does not belong to company #" + companyId
            );
        }

        // Optimistic locking check
        if (request.getExpectedVersion() != null && !request.getExpectedVersion().equals(conflict.getVersion())) {
            throw new IllegalStateException("Conflict version mismatch: expected "
                    + request.getExpectedVersion() + " but was " + conflict.getVersion() + ". Concurrently modified.");
        }

        // Idempotency: If already resolved with same decision
        if (conflict.isResolved() && conflict.getResolutionDecision() == request.getDecision()) {
            return AttributionConflictResolutionResultDto.builder()
                    .conflictId(conflict.getId())
                    .attributionId(conflict.getAttributionId())
                    .status(conflict.getStatus())
                    .decision(conflict.getResolutionDecision())
                    .reasonCode(conflict.getResolutionReasonCode())
                    .message("Conflict already resolved with decision: " + conflict.getResolutionDecision())
                    .resolvedByUserId(conflict.getResolvedByUserId())
                    .resolvedAt(conflict.getResolvedAt())
                    .build();
        }

        if (conflict.isResolved()) {
            throw new IllegalStateException("Conflict #" + conflictId + " has already been resolved with status " + conflict.getStatus());
        }

        Long resolverUserId = extractUserId(authentication);
        ReferralAttributionEntity attribution = attributionRepository.findById(conflict.getAttributionId())
                .orElseThrow(() -> new ResourceNotFoundException("ReferralAttribution", "id", conflict.getAttributionId()));

        ConflictResolutionDecision decision = request.getDecision();
        ConflictStatus nextStatus = (decision == ConflictResolutionDecision.DISMISS_INVALID)
                ? ConflictStatus.DISMISSED
                : ConflictStatus.RESOLVED;

        // Apply Consequential Attribution Updates if REASSIGN_TO_COMPETING
        if (decision == ConflictResolutionDecision.REASSIGN_TO_COMPETING) {
            Long newReferrerId = conflict.getCompetingReferrerUserId();
            if (newReferrerId == null) {
                throw new IllegalArgumentException("Cannot reassign attribution: competing referrer user ID is null");
            }

            // Anti-self-referral invariant check (REF-DOM-010)
            if (attribution.getCandidateUserId() != null && attribution.getCandidateUserId().equals(newReferrerId)) {
                throw new IllegalArgumentException("Anti-self-referral violation: competing referrer is the candidate");
            }

            Map<String, Object> beforeState = Map.of(
                    "attributionId", attribution.getId(),
                    "referrerUserId", attribution.getReferrerUserId(),
                    "status", attribution.getStatus().name()
            );

            attribution.setReferrerUserId(newReferrerId);
            if (conflict.getCompetingTokenId() != null) {
                attribution.setTokenId(conflict.getCompetingTokenId());
            }
            if (conflict.getCompetingReferralLinkId() != null) {
                attribution.setReferralLinkId(conflict.getCompetingReferralLinkId());
            }
            attribution.setAttributionSource(AttributionSource.MANUAL_CORRECTION);
            attribution.setUpdatedAt(LocalDateTime.now());
            attributionRepository.saveAndFlush(attribution);

            Map<String, Object> afterState = Map.of(
                    "attributionId", attribution.getId(),
                    "referrerUserId", attribution.getReferrerUserId(),
                    "status", attribution.getStatus().name(),
                    "reassignedFromConflictId", conflict.getId()
            );

            // Audit attribution correction
            recordCorrectionAuditEvent(authentication, companyId, attribution, beforeState, afterState,
                    request.getReasonCode(), request.getJustification());
        }

        LocalDateTime now = LocalDateTime.now();
        conflict.setStatus(nextStatus);
        conflict.setResolutionDecision(decision);
        conflict.setResolutionReasonCode(request.getReasonCode());
        conflict.setResolutionNotes(request.getJustification());
        conflict.setResolvedByUserId(resolverUserId);
        conflict.setResolvedAt(now);

        ReferralAttributionConflictEntity saved = conflictRepository.saveAndFlush(conflict);

        // Record Audit Event: Conflict Resolved
        recordConflictResolvedAuditEvent(authentication, companyId, saved, request.getJustification());

        // Record interaction history
        recordInteraction(
                companyId,
                conflict.getCampaignId(),
                conflict.getJobId(),
                conflict.getCompetingTokenId() != null ? conflict.getCompetingTokenId() : attribution.getTokenId(),
                conflict.getCompetingReferralLinkId(),
                attribution.getReferrerUserId(),
                conflict.getCandidateUserId(),
                conflict.getCandidateEmail(),
                attribution.getId(),
                ReferralInteractionType.ATTRIBUTION_CONFLICT_RESOLVED,
                ReferralInteractionOutcome.PROCESSED,
                null,
                null,
                null,
                request.getIdempotencyKey()
        );

        log.info("Attribution conflict #{} successfully resolved for company #{} with decision {}",
                saved.getId(), companyId, decision);

        return AttributionConflictResolutionResultDto.builder()
                .conflictId(saved.getId())
                .attributionId(saved.getAttributionId())
                .status(saved.getStatus())
                .decision(saved.getResolutionDecision())
                .reasonCode(saved.getResolutionReasonCode())
                .message("Conflict successfully resolved with decision: " + decision)
                .resolvedByUserId(saved.getResolvedByUserId())
                .resolvedAt(saved.getResolvedAt())
                .build();
    }

    @Override
    @Transactional
    public ReferralAttributionDto correctAttribution(
            Authentication authentication,
            Long companyId,
            Long attributionId,
            AttributionCorrectionRequest request) {

        tenantIsolationService.resolveTrustedTenantContext(authentication, companyId);
        enforceManagementPermission(authentication, companyId, "correct referral attribution");

        ReferralAttributionEntity attribution = attributionRepository.findById(attributionId)
                .orElseThrow(() -> new ResourceNotFoundException("ReferralAttribution", "id", attributionId));

        if (!attribution.getCompanyId().equals(companyId)) {
            throw new ReferralAccessDeniedException(
                    "REF-TEN-001",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "Cross-tenant access violation: attribution does not belong to company #" + companyId
            );
        }

        // Optimistic locking check
        if (request.getExpectedVersion() != null && !request.getExpectedVersion().equals(attribution.getVersion())) {
            throw new IllegalStateException("Attribution version mismatch: expected "
                    + request.getExpectedVersion() + " but was " + attribution.getVersion() + ". Concurrently modified.");
        }

        Long newReferrerId = request.getNewReferrerUserId();
        if (newReferrerId == null) {
            throw new IllegalArgumentException("New referrer user ID is required");
        }

        // Anti-self-referral invariant check (REF-DOM-010)
        if (attribution.getCandidateUserId() != null && attribution.getCandidateUserId().equals(newReferrerId)) {
            throw new IllegalArgumentException("Anti-self-referral violation: candidate cannot be their own referrer");
        }

        // Verify new referrer user exists
        User newReferrer = userRepository.findById(newReferrerId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", newReferrerId));

        Map<String, Object> beforeState = Map.of(
                "attributionId", attribution.getId(),
                "referrerUserId", attribution.getReferrerUserId(),
                "status", attribution.getStatus().name()
        );

        Long oldReferrerId = attribution.getReferrerUserId();
        attribution.setReferrerUserId(newReferrerId);
        attribution.setAttributionSource(AttributionSource.MANUAL_CORRECTION);
        attribution.setUpdatedAt(LocalDateTime.now());
        ReferralAttributionEntity saved = attributionRepository.saveAndFlush(attribution);

        Map<String, Object> afterState = Map.of(
                "attributionId", saved.getId(),
                "referrerUserId", saved.getReferrerUserId(),
                "status", saved.getStatus().name(),
                "correctedReasonCode", request.getReasonCode()
        );

        Long resolverUserId = extractUserId(authentication);
        LocalDateTime now = LocalDateTime.now();

        // Create resolved conflict record representing authorized correction request
        ReferralAttributionConflictEntity correctionRecord = ReferralAttributionConflictEntity.builder()
                .companyId(companyId)
                .attributionId(saved.getId())
                .campaignId(saved.getCampaignId())
                .jobId(saved.getJobId())
                .candidateUserId(saved.getCandidateUserId())
                .candidateEmail(saved.getCandidateEmail())
                .existingReferrerUserId(oldReferrerId)
                .competingReferrerUserId(newReferrerId)
                .conflictClassification(ConflictClassification.AUTHORIZED_CORRECTION_REQUEST)
                .status(ConflictStatus.RESOLVED)
                .resolutionDecision(ConflictResolutionDecision.MANUAL_CORRECTION)
                .resolutionReasonCode(request.getReasonCode())
                .resolutionNotes(request.getJustification())
                .resolvedByUserId(resolverUserId)
                .resolvedAt(now)
                .policyVersion("v1.0")
                .idempotencyKey(request.getIdempotencyKey())
                .build();

        conflictRepository.saveAndFlush(correctionRecord);

        // Record Audit Event: Attribution Corrected
        recordCorrectionAuditEvent(authentication, companyId, saved, beforeState, afterState,
                request.getReasonCode(), request.getJustification());

        // Record Interaction
        recordInteraction(
                companyId,
                saved.getCampaignId(),
                saved.getJobId(),
                saved.getTokenId(),
                saved.getReferralLinkId(),
                saved.getReferrerUserId(),
                saved.getCandidateUserId(),
                saved.getCandidateEmail(),
                saved.getId(),
                ReferralInteractionType.ATTRIBUTION_CORRECTED,
                ReferralInteractionOutcome.PROCESSED,
                null,
                null,
                null,
                request.getIdempotencyKey()
        );

        log.info("Attribution #{} successfully corrected to referrer #{} by actor #{}",
                saved.getId(), newReferrerId, resolverUserId);

        return mapToAttributionDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralInteractionDto> getCompanyInteractions(
            Authentication authentication,
            Long companyId,
            Long attributionId,
            Long candidateUserId,
            Long tokenId,
            Pageable pageable) {

        tenantIsolationService.resolveTrustedTenantContext(authentication, companyId);

        Page<ReferralInteractionEntity> page = interactionRepository.searchInteractions(
                companyId, attributionId, candidateUserId, tokenId, pageable);

        return page.map(this::mapToInteractionDto);
    }

    @Override
    @Transactional
    public void recordInteraction(
            Long companyId,
            Long campaignId,
            Long jobId,
            Long tokenId,
            Long referralLinkId,
            Long referrerUserId,
            Long candidateUserId,
            String candidateEmail,
            Long attributionId,
            ReferralInteractionType type,
            ReferralInteractionOutcome outcome,
            String visitorContextToken,
            String ipHash,
            String userAgent,
            String idempotencyKey) {

        try {
            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                Optional<ReferralInteractionEntity> existing = interactionRepository
                        .findByCompanyIdAndIdempotencyKey(companyId, idempotencyKey.trim());
                if (existing.isPresent()) {
                    return;
                }
            }

            ReferralInteractionEntity interaction = ReferralInteractionEntity.builder()
                    .companyId(companyId)
                    .campaignId(campaignId)
                    .jobId(jobId)
                    .tokenId(tokenId)
                    .referralLinkId(referralLinkId)
                    .referrerUserId(referrerUserId != null ? referrerUserId : 0L)
                    .candidateUserId(candidateUserId)
                    .candidateEmail(candidateEmail)
                    .attributionId(attributionId)
                    .interactionType(type)
                    .interactionOutcome(outcome)
                    .visitorContextToken(visitorContextToken)
                    .ipHash(ipHash)
                    .userAgent(userAgent)
                    .idempotencyKey(idempotencyKey)
                    .build();

            interactionRepository.save(interaction);
        } catch (Exception e) {
            log.warn("Failed to persist referral interaction (non-blocking telemetry): {}", e.getMessage());
        }
    }

    @Override
    @Transactional
    public AttributionConflictDto recordCompetingClaim(
            Long companyId,
            ReferralAttributionEntity existing,
            ReferralTokenEntity competingToken,
            Long competingReferrerId,
            Long candidateUserId,
            String candidateEmail,
            ConflictClassification classification) {

        try {
            // Check if active conflict already open for this attribution and competing referrer
            if (competingReferrerId != null) {
                Optional<ReferralAttributionConflictEntity> openConflict = conflictRepository
                        .findFirstByAttributionIdAndCompetingReferrerUserIdAndStatusIn(
                                existing.getId(),
                                competingReferrerId,
                                List.of(ConflictStatus.DETECTED, ConflictStatus.PENDING_REVIEW)
                        );
                if (openConflict.isPresent()) {
                    log.info("Active attribution conflict already logged: conflictId={}", openConflict.get().getId());
                    return mapToConflictDto(openConflict.get());
                }
            }

            ReferralAttributionConflictEntity conflict = ReferralAttributionConflictEntity.builder()
                    .companyId(companyId)
                    .attributionId(existing.getId())
                    .campaignId(existing.getCampaignId())
                    .jobId(existing.getJobId())
                    .candidateUserId(candidateUserId != null ? candidateUserId : existing.getCandidateUserId())
                    .candidateEmail(candidateEmail != null ? candidateEmail : existing.getCandidateEmail())
                    .existingReferrerUserId(existing.getReferrerUserId())
                    .competingReferrerUserId(competingReferrerId)
                    .competingTokenId(competingToken != null ? competingToken.getId() : null)
                    .competingReferralLinkId(competingToken != null ? competingToken.getId() : null)
                    .conflictClassification(classification != null ? classification : ConflictClassification.COMPETING_REFERRER)
                    .status(ConflictStatus.PENDING_REVIEW)
                    .resolutionDecision(ConflictResolutionDecision.PRESERVE_EXISTING)
                    .resolutionReasonCode("FIRST_TOUCH_INVARIANT_ENFORCED")
                    .resolutionNotes("First-touch attribution preserved under standard policy; escalated for admin review if arbitration requested.")
                    .policyVersion("v1.0")
                    .build();

            ReferralAttributionConflictEntity saved = conflictRepository.saveAndFlush(conflict);
            log.info("Created attribution conflict record id={} for attribution id={}", saved.getId(), existing.getId());
            return mapToConflictDto(saved);
        } catch (Exception e) {
            log.warn("Failed to persist attribution conflict record: {}", e.getMessage());
            return null;
        }
    }

    private void enforceManagementPermission(Authentication auth, Long companyId, String action) {
        boolean hasPerm = authorizationService.hasCompanyPermission(
                auth, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE, companyId)
                || authorizationService.hasCompanyPermission(
                auth, ReferralPermission.REFERRAL_POLICY_MANAGE, companyId);

        if (!hasPerm) {
            throw new ReferralAccessDeniedException(
                    "REF-SEC-004",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "Unauthorized: Caller lacks administrative permission to " + action + " for company #" + companyId
            );
        }
    }

    private Long extractUserId(Authentication auth) {
        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getId();
        }
        return 0L;
    }

    private AttributionConflictDto mapToConflictDto(ReferralAttributionConflictEntity c) {
        User existingUser = userRepository.findById(c.getExistingReferrerUserId()).orElse(null);
        User compUser = c.getCompetingReferrerUserId() != null ? userRepository.findById(c.getCompetingReferrerUserId()).orElse(null) : null;
        User resolver = c.getResolvedByUserId() != null ? userRepository.findById(c.getResolvedByUserId()).orElse(null) : null;
        ReferralTokenEntity compToken = c.getCompetingTokenId() != null ? tokenRepository.findById(c.getCompetingTokenId()).orElse(null) : null;
        var campaign = campaignRepository.findById(c.getCampaignId()).orElse(null);
        JobPosting job = c.getJobId() != null ? jobPostingRepository.findById(c.getJobId()).orElse(null) : null;

        return AttributionConflictDto.builder()
                .id(c.getId())
                .companyId(c.getCompanyId())
                .attributionId(c.getAttributionId())
                .campaignId(c.getCampaignId())
                .campaignName(campaign != null ? campaign.getName() : "Campaign #" + c.getCampaignId())
                .jobId(c.getJobId())
                .jobTitle(job != null ? job.getTitle() : "All Job Vacancies")
                .candidateUserId(c.getCandidateUserId())
                .candidateEmail(c.getCandidateEmail())
                .existingReferrerUserId(c.getExistingReferrerUserId())
                .existingReferrerName(existingUser != null ? existingUser.getName() : "Referrer #" + c.getExistingReferrerUserId())
                .existingReferrerEmail(existingUser != null ? existingUser.getEmail() : null)
                .competingReferrerUserId(c.getCompetingReferrerUserId())
                .competingReferrerName(compUser != null ? compUser.getName() : (c.getCompetingReferrerUserId() != null ? "Referrer #" + c.getCompetingReferrerUserId() : null))
                .competingReferrerEmail(compUser != null ? compUser.getEmail() : null)
                .competingTokenId(c.getCompetingTokenId())
                .competingMaskedToken(compToken != null ? SecureReferralTokenGenerator.maskToken(compToken.getTokenValue()) : null)
                .competingReferralLinkId(c.getCompetingReferralLinkId())
                .conflictClassification(c.getConflictClassification())
                .status(c.getStatus())
                .resolutionDecision(c.getResolutionDecision())
                .resolutionReasonCode(c.getResolutionReasonCode())
                .resolutionNotes(c.getResolutionNotes())
                .resolvedByUserId(c.getResolvedByUserId())
                .resolvedByName(resolver != null ? resolver.getName() : (c.getResolvedByUserId() != null ? "Admin #" + c.getResolvedByUserId() : null))
                .resolvedAt(c.getResolvedAt())
                .policyVersion(c.getPolicyVersion())
                .version(c.getVersion())
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .build();
    }

    private ReferralInteractionDto mapToInteractionDto(ReferralInteractionEntity i) {
        return ReferralInteractionDto.builder()
                .id(i.getId())
                .companyId(i.getCompanyId())
                .campaignId(i.getCampaignId())
                .jobId(i.getJobId())
                .tokenId(i.getTokenId())
                .referrerUserId(i.getReferrerUserId())
                .candidateUserId(i.getCandidateUserId())
                .candidateEmail(i.getCandidateEmail())
                .attributionId(i.getAttributionId())
                .interactionType(i.getInteractionType())
                .interactionOutcome(i.getInteractionOutcome())
                .visitorContextToken(i.getVisitorContextToken())
                .createdAt(i.getCreatedAt())
                .build();
    }

    private ReferralAttributionDto mapToAttributionDto(ReferralAttributionEntity entity) {
        var campaign = campaignRepository.findById(entity.getCampaignId()).orElse(null);
        JobPosting job = entity.getJobId() != null ? jobPostingRepository.findById(entity.getJobId()).orElse(null) : null;
        User referrer = entity.getReferrerUserId() != null ? userRepository.findById(entity.getReferrerUserId()).orElse(null) : null;
        ReferralTokenEntity token = entity.getTokenId() != null ? tokenRepository.findById(entity.getTokenId()).orElse(null) : null;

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

    private void recordConflictResolvedAuditEvent(
            Authentication auth,
            Long companyId,
            ReferralAttributionConflictEntity conflict,
            String justification) {
        try {
            Map<String, Object> state = new HashMap<>();
            state.put("conflictId", conflict.getId());
            state.put("attributionId", conflict.getAttributionId());
            state.put("status", conflict.getStatus().name());
            state.put("decision", conflict.getResolutionDecision() != null ? conflict.getResolutionDecision().name() : null);
            state.put("reasonCode", conflict.getResolutionReasonCode());

            auditService.recordEvent(
                    auth,
                    ReferralAuditEventType.REFERRAL_ATTRIBUTION_CONFLICT_RESOLVED,
                    "REFERRAL_ATTRIBUTION_CONFLICT",
                    conflict.getId(),
                    null,
                    conflict.getCampaignId(),
                    companyId,
                    ReferralAuditOutcome.SUCCESS,
                    "Attribution conflict resolved: " + conflict.getResolutionDecision(),
                    Collections.emptyMap(),
                    state,
                    justification,
                    conflict.getIdempotencyKey(),
                    "ReferralAttributionConflictService",
                    Collections.emptyMap()
            );
        } catch (Exception e) {
            log.warn("Failed to record conflict resolution audit event: {}", e.getMessage());
        }
    }

    private void recordCorrectionAuditEvent(
            Authentication auth,
            Long companyId,
            ReferralAttributionEntity attribution,
            Map<String, Object> beforeState,
            Map<String, Object> afterState,
            String reasonCode,
            String justification) {
        try {
            auditService.recordEvent(
                    auth,
                    ReferralAuditEventType.REFERRAL_ATTRIBUTION_CORRECTED,
                    "REFERRAL_ATTRIBUTION",
                    attribution.getId(),
                    null,
                    attribution.getCampaignId(),
                    companyId,
                    ReferralAuditOutcome.SUCCESS,
                    "Authorized attribution correction applied: reason=" + reasonCode,
                    beforeState,
                    afterState,
                    justification,
                    null,
                    "ReferralAttributionConflictService",
                    Collections.emptyMap()
            );
        } catch (Exception e) {
            log.warn("Failed to record attribution correction audit event: {}", e.getMessage());
        }
    }
}
