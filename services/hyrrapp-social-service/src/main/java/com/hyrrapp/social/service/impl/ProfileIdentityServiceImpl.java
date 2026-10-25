package com.hyrrapp.social.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.social.domain.ProfileIdentity;
import com.hyrrapp.social.domain.ProfileType;
import com.hyrrapp.social.dto.FollowStatusResponse;
import com.hyrrapp.social.entity.TargetType;
import com.hyrrapp.social.repository.FollowRepository;
import com.hyrrapp.social.security.UserPrincipal;
import com.hyrrapp.social.service.ProfileIdentityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProfileIdentityServiceImpl implements ProfileIdentityService {

    private final FollowRepository followRepository;

    @Override
    @Transactional(readOnly = true)
    public ProfileIdentity resolveActorIdentity(UserPrincipal principal, Long actingAsCompanyId) {
        if (principal == null || principal.getId() == null) {
            throw new UnauthorizedException("Authentication is required to perform follow actions");
        }

        if (actingAsCompanyId != null) {
            if (actingAsCompanyId <= 0) {
                throw new BadRequestException("Company ID must be a positive number: " + actingAsCompanyId);
            }

            // Verify company association via principal claims if companyId is set on principal
            if (principal.getCompanyId() != null && !principal.getCompanyId().equals(actingAsCompanyId)) {
                String role = principal.getRole();
                boolean isSystemAdmin = "ADMIN".equalsIgnoreCase(role) || "SUPER_ADMIN".equalsIgnoreCase(role);
                if (!isSystemAdmin) {
                    throw new AccessDeniedException("User is not authorized to act on behalf of company: " + actingAsCompanyId);
                }
            }

            return ProfileIdentity.company(actingAsCompanyId);
        }

        return ProfileIdentity.user(principal.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public ProfileIdentity validateTargetProfile(ProfileType targetType, Long targetId) {
        if (targetType == null) {
            throw new BadRequestException("Target profile type is required");
        }
        if (targetId == null || targetId <= 0) {
            throw new BadRequestException("Target profile ID must be a positive number: " + targetId);
        }

        return ProfileIdentity.of(targetType, targetId);
    }

    @Override
    public void validateNotSelfFollow(ProfileIdentity actor, ProfileIdentity target) {
        if (actor != null && target != null
                && actor.getType() == target.getType()
                && actor.getId().equals(target.getId())) {
            throw new IllegalArgumentException("Users cannot follow themselves: " + actor.getType() + ":" + actor.getId() + " cannot follow itself");
        }
    }

    @Override
    public ProfileType toProfileType(TargetType targetType) {
        if (targetType == null) {
            throw new BadRequestException("TargetType must not be null");
        }
        try {
            return ProfileType.valueOf(targetType.name());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Target type " + targetType + " is not an eligible profile type for following");
        }
    }

    @Override
    public TargetType toTargetType(ProfileType profileType) {
        if (profileType == null) {
            throw new BadRequestException("ProfileType must not be null");
        }
        return TargetType.valueOf(profileType.name());
    }

    @Override
    @Transactional(readOnly = true)
    public ProfileIdentity resolveCanonicalIdentity(ProfileType profileType, Long profileId) {
        return validateTargetProfile(profileType, profileId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isProfileEligible(ProfileType profileType, Long profileId) {
        return profileType != null && profileId != null && profileId > 0;
    }

    @Override
    @Transactional(readOnly = true)
    public ProfileIdentity validateActorProfile(ProfileType actorType, Long actorId) {
        if (actorType == null) {
            throw new BadRequestException("Actor profile type is required");
        }
        if (actorId == null || actorId <= 0) {
            throw new BadRequestException("Actor profile ID must be a positive number: " + actorId);
        }
        return ProfileIdentity.of(actorType, actorId);
    }

    @Override
    @Transactional(readOnly = true)
    public void validateProfileListAccess(UserPrincipal viewerPrincipal, ProfileType profileType, Long profileId) {
        if (profileType == null) {
            throw new BadRequestException("Profile type is required");
        }
        if (profileId == null || profileId <= 0) {
            throw new BadRequestException("Profile ID must be a positive number: " + profileId);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public FollowStatusResponse resolveViewerStatus(
            UserPrincipal viewerPrincipal, ProfileType targetType, Long targetId) {
        if (targetType == null || targetId == null) {
            return FollowStatusResponse.builder().isFollowing(false).build();
        }

        TargetType entityTargetType = toTargetType(targetType);
        long followerCount = followRepository.countByTargetTypeAndTargetId(entityTargetType, targetId);
        long followingCount = 0;
        boolean isFollowing = false;
        Long followerId = null;
        ProfileType followerType = null;

        if (viewerPrincipal != null && viewerPrincipal.getId() != null) {
            followerId = viewerPrincipal.getId();
            followerType = ProfileType.USER;
            isFollowing = followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                    ProfileType.USER, followerId, entityTargetType, targetId);
            followingCount = followRepository.countByFollowerTypeAndFollowerId(ProfileType.USER, followerId);
        }

        return FollowStatusResponse.builder()
                .isFollowing(isFollowing)
                .followerCount(followerCount)
                .followingCount(followingCount)
                .targetType(entityTargetType)
                .targetId(targetId)
                .followerType(followerType)
                .followerId(followerId)
                .build();
    }
}
