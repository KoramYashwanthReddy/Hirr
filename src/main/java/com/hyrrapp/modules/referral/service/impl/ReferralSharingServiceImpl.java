package com.hyrrapp.modules.referral.service.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralShareInteractionEntity;
import com.hyrrapp.modules.referral.entity.ReferralTokenEntity;
import com.hyrrapp.modules.referral.exception.*;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralShareInteractionRepository;
import com.hyrrapp.modules.referral.repository.ReferralTokenRepository;
import com.hyrrapp.modules.referral.security.SecureReferralTokenGenerator;
import com.hyrrapp.modules.referral.service.ReferralAuditService;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralSharingService;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Production implementation of Module 15: Multi-Channel Referral Link Distribution & Sharing Integration.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralSharingServiceImpl implements ReferralSharingService {

    private final ReferralTokenRepository tokenRepository;
    private final ReferralCampaignRepository campaignRepository;
    private final JobPostingRepository jobPostingRepository;
    private final CompanyRepository companyRepository;
    private final ReferralShareInteractionRepository interactionRepository;
    private final ReferralTenantIsolationService tenantIsolationService;
    private final ReferralAuthorizationService authorizationService;
    private final ReferralAuditService auditService;

    @Value("${hyrrapp.referral.public-base-url:http://localhost:8080}")
    private String publicBaseUrl = "http://localhost:8080";

    @Override
    @Transactional(readOnly = true)
    public List<ShareableReferralLinkDto> getShareableLinks(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            Long jobId) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_LINK_OWN_READ);
        UserPrincipal principal = extractPrincipalOrThrow(authentication);

        boolean isElevated = principal.getRole() == Role.SUPER_ADMIN
                || principal.getRole() == Role.SYSTEM_ADMIN
                || principal.getRole() == Role.ADMIN
                || principal.getRole() == Role.COMPANY_OWNER
                || principal.getRole() == Role.COMPANY_ADMIN
                || principal.getRole() == Role.RECRUITER
                || principal.getRole() == Role.HIRING_MANAGER;

        List<ReferralTokenEntity> tokens;
        if (campaignId != null) {
            tokens = tokenRepository.findByCompanyIdAndCampaignId(effectiveCompanyId, campaignId);
        } else {
            tokens = tokenRepository.findByCompanyId(effectiveCompanyId);
        }

        if (jobId != null) {
            tokens = tokens.stream()
                    .filter(t -> Objects.equals(t.getJobId(), jobId))
                    .collect(Collectors.toList());
        }

        // Standard referrers only view links they generated; elevated admins view company-wide links
        if (!isElevated) {
            tokens = tokens.stream()
                    .filter(t -> Objects.equals(t.getCreatedByUserId(), principal.getId()))
                    .collect(Collectors.toList());
        }

        Map<Long, ReferralCampaignEntity> campaignMap = new HashMap<>();
        Map<Long, JobPosting> jobMap = new HashMap<>();

        return tokens.stream().map(token -> {
            ReferralCampaignEntity campaign = campaignMap.computeIfAbsent(
                    token.getCampaignId(),
                    id -> campaignRepository.findById(id).orElse(null)
            );

            JobPosting job = null;
            if (token.getJobId() != null) {
                job = jobMap.computeIfAbsent(
                        token.getJobId(),
                        id -> jobPostingRepository.findById(id).orElse(null)
                );
            }

            boolean isExpired = token.isExpired();
            boolean isRevoked = token.isRevoked();
            boolean isCampaignActive = campaign != null && campaign.getStatus() == ReferralCampaignStatus.ACTIVE;
            boolean isShareable = token.isCurrentlyValid() && isCampaignActive;

            String unshareableReason = null;
            if (isRevoked) {
                unshareableReason = "TOKEN_REVOKED";
            } else if (isExpired) {
                unshareableReason = "TOKEN_EXPIRED";
            } else if (!isCampaignActive) {
                unshareableReason = campaign != null
                        ? "CAMPAIGN_" + campaign.getStatus().name()
                        : "CAMPAIGN_NOT_FOUND";
            }

            String canonicalUrl = buildCanonicalUrl(token);

            return ShareableReferralLinkDto.builder()
                    .tokenId(token.getId())
                    .tokenValue(token.getTokenValue())
                    .maskedToken(SecureReferralTokenGenerator.maskToken(token.getTokenValue()))
                    .companyId(token.getCompanyId())
                    .campaignId(token.getCampaignId())
                    .campaignName(campaign != null ? campaign.getName() : "Campaign #" + token.getCampaignId())
                    .jobId(token.getJobId())
                    .jobTitle(job != null ? job.getTitle() : null)
                    .tokenScope(token.getTokenScope())
                    .canonicalUrl(canonicalUrl)
                    .status(isExpired && !isRevoked ? TokenStatus.EXPIRED : token.getStatus())
                    .createdAt(token.getCreatedAt())
                    .expiresAt(token.getExpiresAt())
                    .shareable(isShareable)
                    .unshareableReason(unshareableReason)
                    .supportedChannels(Arrays.asList(SharingChannel.values()))
                    .build();
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralSharingPayloadDto getSharingPayload(
            Authentication authentication,
            Long companyId,
            Long tokenId) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_LINK_OWN_READ);
        UserPrincipal principal = extractPrincipalOrThrow(authentication);

        ReferralTokenEntity token = tokenRepository.findByIdAndCompanyId(tokenId, effectiveCompanyId)
                .orElseThrow(() -> new ReferralNotFoundException("Referral token not found with ID: " + tokenId));

        assertCallerAuthorizedForToken(token, principal);

        if (token.isRevoked()) {
            throw new ReferralDomainException(
                    "REF-SHARE-REVOKED",
                    ReferralErrorCode.INVALID_STATUS_TRANSITION,
                    "Cannot generate sharing payload for a revoked referral link"
            );
        }

        if (token.isExpired()) {
            throw new ReferralDomainException(
                    "REF-SHARE-EXPIRED",
                    ReferralErrorCode.REFERRAL_LINK_EXPIRED,
                    "Cannot generate sharing payload for an expired referral link"
            );
        }

        ReferralCampaignEntity campaign = campaignRepository.findById(token.getCampaignId())
                .filter(c -> Objects.equals(c.getCompanyId(), effectiveCompanyId))
                .orElseThrow(() -> new ReferralNotFoundException("Referral campaign not found with ID: " + token.getCampaignId()));

        if (campaign.getStatus() != ReferralCampaignStatus.ACTIVE) {
            throw new ReferralDomainException(
                    "REF-SHARE-CAMPAIGN-INACTIVE",
                    ReferralErrorCode.INACTIVE_CAMPAIGN,
                    "Referral campaign is currently in status " + campaign.getStatus() + " and cannot accept shared referrals"
            );
        }

        JobPosting job = null;
        if (token.getJobId() != null) {
            job = jobPostingRepository.findById(token.getJobId()).orElse(null);
        }

        String companyName = companyRepository.findById(effectiveCompanyId)
                .map(Company::getName)
                .orElse("our company");

        String canonicalUrl = buildCanonicalUrl(token);

        String suggestedSubject;
        String suggestedMessage;
        String messageHeader;

        if (job != null && job.getTitle() != null && !job.getTitle().trim().isEmpty()) {
            suggestedSubject = "Exciting Opportunity at " + companyName + ": " + job.getTitle();
            messageHeader = "Hi! I thought you'd be a great fit for the " + job.getTitle() + " role at " + companyName + ".";
            suggestedMessage = messageHeader + " Check out the job details and apply using my referral link:\n" + canonicalUrl;
        } else {
            suggestedSubject = "Career Opportunities at " + companyName;
            messageHeader = "Hi! We're hiring at " + companyName + " across multiple roles.";
            suggestedMessage = messageHeader + " Explore opportunities and apply with my referral link:\n" + canonicalUrl;
        }

        Map<String, String> channelUrls = new LinkedHashMap<>();
        channelUrls.put("whatsapp", "https://api.whatsapp.com/send?text=" + urlEncode(suggestedMessage));
        channelUrls.put("telegram", "https://t.me/share/url?url=" + urlEncode(canonicalUrl) + "&text=" + urlEncode(messageHeader));
        channelUrls.put("linkedin", "https://www.linkedin.com/sharing/share-offsite/?url=" + urlEncode(canonicalUrl));
        channelUrls.put("email", "mailto:?subject=" + urlEncode(suggestedSubject) + "&body=" + urlEncode(suggestedMessage));

        return ReferralSharingPayloadDto.builder()
                .tokenId(token.getId())
                .tokenValue(token.getTokenValue())
                .canonicalUrl(canonicalUrl)
                .companyId(effectiveCompanyId)
                .companyDisplayName(companyName)
                .campaignId(campaign.getId())
                .campaignName(campaign.getName())
                .jobId(token.getJobId())
                .jobTitle(job != null ? job.getTitle() : null)
                .tokenScope(token.getTokenScope())
                .suggestedSubject(suggestedSubject)
                .suggestedMessage(suggestedMessage)
                .channelUrls(channelUrls)
                .supportedChannels(Arrays.asList(SharingChannel.values()))
                .shareable(true)
                .expiresAt(token.getExpiresAt())
                .build();
    }

    @Override
    @Transactional
    public ReferralShareInteractionDto recordShareInteraction(
            Authentication authentication,
            Long companyId,
            Long tokenId,
            RecordShareInteractionRequest request,
            String userAgent,
            String clientIp) {

        if (request == null || request.getChannel() == null || request.getOutcome() == null) {
            throw new ReferralValidationException("Sharing channel and interaction outcome are mandatory");
        }

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_LINK_OWN_READ);
        UserPrincipal principal = extractPrincipalOrThrow(authentication);

        ReferralTokenEntity token = tokenRepository.findByIdAndCompanyId(tokenId, effectiveCompanyId)
                .orElseThrow(() -> new ReferralNotFoundException("Referral token not found with ID: " + tokenId));

        assertCallerAuthorizedForToken(token, principal);

        if (token.isRevoked()) {
            throw new ReferralDomainException(
                    "REF-SHARE-REVOKED",
                    ReferralErrorCode.INVALID_STATUS_TRANSITION,
                    "Cannot record share interaction for a revoked referral link"
            );
        }

        if (token.isExpired()) {
            throw new ReferralDomainException(
                    "REF-SHARE-EXPIRED",
                    ReferralErrorCode.REFERRAL_LINK_EXPIRED,
                    "Cannot record share interaction for an expired referral link"
            );
        }

        // Idempotency verification: Return existing record on duplicate idempotency key
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().trim().isEmpty()) {
            Optional<ReferralShareInteractionEntity> existing = interactionRepository
                    .findByCompanyIdAndIdempotencyKey(effectiveCompanyId, request.getIdempotencyKey().trim());
            if (existing.isPresent()) {
                log.info("Returning existing share interaction for idempotency key: {}", request.getIdempotencyKey());
                return toInteractionDto(existing.get());
            }
        }

        String ipHash = hashClientIp(clientIp);
        String sanitizedUserAgent = userAgent != null && userAgent.length() > 250
                ? userAgent.substring(0, 250)
                : userAgent;

        ReferralShareInteractionEntity entity = ReferralShareInteractionEntity.builder()
                .tokenId(token.getId())
                .companyId(effectiveCompanyId)
                .campaignId(token.getCampaignId())
                .actorUserId(principal.getId())
                .channel(request.getChannel())
                .outcome(request.getOutcome())
                .idempotencyKey(request.getIdempotencyKey() != null ? request.getIdempotencyKey().trim() : null)
                .userAgent(sanitizedUserAgent)
                .ipHash(ipHash)
                .createdAt(LocalDateTime.now())
                .build();

        ReferralShareInteractionEntity saved = interactionRepository.save(entity);

        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.REFERRAL_LINK_SHARED,
                "REFERRAL_TOKEN",
                token.getId(),
                null,
                token.getCampaignId(),
                effectiveCompanyId,
                ReferralAuditOutcome.SUCCESS,
                "Shared referral link via " + request.getChannel() + " with outcome " + request.getOutcome(),
                Collections.emptyMap(),
                Map.of("channel", request.getChannel().name(), "outcome", request.getOutcome().name()),
                null,
                request.getIdempotencyKey(),
                "ReferralSharingService",
                Map.of("tokenId", token.getId(), "actorUserId", principal.getId())
        );

        log.info("Recorded share interaction id={} for token id={}, channel={}, outcome={}",
                saved.getId(), token.getId(), request.getChannel(), request.getOutcome());

        return toInteractionDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ShareInteractionSummaryDto getShareInteractionSummary(
            Authentication authentication,
            Long companyId,
            Long tokenId) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_LINK_OWN_READ);
        UserPrincipal principal = extractPrincipalOrThrow(authentication);

        ReferralTokenEntity token = tokenRepository.findByIdAndCompanyId(tokenId, effectiveCompanyId)
                .orElseThrow(() -> new ReferralNotFoundException("Referral token not found with ID: " + tokenId));

        assertCallerAuthorizedForToken(token, principal);

        List<ReferralShareInteractionEntity> interactions =
                interactionRepository.findByTokenIdAndCompanyIdOrderByCreatedAtDesc(tokenId, effectiveCompanyId);

        Map<SharingChannel, Long> channelCounts = new EnumMap<>(SharingChannel.class);
        Map<ShareInteractionOutcome, Long> outcomeCounts = new EnumMap<>(ShareInteractionOutcome.class);

        for (SharingChannel channel : SharingChannel.values()) {
            channelCounts.put(channel, 0L);
        }
        for (ShareInteractionOutcome outcome : ShareInteractionOutcome.values()) {
            outcomeCounts.put(outcome, 0L);
        }

        LocalDateTime lastInteractedAt = null;

        for (ReferralShareInteractionEntity i : interactions) {
            channelCounts.put(i.getChannel(), channelCounts.getOrDefault(i.getChannel(), 0L) + 1L);
            outcomeCounts.put(i.getOutcome(), outcomeCounts.getOrDefault(i.getOutcome(), 0L) + 1L);
            if (lastInteractedAt == null || (i.getCreatedAt() != null && i.getCreatedAt().isAfter(lastInteractedAt))) {
                lastInteractedAt = i.getCreatedAt();
            }
        }

        return ShareInteractionSummaryDto.builder()
                .tokenId(token.getId())
                .totalInteractions(interactions.size())
                .channelCounts(channelCounts)
                .outcomeCounts(outcomeCounts)
                .lastInteractedAt(lastInteractedAt)
                .build();
    }

    // --- Private Helper Methods ---

    private String buildCanonicalUrl(ReferralTokenEntity token) {
        String base = (publicBaseUrl != null && !publicBaseUrl.trim().isEmpty())
                ? publicBaseUrl.replaceAll("/+$", "")
                : "http://localhost:8080";

        if (token.getJobId() != null) {
            return base + "/jobs/" + token.getJobId() + "?ref=" + token.getTokenValue();
        }
        return base + "/apply?ref=" + token.getTokenValue();
    }

    private void assertCallerAuthorizedForToken(ReferralTokenEntity token, UserPrincipal principal) {
        boolean isElevated = principal.getRole() == Role.SUPER_ADMIN
                || principal.getRole() == Role.SYSTEM_ADMIN
                || principal.getRole() == Role.ADMIN
                || principal.getRole() == Role.COMPANY_OWNER
                || principal.getRole() == Role.COMPANY_ADMIN
                || principal.getRole() == Role.RECRUITER
                || principal.getRole() == Role.HIRING_MANAGER;

        if (!isElevated && !Objects.equals(token.getCreatedByUserId(), principal.getId())) {
            throw new ReferralAccessDeniedException(
                    "REF-SHARE-AUTH-002",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "User is not authorized to share referral links owned by another referrer"
            );
        }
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
                        "Company ID is required for platform admin referral sharing operations",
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

    private String urlEncode(String value) {
        if (value == null) return "";
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private String hashClientIp(String clientIp) {
        if (clientIp == null || clientIp.trim().isEmpty()) {
            return null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest((clientIp + ":HyrrAppShareSalt").getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            return "hash_unavailable";
        }
    }

    private ReferralShareInteractionDto toInteractionDto(ReferralShareInteractionEntity entity) {
        return ReferralShareInteractionDto.builder()
                .id(entity.getId())
                .tokenId(entity.getTokenId())
                .companyId(entity.getCompanyId())
                .campaignId(entity.getCampaignId())
                .actorUserId(entity.getActorUserId())
                .channel(entity.getChannel())
                .outcome(entity.getOutcome())
                .idempotencyKey(entity.getIdempotencyKey())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
