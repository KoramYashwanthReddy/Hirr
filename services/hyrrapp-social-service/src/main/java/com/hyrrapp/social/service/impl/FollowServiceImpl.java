package com.hyrrapp.social.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.social.domain.ProfileIdentity;
import com.hyrrapp.social.domain.ProfileType;
import com.hyrrapp.social.dto.FollowCountsResponse;
import com.hyrrapp.social.dto.FollowStatusResponse;
import com.hyrrapp.social.dto.FollowerUserResponse;
import com.hyrrapp.social.entity.Follow;
import com.hyrrapp.social.entity.TargetType;
import com.hyrrapp.social.repository.BlockRepository;
import com.hyrrapp.social.repository.FollowRepository;
import com.hyrrapp.social.security.UserPrincipal;
import com.hyrrapp.social.service.FollowService;
import com.hyrrapp.social.service.ProfileIdentityService;
import com.hyrrapp.social.service.SocialEventPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class FollowServiceImpl implements FollowService {

    private final FollowRepository followRepository;
    private final BlockRepository blockRepository;
    private final ProfileIdentityService profileIdentityService;
    private final FollowPersistenceHelper followPersistenceHelper;
    private final SocialEventPublisher eventPublisher;

    // ========================================================
    // Canonical ProfileIdentity Operations (Core Engine)
    // ========================================================

    @Override
    public FollowStatusResponse follow(ProfileIdentity follower, ProfileIdentity target) {
        if (follower == null || target == null) {
            throw new IllegalArgumentException("follower and target profile identities must not be null");
        }

        // Validate not self-follow
        profileIdentityService.validateNotSelfFollow(follower, target);

        // Validate follower profile eligibility
        profileIdentityService.validateActorProfile(follower.getType(), follower.getId());

        // Validate target profile eligibility
        profileIdentityService.validateTargetProfile(target.getType(), target.getId());

        // Validate blocking relationship integrity
        if (blockRepository != null && blockRepository.isBlockedBidirectional(
                follower.getType(), follower.getId(), target.getType(), target.getId())) {
            throw new AccessDeniedException("Action prohibited: a block exists between these profiles.");
        }

        TargetType targetType = profileIdentityService.toTargetType(target.getType());

        boolean alreadyFollowing = followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                follower.getType(), follower.getId(), targetType, target.getId());

        if (!alreadyFollowing) {
            Follow follow = Follow.builder()
                    .followerType(follower.getType())
                    .followerId(follower.getId())
                    .targetType(targetType)
                    .targetId(target.getId())
                    .createdAt(LocalDateTime.now())
                    .build();

            boolean newlySaved = followPersistenceHelper.saveFollowIdempotent(follow);
            if (newlySaved) {
                log.info("{} {} followed {} {}", follower.getType(), follower.getId(), targetType, target.getId());
                publishFollowCreatedEvent(follower, target);
            } else {
                log.debug("Concurrent follow request for {} {} -> {} {} resolved idempotently",
                        follower.getType(), follower.getId(), targetType, target.getId());
            }
        }

        return getFollowStatus(follower, target);
    }

    @Override
    @Transactional
    public FollowStatusResponse unfollow(ProfileIdentity follower, ProfileIdentity target) {
        if (follower == null || target == null) {
            throw new IllegalArgumentException("follower and target profile identities must not be null");
        }

        TargetType targetType = profileIdentityService.toTargetType(target.getType());

        followRepository.deleteByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                follower.getType(), follower.getId(), targetType, target.getId());
        log.info("{} {} unfollowed {} {}", follower.getType(), follower.getId(), targetType, target.getId());

        publishFollowRemovedEvent(follower, target);

        return getFollowStatus(follower, target);
    }

    @Override
    @Transactional
    public FollowStatusResponse toggleFollow(ProfileIdentity follower, ProfileIdentity target) {
        boolean currentlyFollowing = isFollowing(follower, target);
        if (currentlyFollowing) {
            return unfollow(follower, target);
        } else {
            return follow(follower, target);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public FollowStatusResponse getFollowStatus(ProfileIdentity follower, ProfileIdentity target) {
        if (target == null) {
            throw new IllegalArgumentException("target profile identity must not be null");
        }

        TargetType targetType = profileIdentityService.toTargetType(target.getType());
        boolean isFollowing = isFollowing(follower, target);
        long followerCount = followRepository.countByTargetTypeAndTargetId(targetType, target.getId());
        long followingCount = follower != null ?
                followRepository.countByFollowerTypeAndFollowerId(follower.getType(), follower.getId()) : 0;

        return FollowStatusResponse.builder()
                .isFollowing(isFollowing)
                .followerCount(followerCount)
                .followingCount(followingCount)
                .targetType(targetType)
                .targetId(target.getId())
                .followerType(follower != null ? follower.getType() : null)
                .followerId(follower != null ? follower.getId() : null)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isFollowing(ProfileIdentity follower, ProfileIdentity target) {
        if (follower == null || target == null) {
            return false;
        }
        TargetType targetType = profileIdentityService.toTargetType(target.getType());
        return followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                follower.getType(), follower.getId(), targetType, target.getId());
    }

    // ========================================================
    // Authenticated Actor Operations
    // ========================================================

    @Override
    public FollowStatusResponse follow(UserPrincipal principal, Long actingAsCompanyId, ProfileType targetType, Long targetId) {
        ProfileIdentity actor = profileIdentityService.resolveActorIdentity(principal, actingAsCompanyId);
        ProfileIdentity target = ProfileIdentity.of(targetType, targetId);
        return follow(actor, target);
    }

    @Override
    @Transactional
    public FollowStatusResponse unfollow(UserPrincipal principal, Long actingAsCompanyId, ProfileType targetType, Long targetId) {
        ProfileIdentity actor = profileIdentityService.resolveActorIdentity(principal, actingAsCompanyId);
        ProfileIdentity target = ProfileIdentity.of(targetType, targetId);
        return unfollow(actor, target);
    }

    @Override
    @Transactional(readOnly = true)
    public FollowStatusResponse getFollowStatus(UserPrincipal principal, Long actingAsCompanyId, ProfileType targetType, Long targetId) {
        ProfileIdentity actor = (principal != null) ? profileIdentityService.resolveActorIdentity(principal, actingAsCompanyId) : null;
        ProfileIdentity target = ProfileIdentity.of(targetType, targetId);
        return getFollowStatus(actor, target);
    }

    // ========================================================
    // Backward-Compatible & Convenience Operations
    // ========================================================

    @Override
    public FollowStatusResponse follow(Long followerId, TargetType targetType, Long targetId) {
        if (followerId == null || targetType == null || targetId == null) {
            throw new IllegalArgumentException("followerId, targetType, and targetId must not be null");
        }
        ProfileIdentity follower = ProfileIdentity.user(followerId);
        ProfileIdentity target = ProfileIdentity.of(profileIdentityService.toProfileType(targetType), targetId);
        return follow(follower, target);
    }

    @Override
    @Transactional
    public FollowStatusResponse unfollow(Long followerId, TargetType targetType, Long targetId) {
        if (followerId == null || targetType == null || targetId == null) {
            throw new IllegalArgumentException("followerId, targetType, and targetId must not be null");
        }
        ProfileIdentity follower = ProfileIdentity.user(followerId);
        ProfileIdentity target = ProfileIdentity.of(profileIdentityService.toProfileType(targetType), targetId);
        return unfollow(follower, target);
    }

    @Override
    @Transactional
    public FollowStatusResponse toggleFollow(Long followerId, TargetType targetType, Long targetId) {
        if (followerId == null || targetType == null || targetId == null) {
            throw new IllegalArgumentException("followerId, targetType, and targetId must not be null");
        }
        ProfileIdentity follower = ProfileIdentity.user(followerId);
        ProfileIdentity target = ProfileIdentity.of(profileIdentityService.toProfileType(targetType), targetId);
        return toggleFollow(follower, target);
    }

    @Override
    @Transactional(readOnly = true)
    public FollowStatusResponse getFollowStatus(Long followerId, TargetType targetType, Long targetId) {
        ProfileIdentity follower = followerId != null ? ProfileIdentity.user(followerId) : null;
        ProfileIdentity target = ProfileIdentity.of(profileIdentityService.toProfileType(targetType), targetId);
        return getFollowStatus(follower, target);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FollowerUserResponse> getFollowers(TargetType targetType, Long targetId) {
        return getFollowers(null, targetType, targetId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FollowerUserResponse> getFollowers(UserPrincipal viewerPrincipal, TargetType targetType, Long targetId) {
        profileIdentityService.validateProfileListAccess(viewerPrincipal, profileIdentityService.toProfileType(targetType), targetId);
        List<Follow> follows = followRepository.findByTargetTypeAndTargetId(targetType, targetId);
        List<FollowerUserResponse> responseList = new ArrayList<>();

        for (Follow f : follows) {
            responseList.add(FollowerUserResponse.builder()
                    .id(f.getFollowerId())
                    .name(f.getFollowerType() == ProfileType.COMPANY ? "Company #" + f.getFollowerId() : "User #" + f.getFollowerId())
                    .headline(f.getFollowerType() == ProfileType.COMPANY ? "Enterprise Organization" : "Professional Member")
                    .avatarUrl(null)
                    .location("Global")
                    .targetType(targetType)
                    .profileType(f.getFollowerType())
                    .isFollowing(false)
                    .followedAt(f.getCreatedAt())
                    .build());
        }
        return responseList;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FollowerUserResponse> getFollowing(Long followerId, TargetType targetType) {
        List<Follow> follows = targetType != null ?
                followRepository.findByFollowerIdAndTargetType(followerId, targetType) :
                followRepository.findByFollowerId(followerId);

        List<FollowerUserResponse> responseList = new ArrayList<>();
        for (Follow f : follows) {
            responseList.add(FollowerUserResponse.builder()
                    .id(f.getTargetId())
                    .name(f.getTargetType() == TargetType.COMPANY ? "Company #" + f.getTargetId() : "User #" + f.getTargetId())
                    .headline(f.getTargetType() == TargetType.COMPANY ? "Enterprise Organization" : "Professional Member")
                    .targetType(f.getTargetType())
                    .profileType(f.getTargetType() == TargetType.COMPANY ? ProfileType.COMPANY : ProfileType.USER)
                    .followedAt(f.getCreatedAt())
                    .build());
        }
        return responseList;
    }

    @Override
    @Transactional(readOnly = true)
    public FollowCountsResponse getCounts(ProfileIdentity identity) {
        if (identity == null) {
            throw new IllegalArgumentException("identity must not be null");
        }
        profileIdentityService.validateTargetProfile(identity.getType(), identity.getId());
        TargetType targetType = profileIdentityService.toTargetType(identity.getType());
        long followers = followRepository.countByTargetTypeAndTargetId(targetType, identity.getId());
        long following = followRepository.countByFollowerTypeAndFollowerId(identity.getType(), identity.getId());

        return FollowCountsResponse.builder()
                .userId(identity.isUser() ? identity.getId() : null)
                .profileType(identity.getType())
                .profileId(identity.getId())
                .followerCount(followers)
                .followingCount(following)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public FollowCountsResponse getCounts(Long userId) {
        return getCounts(ProfileIdentity.user(userId));
    }

    // ========================================================
    // Paginated Followers & Following Implementation
    // ========================================================

    @Override
    @Transactional(readOnly = true)
    public PageResponse<FollowerUserResponse> getFollowersPaginated(
            UserPrincipal viewerPrincipal,
            ProfileType targetType,
            Long targetId,
            Pageable pageable,
            String query) {

        ProfileIdentity target = profileIdentityService.validateTargetProfile(targetType, targetId);
        profileIdentityService.validateProfileListAccess(viewerPrincipal, targetType, targetId);
        TargetType entityTargetType = profileIdentityService.toTargetType(target.getType());

        int safePage = Math.max(0, pageable.getPageNumber());
        int safeSize = Math.min(100, Math.max(1, pageable.getPageSize()));
        Pageable safePageable = PageRequest.of(
                safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt", "id"));

        Page<Follow> followPage = followRepository.findByTargetTypeAndTargetId(entityTargetType, target.getId(), safePageable);

        if (followPage.isEmpty()) {
            return PageResponse.of(Page.empty(safePageable));
        }

        Set<String> viewerFollowedKeys = new HashSet<>();
        if (viewerPrincipal != null && viewerPrincipal.getId() != null) {
            Long viewerId = viewerPrincipal.getId();
            for (Follow f : followPage.getContent()) {
                TargetType itemTargetType = profileIdentityService.toTargetType(f.getFollowerType());
                boolean viewerFollowing = followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                        ProfileType.USER, viewerId, itemTargetType, f.getFollowerId());
                if (viewerFollowing) {
                    viewerFollowedKeys.add(f.getFollowerType().name() + ":" + f.getFollowerId());
                }
            }
        }

        List<FollowerUserResponse> responses = new ArrayList<>();
        String normalizedQuery = (query != null && !query.isBlank()) ? query.trim().toLowerCase() : null;

        for (Follow f : followPage.getContent()) {
            String name = (f.getFollowerType() == ProfileType.COMPANY) ? "Company #" + f.getFollowerId() : "User #" + f.getFollowerId();
            String headline = (f.getFollowerType() == ProfileType.COMPANY) ? "Enterprise Organization" : "Professional Member";
            String location = "Global";

            if (normalizedQuery == null || name.toLowerCase().contains(normalizedQuery)) {
                boolean isFollowing = viewerFollowedKeys.contains(f.getFollowerType().name() + ":" + f.getFollowerId());
                responses.add(FollowerUserResponse.builder()
                        .id(f.getFollowerId())
                        .name(name)
                        .headline(headline)
                        .avatarUrl(null)
                        .location(location)
                        .targetType(profileIdentityService.toTargetType(f.getFollowerType()))
                        .profileType(f.getFollowerType())
                        .isFollowing(isFollowing)
                        .followedAt(f.getCreatedAt())
                        .build());
            }
        }

        Page<FollowerUserResponse> resultPage = new PageImpl<>(responses, safePageable, followPage.getTotalElements());
        return PageResponse.of(resultPage);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<FollowerUserResponse> getFollowingPaginated(
            UserPrincipal viewerPrincipal,
            ProfileType sourceType,
            Long sourceId,
            TargetType filterTargetType,
            Pageable pageable,
            String query) {

        ProfileIdentity source = profileIdentityService.validateTargetProfile(sourceType, sourceId);
        profileIdentityService.validateProfileListAccess(viewerPrincipal, sourceType, sourceId);

        int safePage = Math.max(0, pageable.getPageNumber());
        int safeSize = Math.min(100, Math.max(1, pageable.getPageSize()));
        Pageable safePageable = PageRequest.of(
                safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt", "id"));

        Page<Follow> followPage;
        if (filterTargetType != null) {
            followPage = followRepository.findByFollowerTypeAndFollowerIdAndTargetType(
                    source.getType(), source.getId(), filterTargetType, safePageable);
        } else {
            followPage = followRepository.findByFollowerTypeAndFollowerId(
                    source.getType(), source.getId(), safePageable);
        }

        if (followPage.isEmpty()) {
            return PageResponse.of(Page.empty(safePageable));
        }

        List<FollowerUserResponse> responses = new ArrayList<>();
        String normalizedQuery = (query != null && !query.isBlank()) ? query.trim().toLowerCase() : null;

        for (Follow f : followPage.getContent()) {
            String name = (f.getTargetType() == TargetType.COMPANY) ? "Company #" + f.getTargetId() : "User #" + f.getTargetId();
            String headline = (f.getTargetType() == TargetType.COMPANY) ? "Enterprise Organization" : "Professional Member";

            if (normalizedQuery == null || name.toLowerCase().contains(normalizedQuery)) {
                responses.add(FollowerUserResponse.builder()
                        .id(f.getTargetId())
                        .name(name)
                        .headline(headline)
                        .avatarUrl(null)
                        .location("Global")
                        .targetType(f.getTargetType())
                        .profileType(f.getTargetType() == TargetType.COMPANY ? ProfileType.COMPANY : ProfileType.USER)
                        .isFollowing(true)
                        .followedAt(f.getCreatedAt())
                        .build());
            }
        }

        Page<FollowerUserResponse> resultPage = new PageImpl<>(responses, safePageable, followPage.getTotalElements());
        return PageResponse.of(resultPage);
    }

    private void publishFollowCreatedEvent(ProfileIdentity follower, ProfileIdentity target) {
        try {
            eventPublisher.publishEvent(
                    "SOCIAL_FOLLOW_CREATED",
                    follower.getType() + ":" + follower.getId() + "->" + target.getType() + ":" + target.getId(),
                    Map.of(
                            "followerType", follower.getType().name(),
                            "followerId", follower.getId(),
                            "targetType", target.getType().name(),
                            "targetId", target.getId(),
                            "timestamp", LocalDateTime.now().toString()
                    ),
                    UUID.randomUUID().toString()
            );
        } catch (Exception e) {
            log.warn("Failed to publish SOCIAL_FOLLOW_CREATED event: {}", e.getMessage());
        }
    }

    private void publishFollowRemovedEvent(ProfileIdentity follower, ProfileIdentity target) {
        try {
            eventPublisher.publishEvent(
                    "SOCIAL_FOLLOW_REMOVED",
                    follower.getType() + ":" + follower.getId() + "->" + target.getType() + ":" + target.getId(),
                    Map.of(
                            "followerType", follower.getType().name(),
                            "followerId", follower.getId(),
                            "targetType", target.getType().name(),
                            "targetId", target.getId(),
                            "timestamp", LocalDateTime.now().toString()
                    ),
                    UUID.randomUUID().toString()
            );
        } catch (Exception e) {
            log.warn("Failed to publish SOCIAL_FOLLOW_REMOVED event: {}", e.getMessage());
        }
    }
}
