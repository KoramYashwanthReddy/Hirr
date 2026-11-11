package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralAttributionEntity;
import com.hyrrapp.modules.referral.entity.ReferralTokenEntity;
import com.hyrrapp.modules.referral.model.ConflictClassification;
import com.hyrrapp.modules.referral.model.ConflictStatus;
import com.hyrrapp.modules.referral.model.ReferralInteractionOutcome;
import com.hyrrapp.modules.referral.model.ReferralInteractionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

/**
 * Service contract for Module 17: Multi-Click Attribution, Duplicate Claims & Attribution Conflict Resolution.
 */
public interface ReferralAttributionConflictService {

    Page<AttributionConflictDto> getCompanyConflicts(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            Long jobId,
            ConflictStatus status,
            ConflictClassification classification,
            Pageable pageable
    );

    AttributionConflictDto getConflictById(
            Authentication authentication,
            Long companyId,
            Long conflictId
    );

    AttributionConflictResolutionResultDto resolveConflict(
            Authentication authentication,
            Long companyId,
            Long conflictId,
            ResolveAttributionConflictRequest request
    );

    ReferralAttributionDto correctAttribution(
            Authentication authentication,
            Long companyId,
            Long attributionId,
            AttributionCorrectionRequest request
    );

    Page<ReferralInteractionDto> getCompanyInteractions(
            Authentication authentication,
            Long companyId,
            Long attributionId,
            Long candidateUserId,
            Long tokenId,
            Pageable pageable
    );

    void recordInteraction(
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
            String idempotencyKey
    );

    AttributionConflictDto recordCompetingClaim(
            Long companyId,
            ReferralAttributionEntity existing,
            ReferralTokenEntity competingToken,
            Long competingReferrerId,
            Long candidateUserId,
            String candidateEmail,
            ConflictClassification classification
    );
}

