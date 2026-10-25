package com.hyrrapp.modules.follow.service.impl;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.domain.ProfileIdentity;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.dto.FollowCountsResponse;
import com.hyrrapp.modules.follow.dto.FollowStatusResponse;
import com.hyrrapp.modules.follow.dto.FollowerUserResponse;
import com.hyrrapp.modules.follow.entity.Follow;
import com.hyrrapp.modules.follow.entity.TargetType;
import com.hyrrapp.modules.follow.repository.FollowRepository;
import com.hyrrapp.modules.follow.service.FollowService;
import com.hyrrapp.modules.follow.service.ProfileIdentityService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class FollowServiceImpl implements FollowService {

    private final FollowRepository followRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final CompanyRepository companyRepository;
    private final NotificationService notificationService;
    private final ProfileIdentityService profileIdentityService;
    private final FollowPersistenceHelper followPersistenceHelper;
    private final com.hyrrapp.modules.company.repository.CompanyMemberRepository companyMemberRepository;
    private final com.hyrrapp.modules.follow.repository.BlockRepository blockRepository;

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

        // Validate blocking relationship integrity (cannot follow if blocked in either direction)
        if (blockRepository != null && blockRepository.isBlockedBidirectional(
                follower.getType(), follower.getId(), target.getType(), target.getId())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Action prohibited: a block exists between these profiles.");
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
                sendNotificationSafely(follower, target);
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
    // Authenticated Actor Operations (REST & Security Integration)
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
            User follower = userRepository.findById(f.getFollowerId()).orElse(null);
            if (follower != null) {
                Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(follower.getId());
                String headline = profileOpt.map(UserProfile::getHeadline).orElse("HirrApp Member");
                String avatarUrl = profileOpt.map(UserProfile::getProfilePhotoUrl).orElse(null);
                String location = profileOpt.map(p -> formatLocation(p.getCity(), p.getState(), p.getCountry())).orElse("Global");

                responseList.add(FollowerUserResponse.builder()
                        .id(follower.getId())
                        .name(follower.getName() != null ? follower.getName() : follower.getFirstName() + " " + follower.getLastName())
                        .headline(headline)
                        .avatarUrl(avatarUrl)
                        .location(location)
                        .targetType(targetType)
                        .followedAt(f.getCreatedAt())
                        .build());
            }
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
            if (f.getTargetType() == TargetType.USER) {
                User targetUser = userRepository.findById(f.getTargetId()).orElse(null);
                if (targetUser != null) {
                    Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(targetUser.getId());
                    String headline = profileOpt.map(UserProfile::getHeadline).orElse("HirrApp Member");
                    String avatarUrl = profileOpt.map(UserProfile::getProfilePhotoUrl).orElse(null);
                    String location = profileOpt.map(p -> formatLocation(p.getCity(), p.getState(), p.getCountry())).orElse("Global");

                    responseList.add(FollowerUserResponse.builder()
                            .id(targetUser.getId())
                            .name(targetUser.getName() != null ? targetUser.getName() : targetUser.getFirstName() + " " + targetUser.getLastName())
                            .headline(headline)
                            .avatarUrl(avatarUrl)
                            .location(location)
                            .targetType(TargetType.USER)
                            .followedAt(f.getCreatedAt())
                            .build());
                }
            } else {
                responseList.add(FollowerUserResponse.builder()
                        .id(f.getTargetId())
                        .name(f.getTargetType() + " #" + f.getTargetId())
                        .headline(f.getTargetType().name() + " Entity")
                        .targetType(f.getTargetType())
                        .followedAt(f.getCreatedAt())
                        .build());
            }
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
        long peopleFollowing = followRepository.countByFollowerTypeAndFollowerIdAndTargetType(
                identity.getType(), identity.getId(), TargetType.USER);
        long companyFollowing = followRepository.countByFollowerTypeAndFollowerIdAndTargetType(
                identity.getType(), identity.getId(), TargetType.COMPANY);

        return FollowCountsResponse.builder()
                .userId(identity.isUser() ? identity.getId() : null)
                .profileType(identity.getType())
                .profileId(identity.getId())
                .followerCount(followers)
                .followingCount(following)
                .peopleFollowingCount(peopleFollowing)
                .companyFollowingCount(companyFollowing)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public FollowCountsResponse getCounts(Long userId) {
        return getCounts(ProfileIdentity.user(userId));
    }

    // ========================================================
    // Module 05: Paginated Followers & Following Implementation
    // ========================================================

    @Override
    @Transactional(readOnly = true)
    public com.hyrrapp.common.api.PageResponse<FollowerUserResponse> getFollowersPaginated(
            UserPrincipal viewerPrincipal,
            ProfileType targetType,
            Long targetId,
            org.springframework.data.domain.Pageable pageable,
            String query) {

        ProfileIdentity target = profileIdentityService.validateTargetProfile(targetType, targetId);
        profileIdentityService.validateProfileListAccess(viewerPrincipal, targetType, targetId);
        TargetType entityTargetType = profileIdentityService.toTargetType(target.getType());

        // Clamp pageable to prevent unbounded query sizes
        int safePage = Math.max(0, pageable.getPageNumber());
        int safeSize = Math.min(100, Math.max(1, pageable.getPageSize()));
        org.springframework.data.domain.Pageable safePageable = org.springframework.data.domain.PageRequest.of(
                safePage, safeSize, org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "createdAt", "id"));

        org.springframework.data.domain.Page<Follow> followPage =
                followRepository.findByTargetTypeAndTargetId(entityTargetType, target.getId(), safePageable);

        if (followPage.isEmpty()) {
            return com.hyrrapp.common.api.PageResponse.of(org.springframework.data.domain.Page.empty(safePageable));
        }

        // Collect follower IDs by type to avoid N+1 queries
        List<Long> userFollowerIds = followPage.getContent().stream()
                .filter(f -> f.getFollowerType() == ProfileType.USER)
                .map(Follow::getFollowerId)
                .distinct()
                .collect(java.util.stream.Collectors.toList());

        List<Long> companyFollowerIds = followPage.getContent().stream()
                .filter(f -> f.getFollowerType() == ProfileType.COMPANY)
                .map(Follow::getFollowerId)
                .distinct()
                .collect(java.util.stream.Collectors.toList());

        java.util.Map<Long, User> userMap = userRepository.findAllById(userFollowerIds).stream()
                .collect(java.util.stream.Collectors.toMap(User::getId, java.util.function.Function.identity()));

        java.util.Map<Long, UserProfile> userProfileMap = userFollowerIds.isEmpty()
                ? java.util.Collections.emptyMap()
                : userProfileRepository.findByUserIdIn(userFollowerIds).stream()
                        .filter(up -> up.getUserId() != null)
                        .collect(java.util.stream.Collectors.toMap(UserProfile::getUserId, java.util.function.Function.identity(), (a, b) -> a));

        java.util.Map<Long, Company> companyMap = companyRepository.findAllById(companyFollowerIds).stream()
                .collect(java.util.stream.Collectors.toMap(Company::getId, java.util.function.Function.identity()));

        // Batch resolve viewer follow status if viewer is authenticated
        java.util.Set<String> viewerFollowedKeys = new java.util.HashSet<>();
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
            FollowerUserResponse item = null;
            if (f.getFollowerType() == ProfileType.USER) {
                User u = userMap.get(f.getFollowerId());
                if (u != null && !u.isDeleted()) {
                    UserProfile p = userProfileMap.get(u.getId());
                    String name = u.getName() != null ? u.getName() : (u.getFirstName() + " " + u.getLastName()).trim();
                    String headline = p != null && p.getHeadline() != null ? p.getHeadline() : "HirrApp Member";
                    String avatarUrl = p != null ? p.getProfilePhotoUrl() : null;
                    String location = p != null ? formatLocation(p.getCity(), p.getState(), p.getCountry()) : "Global";

                    if (normalizedQuery == null || name.toLowerCase().contains(normalizedQuery) || headline.toLowerCase().contains(normalizedQuery)) {
                        boolean isFollowing = viewerFollowedKeys.contains("USER:" + u.getId());
                        item = FollowerUserResponse.builder()
                                .id(u.getId())
                                .name(name)
                                .headline(headline)
                                .avatarUrl(avatarUrl)
                                .location(location)
                                .targetType(TargetType.USER)
                                .profileType(ProfileType.USER)
                                .isFollowing(isFollowing)
                                .followedAt(f.getCreatedAt())
                                .build();
                    }
                }
            } else if (f.getFollowerType() == ProfileType.COMPANY) {
                Company c = companyMap.get(f.getFollowerId());
                if (c != null && !Boolean.TRUE.equals(c.getDeleted())) {
                    String name = c.getName() != null ? c.getName() : "Company #" + c.getId();
                    String headline = c.getIndustry() != null ? c.getIndustry() : "Organization";
                    String avatarUrl = c.getLogoUrl();
                    String location = formatLocation(c.getCity(), c.getState(), c.getCountry());

                    if (normalizedQuery == null || name.toLowerCase().contains(normalizedQuery) || headline.toLowerCase().contains(normalizedQuery)) {
                        boolean isFollowing = viewerFollowedKeys.contains("COMPANY:" + c.getId());
                        item = FollowerUserResponse.builder()
                                .id(c.getId())
                                .name(name)
                                .headline(headline)
                                .avatarUrl(avatarUrl)
                                .location(location)
                                .targetType(TargetType.COMPANY)
                                .profileType(ProfileType.COMPANY)
                                .isFollowing(isFollowing)
                                .followedAt(f.getCreatedAt())
                                .build();
                    }
                }
            }
            if (item != null) {
                responses.add(item);
            }
        }

        org.springframework.data.domain.Page<FollowerUserResponse> resultPage =
                new org.springframework.data.domain.PageImpl<>(responses, safePageable, followPage.getTotalElements());
        return com.hyrrapp.common.api.PageResponse.of(resultPage);
    }

    @Override
    @Transactional(readOnly = true)
    public com.hyrrapp.common.api.PageResponse<FollowerUserResponse> getFollowingPaginated(
            UserPrincipal viewerPrincipal,
            ProfileType sourceType,
            Long sourceId,
            TargetType filterTargetType,
            org.springframework.data.domain.Pageable pageable,
            String query) {

        ProfileIdentity source = profileIdentityService.validateTargetProfile(sourceType, sourceId);
        profileIdentityService.validateProfileListAccess(viewerPrincipal, sourceType, sourceId);

        int safePage = Math.max(0, pageable.getPageNumber());
        int safeSize = Math.min(100, Math.max(1, pageable.getPageSize()));
        org.springframework.data.domain.Pageable safePageable = org.springframework.data.domain.PageRequest.of(
                safePage, safeSize, org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "createdAt", "id"));

        org.springframework.data.domain.Page<Follow> followPage;
        if (filterTargetType != null) {
            followPage = followRepository.findByFollowerTypeAndFollowerIdAndTargetType(
                    source.getType(), source.getId(), filterTargetType, safePageable);
        } else {
            followPage = followRepository.findByFollowerTypeAndFollowerId(
                    source.getType(), source.getId(), safePageable);
        }

        if (followPage.isEmpty()) {
            return com.hyrrapp.common.api.PageResponse.of(org.springframework.data.domain.Page.empty(safePageable));
        }

        List<Long> targetUserIds = followPage.getContent().stream()
                .filter(f -> f.getTargetType() == TargetType.USER)
                .map(Follow::getTargetId)
                .distinct()
                .collect(java.util.stream.Collectors.toList());

        List<Long> targetCompanyIds = followPage.getContent().stream()
                .filter(f -> f.getTargetType() == TargetType.COMPANY)
                .map(Follow::getTargetId)
                .distinct()
                .collect(java.util.stream.Collectors.toList());

        java.util.Map<Long, User> userMap = userRepository.findAllById(targetUserIds).stream()
                .collect(java.util.stream.Collectors.toMap(User::getId, java.util.function.Function.identity()));

        java.util.Map<Long, UserProfile> userProfileMap = targetUserIds.isEmpty()
                ? java.util.Collections.emptyMap()
                : userProfileRepository.findByUserIdIn(targetUserIds).stream()
                        .filter(up -> up.getUserId() != null)
                        .collect(java.util.stream.Collectors.toMap(UserProfile::getUserId, java.util.function.Function.identity(), (a, b) -> a));

        java.util.Map<Long, Company> companyMap = companyRepository.findAllById(targetCompanyIds).stream()
                .collect(java.util.stream.Collectors.toMap(Company::getId, java.util.function.Function.identity()));

        java.util.Set<String> viewerFollowedKeys = new java.util.HashSet<>();
        if (viewerPrincipal != null && viewerPrincipal.getId() != null) {
            Long viewerId = viewerPrincipal.getId();
            for (Follow f : followPage.getContent()) {
                boolean viewerFollowing = followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                        ProfileType.USER, viewerId, f.getTargetType(), f.getTargetId());
                if (viewerFollowing) {
                    viewerFollowedKeys.add(f.getTargetType().name() + ":" + f.getTargetId());
                }
            }
        }

        List<FollowerUserResponse> responses = new ArrayList<>();
        String normalizedQuery = (query != null && !query.isBlank()) ? query.trim().toLowerCase() : null;

        for (Follow f : followPage.getContent()) {
            FollowerUserResponse item = null;
            if (f.getTargetType() == TargetType.USER) {
                User u = userMap.get(f.getTargetId());
                if (u != null && !u.isDeleted()) {
                    UserProfile p = userProfileMap.get(u.getId());
                    String name = u.getName() != null ? u.getName() : (u.getFirstName() + " " + u.getLastName()).trim();
                    String headline = p != null && p.getHeadline() != null ? p.getHeadline() : "HirrApp Member";
                    String avatarUrl = p != null ? p.getProfilePhotoUrl() : null;
                    String location = p != null ? formatLocation(p.getCity(), p.getState(), p.getCountry()) : "Global";

                    if (normalizedQuery == null || name.toLowerCase().contains(normalizedQuery) || headline.toLowerCase().contains(normalizedQuery)) {
                        boolean isFollowing = viewerFollowedKeys.contains("USER:" + u.getId());
                        item = FollowerUserResponse.builder()
                                .id(u.getId())
                                .name(name)
                                .headline(headline)
                                .avatarUrl(avatarUrl)
                                .location(location)
                                .targetType(TargetType.USER)
                                .profileType(ProfileType.USER)
                                .isFollowing(isFollowing)
                                .followedAt(f.getCreatedAt())
                                .build();
                    }
                }
            } else if (f.getTargetType() == TargetType.COMPANY) {
                Company c = companyMap.get(f.getTargetId());
                if (c != null && !Boolean.TRUE.equals(c.getDeleted())) {
                    String name = c.getName() != null ? c.getName() : "Company #" + c.getId();
                    String headline = c.getIndustry() != null ? c.getIndustry() : "Organization";
                    String avatarUrl = c.getLogoUrl();
                    String location = formatLocation(c.getCity(), c.getState(), c.getCountry());

                    if (normalizedQuery == null || name.toLowerCase().contains(normalizedQuery) || headline.toLowerCase().contains(normalizedQuery)) {
                        boolean isFollowing = viewerFollowedKeys.contains("COMPANY:" + c.getId());
                        item = FollowerUserResponse.builder()
                                .id(c.getId())
                                .name(name)
                                .headline(headline)
                                .avatarUrl(avatarUrl)
                                .location(location)
                                .targetType(TargetType.COMPANY)
                                .profileType(ProfileType.COMPANY)
                                .isFollowing(isFollowing)
                                .followedAt(f.getCreatedAt())
                                .build();
                    }
                }
            }
            if (item != null) {
                responses.add(item);
            }
        }

        org.springframework.data.domain.Page<FollowerUserResponse> resultPage =
                new org.springframework.data.domain.PageImpl<>(responses, safePageable, followPage.getTotalElements());
        return com.hyrrapp.common.api.PageResponse.of(resultPage);
    }

    // ========================================================
    // Internal Helpers
    // ========================================================

    private void sendNotificationSafely(ProfileIdentity follower, ProfileIdentity target) {
        try {
            String followerName;
            if (follower.isUser()) {
                User user = userRepository.findById(follower.getId()).orElse(null);
                followerName = (user != null && user.getName() != null) ? user.getName() : "A user";
            } else {
                Company company = companyRepository.findById(follower.getId()).orElse(null);
                followerName = (company != null && company.getName() != null) ? company.getName() : "A company";
            }

            if (target.getType() == ProfileType.USER) {
                notificationService.createNotification(CreateNotificationCommand.builder()
                        .userId(target.getId())
                        .type(NotificationType.NETWORK_NEW_FOLLOWER)
                        .title("New Follower")
                        .message(followerName + " started following your profile on HirrApp.")
                        .relatedResourceType(RelatedResourceType.NETWORK_PROFILE)
                        .relatedResourceId(follower.getId())
                        .build());
            } else if (target.getType() == ProfileType.COMPANY) {
                // Resolve authorized company administrators or owners
                if (companyMemberRepository != null) {
                    List<com.hyrrapp.modules.company.entity.CompanyMember> members =
                            companyMemberRepository.findByCompanyId(target.getId());

                    if (members != null) {
                        for (com.hyrrapp.modules.company.entity.CompanyMember member : members) {
                            if (member.getUser() != null && member.getRole() != null) {
                                com.hyrrapp.modules.company.entity.CompanyRole role = member.getRole();
                                if (role == com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER ||
                                    role == com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN) {
                                    notificationService.createNotification(CreateNotificationCommand.builder()
                                            .userId(member.getUser().getId())
                                            .type(NotificationType.NETWORK_COMPANY_FOLLOWER)
                                            .title("New Company Follower")
                                            .message(followerName + " started following your company.")
                                            .relatedResourceType(RelatedResourceType.NETWORK_PROFILE)
                                            .relatedResourceId(follower.getId())
                                            .build());
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to dispatch follow notification: {}", e.getMessage());
        }
    }

    private String formatLocation(String city, String state, String country) {
        StringBuilder sb = new StringBuilder();
        if (city != null && !city.isBlank()) sb.append(city);
        if (state != null && !state.isBlank()) {
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(state);
        }
        if (country != null && !country.isBlank()) {
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(country);
        }
        return sb.isEmpty() ? "Global" : sb.toString();
    }
}
