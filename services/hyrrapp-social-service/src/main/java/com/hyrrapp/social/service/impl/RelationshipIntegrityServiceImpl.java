package com.hyrrapp.social.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.social.domain.ProfileType;
import com.hyrrapp.social.dto.BlockRequest;
import com.hyrrapp.social.dto.BlockedProfileResponse;
import com.hyrrapp.social.dto.ModerationReportResponse;
import com.hyrrapp.social.dto.ProfileReportRequest;
import com.hyrrapp.social.entity.Block;
import com.hyrrapp.social.entity.TargetType;
import com.hyrrapp.social.repository.BlockRepository;
import com.hyrrapp.social.repository.FollowRepository;
import com.hyrrapp.social.security.UserPrincipal;
import com.hyrrapp.social.service.RelationshipIntegrityService;
import com.hyrrapp.social.service.SocialEventPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class RelationshipIntegrityServiceImpl implements RelationshipIntegrityService {

    private final BlockRepository blockRepository;
    private final FollowRepository followRepository;
    private final SocialEventPublisher eventPublisher;

    @Override
    @Transactional
    public BlockedProfileResponse block(UserPrincipal blockerPrincipal, BlockRequest request) {
        if (blockerPrincipal == null) {
            throw new IllegalArgumentException("Authenticated user required to perform block action");
        }
        Long blockerId = blockerPrincipal.getId();
        Long targetId = request.getTargetId();
        ProfileType targetType = request.getTargetType() != null ? request.getTargetType() : ProfileType.USER;

        // Prevent self-block
        if (targetType == ProfileType.USER && Objects.equals(blockerId, targetId)) {
            throw new IllegalArgumentException("Users cannot block themselves");
        }

        String targetName = (targetType == ProfileType.COMPANY) ? "Company #" + targetId : "User #" + targetId;
        String headline = (targetType == ProfileType.COMPANY) ? "Enterprise Organization" : "Professional Member";

        // Idempotent block persistence
        Block block = blockRepository.findByBlockerTypeAndBlockerIdAndBlockedTypeAndBlockedId(
                ProfileType.USER, blockerId, targetType, targetId)
                .orElse(null);

        if (block == null) {
            block = Block.builder()
                    .blockerType(ProfileType.USER)
                    .blockerId(blockerId)
                    .blockedType(targetType)
                    .blockedId(targetId)
                    .reason(request.getReason())
                    .createdAt(LocalDateTime.now())
                    .build();
            block = blockRepository.save(block);
            log.info("USER {} blocked {} {}", blockerId, targetType, targetId);

            publishBlockCreatedEvent(blockerId, targetType, targetId, request.getReason());
        }

        // Sever any existing follow relationships in BOTH directions
        try {
            TargetType targetTargetType = (targetType == ProfileType.COMPANY) ? TargetType.COMPANY : TargetType.USER;
            followRepository.deleteByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                    ProfileType.USER, blockerId, targetTargetType, targetId);

            if (targetType == ProfileType.USER) {
                followRepository.deleteByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                        ProfileType.USER, targetId, TargetType.USER, blockerId);
            }
        } catch (Exception e) {
            log.warn("Error severing mutual follow relationships during block: {}", e.getMessage());
        }

        return BlockedProfileResponse.builder()
                .id(block.getId())
                .blockedId(targetId)
                .blockedType(targetType)
                .name(targetName)
                .headline(headline)
                .avatarUrl(null)
                .reason(block.getReason())
                .blockedAt(block.getCreatedAt())
                .build();
    }

    @Override
    @Transactional
    public void unblock(UserPrincipal blockerPrincipal, Long targetId, ProfileType targetType) {
        if (blockerPrincipal == null) {
            throw new IllegalArgumentException("Authenticated user required to perform unblock action");
        }
        ProfileType safeTargetType = targetType != null ? targetType : ProfileType.USER;
        blockRepository.deleteByBlockerTypeAndBlockerIdAndBlockedTypeAndBlockedId(
                ProfileType.USER, blockerPrincipal.getId(), safeTargetType, targetId);
        log.info("USER {} unblocked {} {}", blockerPrincipal.getId(), safeTargetType, targetId);

        publishBlockRemovedEvent(blockerPrincipal.getId(), safeTargetType, targetId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isBlocked(ProfileType actorType, Long actorId, ProfileType targetType, Long targetId) {
        if (actorId == null || targetId == null) return false;
        return blockRepository.isBlockedBidirectional(actorType, actorId, targetType, targetId);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<BlockedProfileResponse> getBlockedProfiles(UserPrincipal blockerPrincipal, Pageable pageable) {
        if (blockerPrincipal == null) {
            return PageResponse.of(Page.empty(pageable));
        }
        Page<Block> blocksPage = blockRepository.findByBlockerTypeAndBlockerId(
                ProfileType.USER, blockerPrincipal.getId(), pageable);

        Page<BlockedProfileResponse> mapped = blocksPage.map(b -> BlockedProfileResponse.builder()
                .id(b.getId())
                .blockedId(b.getBlockedId())
                .blockedType(b.getBlockedType())
                .name((b.getBlockedType() == ProfileType.COMPANY) ? "Company #" + b.getBlockedId() : "User #" + b.getBlockedId())
                .headline((b.getBlockedType() == ProfileType.COMPANY) ? "Enterprise Organization" : "Professional Member")
                .avatarUrl(null)
                .reason(b.getReason())
                .blockedAt(b.getCreatedAt())
                .build());

        return PageResponse.of(mapped);
    }

    @Override
    @Transactional
    public ModerationReportResponse reportProfile(
            UserPrincipal reporterPrincipal, ProfileReportRequest request, String ipAddress, String userAgent) {
        if (reporterPrincipal == null) {
            throw new IllegalArgumentException("Authenticated reporter required");
        }

        String code = "REP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String targetType = request.getTargetType().toUpperCase();
        Long targetId = request.getTargetId();

        try {
            eventPublisher.publishEvent(
                    "SOCIAL_PROFILE_REPORTED",
                    code,
                    Map.of(
                            "reportCode", code,
                            "reporterId", reporterPrincipal.getId(),
                            "reporterEmail", reporterPrincipal.getEmail() != null ? reporterPrincipal.getEmail() : "anonymous",
                            "targetType", targetType,
                            "targetId", targetId,
                            "reason", request.getReason(),
                            "details", request.getDetails() != null ? request.getDetails() : "",
                            "ipAddress", ipAddress != null ? ipAddress : "0.0.0.0",
                            "userAgent", userAgent != null ? userAgent : "Unknown"
                    ),
                    UUID.randomUUID().toString()
            );
        } catch (Exception e) {
            log.warn("Failed to publish SOCIAL_PROFILE_REPORTED event: {}", e.getMessage());
        }

        return ModerationReportResponse.builder()
                .id(code)
                .numericId(1L)
                .type(targetType)
                .targetTitle("Reported " + targetType + " #" + targetId)
                .targetEmail(null)
                .targetId(targetId)
                .reporter(reporterPrincipal.getEmail())
                .reason(request.getReason())
                .details(request.getDetails())
                .status("PENDING")
                .ipAddress(ipAddress)
                .userAgent(userAgent)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    private void publishBlockCreatedEvent(Long blockerId, ProfileType blockedType, Long blockedId, String reason) {
        try {
            eventPublisher.publishEvent(
                    "SOCIAL_BLOCK_CREATED",
                    "USER:" + blockerId + "->" + blockedType.name() + ":" + blockedId,
                    Map.of(
                            "blockerType", ProfileType.USER.name(),
                            "blockerId", blockerId,
                            "blockedType", blockedType.name(),
                            "blockedId", blockedId,
                            "reason", reason != null ? reason : "",
                            "timestamp", LocalDateTime.now().toString()
                    ),
                    UUID.randomUUID().toString()
            );
        } catch (Exception e) {
            log.warn("Failed to publish SOCIAL_BLOCK_CREATED event: {}", e.getMessage());
        }
    }

    private void publishBlockRemovedEvent(Long blockerId, ProfileType blockedType, Long blockedId) {
        try {
            eventPublisher.publishEvent(
                    "SOCIAL_BLOCK_REMOVED",
                    "USER:" + blockerId + "->" + blockedType.name() + ":" + blockedId,
                    Map.of(
                            "blockerType", ProfileType.USER.name(),
                            "blockerId", blockerId,
                            "blockedType", blockedType.name(),
                            "blockedId", blockedId,
                            "timestamp", LocalDateTime.now().toString()
                    ),
                    UUID.randomUUID().toString()
            );
        } catch (Exception e) {
            log.warn("Failed to publish SOCIAL_BLOCK_REMOVED event: {}", e.getMessage());
        }
    }
}
