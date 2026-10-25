package com.hyrrapp.social.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.social.domain.ProfileIdentity;
import com.hyrrapp.social.domain.ProfileType;
import com.hyrrapp.social.dto.FollowCountsResponse;
import com.hyrrapp.social.dto.FollowStatusResponse;
import com.hyrrapp.social.dto.FollowerUserResponse;
import com.hyrrapp.social.entity.TargetType;
import com.hyrrapp.social.security.UserPrincipal;
import org.springframework.data.domain.Pageable;

import java.util.List;

/**
 * Core Follow & Unfollow Engine for HirrApp Social Network Service (Module 34).
 * Provides a canonical, transactional, idempotent relationship engine across
 * personal user profiles and authorized organizational company profiles.
 */
public interface FollowService {

    FollowStatusResponse follow(ProfileIdentity follower, ProfileIdentity target);

    FollowStatusResponse unfollow(ProfileIdentity follower, ProfileIdentity target);

    FollowStatusResponse toggleFollow(ProfileIdentity follower, ProfileIdentity target);

    FollowStatusResponse getFollowStatus(ProfileIdentity follower, ProfileIdentity target);

    boolean isFollowing(ProfileIdentity follower, ProfileIdentity target);

    FollowStatusResponse follow(UserPrincipal principal, Long actingAsCompanyId, ProfileType targetType, Long targetId);

    FollowStatusResponse unfollow(UserPrincipal principal, Long actingAsCompanyId, ProfileType targetType, Long targetId);

    FollowStatusResponse getFollowStatus(UserPrincipal principal, Long actingAsCompanyId, ProfileType targetType, Long targetId);

    FollowStatusResponse follow(Long followerId, TargetType targetType, Long targetId);

    FollowStatusResponse unfollow(Long followerId, TargetType targetType, Long targetId);

    FollowStatusResponse toggleFollow(Long followerId, TargetType targetType, Long targetId);

    FollowStatusResponse getFollowStatus(Long followerId, TargetType targetType, Long targetId);

    List<FollowerUserResponse> getFollowers(TargetType targetType, Long targetId);

    List<FollowerUserResponse> getFollowers(UserPrincipal viewerPrincipal, TargetType targetType, Long targetId);

    List<FollowerUserResponse> getFollowing(Long followerId, TargetType targetType);

    FollowCountsResponse getCounts(Long userId);

    FollowCountsResponse getCounts(ProfileIdentity identity);

    PageResponse<FollowerUserResponse> getFollowersPaginated(
            UserPrincipal viewerPrincipal,
            ProfileType targetType,
            Long targetId,
            Pageable pageable,
            String query);

    PageResponse<FollowerUserResponse> getFollowingPaginated(
            UserPrincipal viewerPrincipal,
            ProfileType sourceType,
            Long sourceId,
            TargetType filterTargetType,
            Pageable pageable,
            String query);
}
