package com.hyrrapp.modules.follow.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.dto.BlockRequest;
import com.hyrrapp.modules.follow.dto.BlockedProfileResponse;
import com.hyrrapp.modules.follow.dto.ProfileReportRequest;
import com.hyrrapp.modules.follow.entity.Block;
import com.hyrrapp.modules.follow.entity.TargetType;
import com.hyrrapp.modules.follow.repository.BlockRepository;
import com.hyrrapp.modules.follow.repository.FollowRepository;
import com.hyrrapp.modules.follow.service.RelationshipIntegrityService;
import com.hyrrapp.modules.superadmin.dto.ModerationReportResponse;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.ModerationReport;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.ModerationReportRepository;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class RelationshipIntegrityServiceImpl implements RelationshipIntegrityService {

    private final BlockRepository blockRepository;
    private final FollowRepository followRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final CompanyRepository companyRepository;
    private final ModerationReportRepository moderationReportRepository;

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

        // Validate target entity existence
        String targetName = "Member";
        String headline = "";
        String avatarUrl = null;

        if (targetType == ProfileType.USER) {
            User targetUser = userRepository.findById(targetId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + targetId));
            targetName = targetUser.getName() != null ? targetUser.getName() : "HirrApp Member";
            UserProfile profile = userProfileRepository.findByUserId(targetId).orElse(null);
            if (profile != null) {
                headline = profile.getHeadline() != null ? profile.getHeadline() : "";
                avatarUrl = profile.getProfilePhotoUrl();
            }
        } else if (targetType == ProfileType.COMPANY) {
            Company targetCompany = companyRepository.findById(targetId)
                    .orElseThrow(() -> new ResourceNotFoundException("Company not found with id: " + targetId));
            targetName = targetCompany.getName() != null ? targetCompany.getName() : "Company";
            headline = targetCompany.getIndustry() != null ? targetCompany.getIndustry() : "";
            avatarUrl = targetCompany.getLogoUrl();
        }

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
        }

        // Enforce boundary integrity: Sever any existing follow relationships in BOTH directions
        try {
            TargetType targetTargetType = targetType == ProfileType.COMPANY ? TargetType.COMPANY : TargetType.USER;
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
                .avatarUrl(avatarUrl)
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

        Page<BlockedProfileResponse> mapped = blocksPage.map(b -> {
            String name = "Member";
            String headline = "";
            String avatarUrl = null;

            if (b.getBlockedType() == ProfileType.USER) {
                User u = userRepository.findById(b.getBlockedId()).orElse(null);
                if (u != null) {
                    name = u.getName() != null ? u.getName() : "HirrApp Member";
                    UserProfile p = userProfileRepository.findByUserId(u.getId()).orElse(null);
                    if (p != null) {
                        headline = p.getHeadline() != null ? p.getHeadline() : "";
                        avatarUrl = p.getProfilePhotoUrl();
                    }
                }
            } else if (b.getBlockedType() == ProfileType.COMPANY) {
                Company c = companyRepository.findById(b.getBlockedId()).orElse(null);
                if (c != null) {
                    name = c.getName() != null ? c.getName() : "Company";
                    headline = c.getIndustry() != null ? c.getIndustry() : "";
                    avatarUrl = c.getLogoUrl();
                }
            }

            return BlockedProfileResponse.builder()
                    .id(b.getId())
                    .blockedId(b.getBlockedId())
                    .blockedType(b.getBlockedType())
                    .name(name)
                    .headline(headline)
                    .avatarUrl(avatarUrl)
                    .reason(b.getReason())
                    .blockedAt(b.getCreatedAt())
                    .build();
        });

        return PageResponse.of(mapped);
    }

    @Override
    @Transactional
    public ModerationReportResponse reportProfile(
            UserPrincipal reporterPrincipal, ProfileReportRequest request, String ipAddress, String userAgent) {
        if (reporterPrincipal == null) {
            throw new IllegalArgumentException("Authenticated reporter required");
        }

        String reporterEmail = reporterPrincipal.getEmail();
        String targetType = request.getTargetType().toUpperCase();
        Long targetId = request.getTargetId();
        String targetTitle = "Reported Profile";
        String targetEmail = null;

        if ("USER".equalsIgnoreCase(targetType)) {
            User u = userRepository.findById(targetId)
                    .orElseThrow(() -> new ResourceNotFoundException("Target user not found with id: " + targetId));
            targetTitle = u.getName() != null ? u.getName() : "User " + targetId;
            targetEmail = u.getEmail();
        } else if ("COMPANY".equalsIgnoreCase(targetType)) {
            Company c = companyRepository.findById(targetId)
                    .orElseThrow(() -> new ResourceNotFoundException("Target company not found with id: " + targetId));
            targetTitle = c.getName() != null ? c.getName() : "Company " + targetId;
            targetEmail = c.getEmail();
        }

        String code = "REP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        ModerationReport report = ModerationReport.builder()
                .reportCode(code)
                .targetType(targetType)
                .targetTitle(targetTitle)
                .targetEmail(targetEmail)
                .targetId(targetId)
                .reporter(reporterEmail)
                .reason(request.getReason())
                .details(request.getDetails())
                .status("PENDING")
                .ipAddress(ipAddress)
                .userAgent(userAgent)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        report = moderationReportRepository.save(report);
        log.info("Report {} submitted by user against {} {}", code, targetType, targetId);

        return ModerationReportResponse.builder()
                .id(report.getReportCode() != null ? report.getReportCode() : String.valueOf(report.getId()))
                .numericId(report.getId())
                .type(report.getTargetType())
                .targetTitle(report.getTargetTitle())
                .targetEmail(report.getTargetEmail())
                .targetId(report.getTargetId())
                .reporter(report.getReporter())
                .reason(report.getReason())
                .details(report.getDetails())
                .status(report.getStatus())
                .createdAt(report.getCreatedAt())
                .updatedAt(report.getUpdatedAt())
                .build();
    }
}
