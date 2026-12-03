package com.hyrrapp.modules.referral.service.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignJobEntity;
import com.hyrrapp.modules.referral.entity.ReferralTokenEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.ReferralCampaignJobRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralTokenRepository;
import com.hyrrapp.modules.referral.security.SecureReferralTokenGenerator;
import com.hyrrapp.modules.referral.security.SecureTokenGenerationResult;
import com.hyrrapp.modules.referral.service.ReferralAuditService;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import com.hyrrapp.modules.referral.service.ReferralTokenService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralTokenServiceImpl implements ReferralTokenService {

    public static final int MAX_COLLISION_RETRIES = 5;
    public static final int DEFAULT_VALIDITY_DAYS = 30;
    public static final int MAX_VALIDITY_DAYS = 365;

    private final ReferralTokenRepository tokenRepository;
    private final ReferralCampaignRepository campaignRepository;
    private final ReferralCampaignJobRepository campaignJobRepository;
    private final JobPostingRepository jobPostingRepository;
    private final SecureReferralTokenGenerator tokenGenerator;
    private final ReferralTenantIsolationService tenantIsolationService;
    private final ReferralAuthorizationService authorizationService;
    private final ReferralAuditService auditService;

    @Value("${hyrrapp.referral.public-base-url:http://localhost:8080}")
    private String publicBaseUrl = "http://localhost:8080";

    @Override
    @Transactional
    public ReferralTokenDto generateToken(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            GenerateReferralTokenRequest request) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);
        UserPrincipal principal = extractPrincipalOrThrow(authentication);

        ReferralCampaignEntity campaign = findCampaignOrThrow(campaignId, effectiveCompanyId);
        assertCampaignPermitsTokenGeneration(campaign);

        // Job-specific scope validation
        JobPosting job = null;
        TokenScope scope = TokenScope.CAMPAIGN;
        if (request != null && request.getJobId() != null) {
            job = findAndValidateJobScope(effectiveCompanyId, campaign.getId(), request.getJobId());
            scope = TokenScope.JOB_SPECIFIC;
        }

        // Idempotency check: Return existing token if requested with matching idempotency key
        if (request != null && request.getIdempotencyKey() != null && !request.getIdempotencyKey().trim().isEmpty()) {
            Optional<ReferralTokenEntity> existing = tokenRepository
                    .findByIdempotencyKeyAndCompanyId(request.getIdempotencyKey().trim(), effectiveCompanyId);
            if (existing.isPresent()) {
                log.info("Returning cached token for idempotency key: {}", request.getIdempotencyKey());
                return toDto(existing.get(), campaign, job);
            }
        }

        // Reuse existing active token option
        if (request != null && Boolean.TRUE.equals(request.getReuseExistingActive())) {
            Optional<ReferralTokenEntity> existingActive;
            if (scope == TokenScope.JOB_SPECIFIC && job != null) {
                existingActive = tokenRepository.findFirstByCompanyIdAndCampaignIdAndJobIdAndStatus(
                        effectiveCompanyId, campaign.getId(), job.getId(), TokenStatus.ACTIVE);
            } else {
                existingActive = tokenRepository.findFirstByCompanyIdAndCampaignIdAndJobIdIsNullAndStatus(
                        effectiveCompanyId, campaign.getId(), TokenStatus.ACTIVE);
            }
            if (existingActive.isPresent() && !existingActive.get().isExpired()) {
                log.info("Reusing existing active token id={} for campaign id={}", existingActive.get().getId(), campaign.getId());
                return toDto(existingActive.get(), campaign, job);
            }
        }

        // Resolve expiration timestamp according to Module 14 policy
        LocalDateTime expiresAt = resolveTokenExpiration(request, campaign);

        // Collision-resistant generation and persistence loop
        ReferralTokenEntity savedToken = null;
        int attempts = 0;

        while (attempts < MAX_COLLISION_RETRIES) {
            attempts++;
            SecureTokenGenerationResult tokenGenResult = tokenGenerator.generateToken();
            String candidateToken = tokenGenResult.getTokenValue();

            ReferralTokenEntity tokenEntity = ReferralTokenEntity.builder()
                    .tokenValue(candidateToken)
                    .companyId(effectiveCompanyId)
                    .campaignId(campaign.getId())
                    .jobId(job != null ? job.getId() : null)
                    .tokenScope(scope)
                    .status(TokenStatus.ACTIVE)
                    .tokenFormatVersion(tokenGenResult.getFormatVersion())
                    .entropyBits(tokenGenResult.getEntropyBits())
                    .idempotencyKey(request != null ? request.getIdempotencyKey() : null)
                    .createdByUserId(principal.getId())
                    .expiresAt(expiresAt)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();

            try {
                savedToken = tokenRepository.saveAndFlush(tokenEntity);
                break; // Successfully persisted without uniqueness collision
            } catch (DataIntegrityViolationException ex) {
                String message = ex.getMessage() != null ? ex.getMessage().toLowerCase() : "";
                Throwable rootCause = ex.getRootCause();
                String rootMessage = rootCause != null && rootCause.getMessage() != null ? rootCause.getMessage().toLowerCase() : "";

                boolean isTokenCollision = message.contains("uq_ref_token_value")
                        || message.contains("token_value")
                        || rootMessage.contains("uq_ref_token_value")
                        || rootMessage.contains("token_value")
                        || tokenRepository.existsByTokenValue(candidateToken);

                if (isTokenCollision) {
                    log.warn("Referral token collision detected (attempt {} of {}). Retrying with fresh cryptographic randomness...",
                            attempts, MAX_COLLISION_RETRIES);
                    if (attempts >= MAX_COLLISION_RETRIES) {
                        log.error("Referral token generation exhausted max retries ({}) due to collisions", MAX_COLLISION_RETRIES);
                        throw new ReferralDomainException(
                                "REF-TOKEN-COLLISION",
                                ReferralErrorCode.INTERNAL_REFERRAL_ERROR,
                                "Referral token generation failed due to repeated collisions. Please retry."
                        );
                    }
                } else {
                    // Non-collision integrity failure, rethrow directly
                    throw ex;
                }
            }
        }

        if (savedToken == null) {
            throw new ReferralDomainException(
                    "REF-TOKEN-FAILED",
                    ReferralErrorCode.INTERNAL_REFERRAL_ERROR,
                    "Failed to persist referral token"
            );
        }

        String maskedToken = SecureReferralTokenGenerator.maskToken(savedToken.getTokenValue());

        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.REFERRAL_CAMPAIGN_UPDATED,
                "REFERRAL_TOKEN",
                savedToken.getId(),
                null,
                effectiveCompanyId,
                principal.getId(),
                ReferralAuditOutcome.SUCCESS,
                null,
                Map.of("tokenId", savedToken.getId(), "maskedToken", maskedToken, "scope", scope.name(), "action", "GENERATE_TOKEN"),
                Map.of("expiresAt", expiresAt != null ? expiresAt.toString() : "none", "tokenFormatVersion", savedToken.getTokenFormatVersion()),
                "Created secure referral token " + maskedToken + " for campaign #" + campaign.getId(),
                "ReferralTokenService",
                "POST /api/v1/referrals/campaigns/" + campaign.getId() + "/tokens",
                Map.of("entropyBits", savedToken.getEntropyBits())
        );

        log.info("Successfully generated secure referral token id={}, scope={}, expiresAt={}",
                savedToken.getId(), scope, expiresAt);

        return toDto(savedToken, campaign, job);
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralTokenDto getTokenById(Authentication authentication, Long companyId, Long tokenId) {
        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);
        ReferralTokenEntity token = tokenRepository.findByIdAndCompanyId(tokenId, effectiveCompanyId)
                .orElseThrow(() -> new ReferralNotFoundException("Referral token not found with ID: " + tokenId));

        ReferralCampaignEntity campaign = campaignRepository.findById(token.getCampaignId()).orElse(null);
        JobPosting job = token.getJobId() != null ? jobPostingRepository.findById(token.getJobId()).orElse(null) : null;

        return toDto(token, campaign, job);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReferralTokenDto> getTokensForCampaign(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            TokenStatus statusFilter) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);
        ReferralCampaignEntity campaign = findCampaignOrThrow(campaignId, effectiveCompanyId);

        List<ReferralTokenEntity> tokens;
        if (statusFilter != null) {
            tokens = tokenRepository.findByCompanyIdAndCampaignIdAndStatusOrderByCreatedAtDesc(
                    effectiveCompanyId, campaignId, statusFilter);
        } else {
            tokens = tokenRepository.findByCompanyIdAndCampaignIdOrderByCreatedAtDesc(
                    effectiveCompanyId, campaignId);
        }

        return tokens.stream().map(t -> {
            JobPosting job = t.getJobId() != null ? jobPostingRepository.findById(t.getJobId()).orElse(null) : null;
            return toDto(t, campaign, job);
        }).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PublicReferralTokenResolutionDto resolvePublicToken(String tokenValue) {
        if (tokenValue == null || tokenValue.trim().isEmpty()) {
            throw new ReferralValidationException("Token value is required");
        }

        String normalizedToken = tokenValue.trim();
        Optional<ReferralTokenEntity> tokenOpt = tokenRepository.findByTokenValue(normalizedToken);
        if (tokenOpt.isEmpty()) {
            return PublicReferralTokenResolutionDto.builder()
                    .tokenValue(normalizedToken)
                    .active(false)
                    .valid(false)
                    .status("NOT_FOUND")
                    .invalidReason("TOKEN_NOT_FOUND")
                    .build();
        }

        ReferralTokenEntity token = tokenOpt.get();
        ReferralCampaignEntity campaign = campaignRepository.findById(token.getCampaignId()).orElse(null);
        JobPosting job = token.getJobId() != null ? jobPostingRepository.findById(token.getJobId()).orElse(null) : null;

        // Authoritative runtime checks:
        // 1. Explicit revocation check (terminal)
        if (token.getStatus() == TokenStatus.REVOKED) {
            return PublicReferralTokenResolutionDto.builder()
                    .tokenValue(token.getTokenValue())
                    .campaignId(token.getCampaignId())
                    .campaignName(campaign != null ? campaign.getName() : null)
                    .jobId(token.getJobId())
                    .jobTitle(job != null ? job.getTitle() : null)
                    .tokenScope(token.getTokenScope())
                    .active(false)
                    .valid(false)
                    .status("REVOKED")
                    .invalidReason("REVOKED")
                    .expiresAt(token.getExpiresAt())
                    .build();
        }

        // 2. Expiration boundary check (currentTime >= expiresAt or status == EXPIRED)
        if (token.isExpired()) {
            return PublicReferralTokenResolutionDto.builder()
                    .tokenValue(token.getTokenValue())
                    .campaignId(token.getCampaignId())
                    .campaignName(campaign != null ? campaign.getName() : null)
                    .jobId(token.getJobId())
                    .jobTitle(job != null ? job.getTitle() : null)
                    .tokenScope(token.getTokenScope())
                    .active(false)
                    .valid(false)
                    .status("EXPIRED")
                    .invalidReason("EXPIRED")
                    .expiresAt(token.getExpiresAt())
                    .build();
        }

        // 3. Campaign status check
        if (campaign == null || campaign.getStatus() != ReferralCampaignStatus.ACTIVE) {
            return PublicReferralTokenResolutionDto.builder()
                    .tokenValue(token.getTokenValue())
                    .campaignId(token.getCampaignId())
                    .campaignName(campaign != null ? campaign.getName() : null)
                    .jobId(token.getJobId())
                    .jobTitle(job != null ? job.getTitle() : null)
                    .tokenScope(token.getTokenScope())
                    .active(false)
                    .valid(false)
                    .status("CAMPAIGN_INACTIVE")
                    .invalidReason("CAMPAIGN_INACTIVE")
                    .expiresAt(token.getExpiresAt())
                    .build();
        }

        // 4. Job association check (for job-specific tokens)
        if (token.getTokenScope() == TokenScope.JOB_SPECIFIC && token.getJobId() != null) {
            Optional<ReferralCampaignJobEntity> assoc = campaignJobRepository
                    .findByCampaignIdAndJobId(campaign.getId(), token.getJobId());
            if (assoc.isEmpty() || assoc.get().getStatus() != ReferralCampaignJobStatus.ACTIVE) {
                return PublicReferralTokenResolutionDto.builder()
                        .tokenValue(token.getTokenValue())
                        .campaignId(token.getCampaignId())
                        .campaignName(campaign.getName())
                        .jobId(token.getJobId())
                        .jobTitle(job != null ? job.getTitle() : null)
                        .tokenScope(token.getTokenScope())
                        .active(false)
                        .valid(false)
                        .status("JOB_INACTIVE")
                        .invalidReason("JOB_INACTIVE")
                        .expiresAt(token.getExpiresAt())
                        .build();
            }
        }

        // Token is fully valid and active for referral submissions
        return PublicReferralTokenResolutionDto.builder()
                .tokenValue(token.getTokenValue())
                .campaignId(token.getCampaignId())
                .campaignName(campaign.getName())
                .jobId(token.getJobId())
                .jobTitle(job != null ? job.getTitle() : null)
                .tokenScope(token.getTokenScope())
                .active(true)
                .valid(true)
                .status("ACTIVE")
                .expiresAt(token.getExpiresAt())
                .build();
    }

    @Override
    @Transactional
    public ReferralTokenDto revokeToken(
            Authentication authentication,
            Long companyId,
            Long tokenId,
            RevokeReferralTokenRequest request) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);
        UserPrincipal principal = extractPrincipalOrThrow(authentication);

        ReferralTokenEntity token = tokenRepository.findByIdAndCompanyId(tokenId, effectiveCompanyId)
                .orElseThrow(() -> new ReferralNotFoundException("Referral token not found with ID: " + tokenId));

        ReferralCampaignEntity campaign = campaignRepository.findById(token.getCampaignId()).orElse(null);
        JobPosting job = token.getJobId() != null ? jobPostingRepository.findById(token.getJobId()).orElse(null) : null;

        // Idempotency: If already revoked, return existing state without duplicate history or timestamp modification
        if (token.getStatus() == TokenStatus.REVOKED) {
            log.info("Referral token id={} was already revoked. Returning idempotent result.", tokenId);
            return toDto(token, campaign, job);
        }

        String reason = (request != null && request.getReason() != null && !request.getReason().trim().isEmpty())
                ? request.getReason().trim()
                : "Revoked by administrator";
        String reasonCode = (request != null && request.getReasonCode() != null && !request.getReasonCode().trim().isEmpty())
                ? request.getReasonCode().trim()
                : "MANUAL_OVERRIDE";

        token.setStatus(TokenStatus.REVOKED);
        token.setRevokedAt(LocalDateTime.now());
        token.setRevokedByUserId(principal.getId());
        token.setRevocationReason(reason);
        token.setRevocationReasonCode(reasonCode);

        ReferralTokenEntity saved = tokenRepository.saveAndFlush(token);
        String maskedToken = SecureReferralTokenGenerator.maskToken(saved.getTokenValue());

        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.REFERRAL_CAMPAIGN_UPDATED,
                "REFERRAL_TOKEN",
                saved.getId(),
                null,
                effectiveCompanyId,
                principal.getId(),
                ReferralAuditOutcome.SUCCESS,
                null,
                Map.of("tokenId", saved.getId(), "maskedToken", maskedToken, "action", "REVOKE_TOKEN"),
                Map.of("revocationReason", reason, "revocationReasonCode", reasonCode, "revokedAt", saved.getRevokedAt().toString()),
                "Revoked referral token " + maskedToken + " with reason: " + reason,
                "ReferralTokenService",
                "POST /api/v1/referrals/tokens/" + tokenId + "/revoke",
                Map.of("status", "REVOKED")
        );

        log.info("Successfully revoked referral token id={}, maskedToken={}, reasonCode={}",
                saved.getId(), maskedToken, reasonCode);

        return toDto(saved, campaign, job);
    }

    @Override
    @Transactional
    public ReferralTokenDto extendTokenExpiration(
            Authentication authentication,
            Long companyId,
            Long tokenId,
            ExtendTokenExpirationRequest request) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);
        UserPrincipal principal = extractPrincipalOrThrow(authentication);

        ReferralTokenEntity token = tokenRepository.findByIdAndCompanyId(tokenId, effectiveCompanyId)
                .orElseThrow(() -> new ReferralNotFoundException("Referral token not found with ID: " + tokenId));

        ReferralCampaignEntity campaign = campaignRepository.findById(token.getCampaignId()).orElse(null);
        JobPosting job = token.getJobId() != null ? jobPostingRepository.findById(token.getJobId()).orElse(null) : null;

        // Terminal check: Revoked links are irreversible and cannot be renewed or extended
        if (token.getStatus() == TokenStatus.REVOKED) {
            throw new ReferralDomainException(
                    "REF-TOKEN-REVOKED",
                    ReferralErrorCode.INVALID_STATUS_TRANSITION,
                    "Cannot extend expiration of a revoked referral token. Revocation is permanent and irreversible."
            );
        }

        if (request == null || request.getNewExpiresAt() == null) {
            throw new ReferralValidationException("New expiration date is required");
        }

        LocalDateTime newExpiresAt = request.getNewExpiresAt();
        LocalDateTime now = LocalDateTime.now();

        if (!newExpiresAt.isAfter(now)) {
            throw new ReferralValidationException("New expiration timestamp must be in the future: " + newExpiresAt);
        }

        // Enforce max validity: cannot exceed 365 days from creation
        LocalDateTime maxPermitted = (token.getCreatedAt() != null ? token.getCreatedAt() : now).plusDays(MAX_VALIDITY_DAYS);
        if (newExpiresAt.isAfter(maxPermitted)) {
            throw new ReferralValidationException(
                    "New expiration timestamp cannot exceed the maximum permitted validity period of " +
                    MAX_VALIDITY_DAYS + " days (max: " + maxPermitted + ")");
        }

        LocalDateTime previousExpiresAt = token.getExpiresAt();
        token.setExpiresAt(newExpiresAt);

        // If the token was EXPIRED, extending the expiration to a future timestamp reactivates it
        if (token.getStatus() == TokenStatus.EXPIRED) {
            token.setStatus(TokenStatus.ACTIVE);
            log.info("Reactivating expired token id={} to ACTIVE due to expiration extension", token.getId());
        }

        ReferralTokenEntity saved = tokenRepository.saveAndFlush(token);
        String maskedToken = SecureReferralTokenGenerator.maskToken(saved.getTokenValue());

        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.REFERRAL_CAMPAIGN_UPDATED,
                "REFERRAL_TOKEN",
                saved.getId(),
                null,
                effectiveCompanyId,
                principal.getId(),
                ReferralAuditOutcome.SUCCESS,
                null,
                Map.of("tokenId", saved.getId(), "maskedToken", maskedToken, "action", "EXTEND_EXPIRATION"),
                Map.of("previousExpiresAt", previousExpiresAt != null ? previousExpiresAt.toString() : "none",
                       "newExpiresAt", newExpiresAt.toString(),
                       "reason", request.getExtensionReason() != null ? request.getExtensionReason() : "none"),
                "Extended referral token expiration for " + maskedToken + " to " + newExpiresAt,
                "ReferralTokenService",
                "PUT /api/v1/referrals/tokens/" + tokenId + "/expiration",
                Map.of("status", saved.getStatus().name())
        );

        log.info("Successfully extended expiration for token id={}, previousExpiresAt={}, newExpiresAt={}",
                saved.getId(), previousExpiresAt, newExpiresAt);

        return toDto(saved, campaign, job);
    }

    @Override
    @Transactional
    public int sweepExpiredTokens() {
        LocalDateTime now = LocalDateTime.now();
        int sweptCount = tokenRepository.markExpiredTokens(TokenStatus.ACTIVE, TokenStatus.EXPIRED, now);
        if (sweptCount > 0) {
            log.info("Referral link expiration sweep completed at {}: marked {} tokens as EXPIRED", now, sweptCount);
        }
        return sweptCount;
    }

    // --- Private Helper Methods ---

    private LocalDateTime resolveTokenExpiration(GenerateReferralTokenRequest request, ReferralCampaignEntity campaign) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt;

        if (request != null && request.getExpiresAt() != null) {
            expiresAt = request.getExpiresAt();
            if (!expiresAt.isAfter(now)) {
                throw new ReferralValidationException("Expiration date must be in the future: " + expiresAt);
            }
            if (expiresAt.isAfter(now.plusDays(MAX_VALIDITY_DAYS))) {
                throw new ReferralValidationException(
                        "Expiration date cannot exceed " + MAX_VALIDITY_DAYS + " days from now");
            }
        } else if (request != null && request.getValidityDays() != null && request.getValidityDays() > 0) {
            int days = request.getValidityDays();
            if (days > MAX_VALIDITY_DAYS) {
                throw new ReferralValidationException(
                        "Validity duration cannot exceed " + MAX_VALIDITY_DAYS + " days");
            }
            expiresAt = now.plusDays(days);
        } else {
            // Default 30-day validity
            expiresAt = now.plusDays(DEFAULT_VALIDITY_DAYS);
        }

        // Cap to campaign end date if campaign ends earlier
        if (campaign.getEndDate() != null && expiresAt.isAfter(campaign.getEndDate())) {
            log.debug("Capping referral token expiration from {} to campaign end date {}", expiresAt, campaign.getEndDate());
            expiresAt = campaign.getEndDate();
        }

        return expiresAt;
    }

    private UserPrincipal extractPrincipalOrThrow(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authentication required");
        }
        return principal;
    }

    private Long resolveAuthorizedCompanyId(Authentication authentication, Long requestedCompanyId, ReferralPermission permission) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        boolean isPlatformAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN;

        Long effectiveCompanyId = requestedCompanyId;
        if (effectiveCompanyId == null) {
            effectiveCompanyId = TenantContextHolder.getTenantId();
        }

        if (effectiveCompanyId == null) {
            if (isPlatformAdmin) {
                throw new ReferralValidationException(
                        "Company ID is required for platform admin referral token operations",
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

    private ReferralCampaignEntity findCampaignOrThrow(Long campaignId, Long companyId) {
        return campaignRepository.findById(campaignId)
                .filter(c -> Objects.equals(c.getCompanyId(), companyId))
                .orElseThrow(() -> new ReferralNotFoundException("Referral campaign not found with ID: " + campaignId));
    }

    private JobPosting findAndValidateJobScope(Long companyId, Long campaignId, Long jobId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ReferralNotFoundException("Job posting not found with ID: " + jobId));

        if (!Objects.equals(job.getCompanyId(), companyId)) {
            throw new ReferralAccessDeniedException(
                    "Job posting with ID " + jobId + " does not belong to authorized company #" + companyId
            );
        }

        Optional<ReferralCampaignJobEntity> association = campaignJobRepository.findByCampaignIdAndJobId(campaignId, jobId);
        if (association.isEmpty() || association.get().getStatus() != ReferralCampaignJobStatus.ACTIVE) {
            throw new ReferralValidationException(
                    "Job posting #" + jobId + " is not an active target job for campaign #" + campaignId,
                    Map.of("jobId", "Job must be actively associated with this campaign")
            );
        }

        return job;
    }

    private void assertCampaignPermitsTokenGeneration(ReferralCampaignEntity campaign) {
        if (campaign.getStatus() == ReferralCampaignStatus.CANCELLED ||
                campaign.getStatus() == ReferralCampaignStatus.ARCHIVED ||
                campaign.getStatus() == ReferralCampaignStatus.SUSPENDED ||
                campaign.getStatus() == ReferralCampaignStatus.PAUSED) {
            throw new ReferralDomainException(
                    "REF-TOKEN-CAMP-001",
                    ReferralErrorCode.INACTIVE_CAMPAIGN,
                    "Cannot generate referral token for campaign in status " + campaign.getStatus()
            );
        }
    }

    private ReferralTokenDto toDto(ReferralTokenEntity entity, ReferralCampaignEntity campaign, JobPosting job) {
        boolean isExpired = entity.isExpired();
        boolean isRevoked = entity.isRevoked();
        boolean isCurrentlyValid = entity.isCurrentlyValid() && (campaign != null && campaign.getStatus() == ReferralCampaignStatus.ACTIVE);

        Long remainingSeconds = null;
        if (entity.getExpiresAt() != null) {
            LocalDateTime now = LocalDateTime.now();
            remainingSeconds = now.isBefore(entity.getExpiresAt())
                    ? Duration.between(now, entity.getExpiresAt()).getSeconds()
                    : 0L;
        }

        String base = (publicBaseUrl != null && !publicBaseUrl.trim().isEmpty())
                ? publicBaseUrl.replaceAll("/+$", "")
                : "http://localhost:8080";
        String canonicalUrl = (entity.getJobId() != null)
                ? base + "/jobs/" + entity.getJobId() + "?ref=" + entity.getTokenValue()
                : base + "/apply?ref=" + entity.getTokenValue();

        return ReferralTokenDto.builder()
                .id(entity.getId())
                .tokenValue(entity.getTokenValue())
                .maskedToken(SecureReferralTokenGenerator.maskToken(entity.getTokenValue()))
                .canonicalUrl(canonicalUrl)
                .companyId(entity.getCompanyId())
                .campaignId(entity.getCampaignId())
                .campaignName(campaign != null ? campaign.getName() : "Campaign #" + entity.getCampaignId())
                .campaignCode(campaign != null ? campaign.getCampaignCode() : null)
                .jobId(entity.getJobId())
                .jobTitle(job != null ? job.getTitle() : null)
                .tokenScope(entity.getTokenScope())
                .status(isExpired && !isRevoked ? TokenStatus.EXPIRED : entity.getStatus())
                .tokenFormatVersion(entity.getTokenFormatVersion())
                .entropyBits(entity.getEntropyBits())
                .idempotencyKey(entity.getIdempotencyKey())
                .createdByUserId(entity.getCreatedByUserId())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .expiresAt(entity.getExpiresAt())
                .revokedAt(entity.getRevokedAt())
                .revokedByUserId(entity.getRevokedByUserId())
                .revocationReason(entity.getRevocationReason())
                .revocationReasonCode(entity.getRevocationReasonCode())
                .expired(isExpired)
                .revoked(isRevoked)
                .currentlyValid(isCurrentlyValid)
                .remainingValiditySeconds(remainingSeconds)
                .build();
    }
}
