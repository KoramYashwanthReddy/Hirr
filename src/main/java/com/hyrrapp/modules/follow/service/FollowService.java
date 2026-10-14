package com.hyrrapp.modules.follow.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.domain.ProfileIdentity;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.dto.FollowCountsResponse;
import com.hyrrapp.modules.follow.dto.FollowStatusResponse;
import com.hyrrapp.modules.follow.dto.FollowerUserResponse;
import com.hyrrapp.modules.follow.entity.TargetType;

import java.util.List;

/**
 * Core Follow & Unfollow Engine for HirrApp (Module 03).
 * Provides a canonical, transactional, idempotent relationship engine across
 * personal user profiles and authorized organizational company profiles.
 */
public interface FollowService {

    // ========================================================
    // Canonical ProfileIdentity Operations (Core Engine)
    // ========================================================

    /**
     * Creates a directional follow relationship from follower to target.
     * Idempotent: repeated calls do not produce duplicate records or duplicate events.
     */
    FollowStatusResponse follow(ProfileIdentity follower, ProfileIdentity target);

    /**
     * Removes the exact directional follow relationship from follower to target.
     * Idempotent: repeated calls return confirmed un-followed state.
     */
    FollowStatusResponse unfollow(ProfileIdentity follower, ProfileIdentity target);

    /**
     * Toggles the follow status between follower and target.
     */
    FollowStatusResponse toggleFollow(ProfileIdentity follower, ProfileIdentity target);

    /**
     * Queries the persisted relationship state between follower and target.
     */
    FollowStatusResponse getFollowStatus(ProfileIdentity follower, ProfileIdentity target);

    /**
     * Checks if a directional follow relationship currently exists.
     */
    boolean isFollowing(ProfileIdentity follower, ProfileIdentity target);

    // ========================================================
    // Authenticated Actor Operations (REST & Security Integration)
    // ========================================================

    /**
     * Follows an eligible target profile with actor identity and company representation authorization.
     */
    FollowStatusResponse follow(UserPrincipal principal, Long actingAsCompanyId, ProfileType targetType, Long targetId);

    /**
     * Unfollows a target profile with actor identity and company representation authorization.
     */
    FollowStatusResponse unfollow(UserPrincipal principal, Long actingAsCompanyId, ProfileType targetType, Long targetId);

    /**
     * Resolves the follow status for the authenticated actor against a target profile.
     */
    FollowStatusResponse getFollowStatus(UserPrincipal principal, Long actingAsCompanyId, ProfileType targetType, Long targetId);

    // ========================================================
    // Backward-Compatible & Convenience Operations
    // ========================================================

    FollowStatusResponse follow(Long followerId, TargetType targetType, Long targetId);

    FollowStatusResponse unfollow(Long followerId, TargetType targetType, Long targetId);

    FollowStatusResponse toggleFollow(Long followerId, TargetType targetType, Long targetId);

    FollowStatusResponse getFollowStatus(Long followerId, TargetType targetType, Long targetId);

    List<FollowerUserResponse> getFollowers(TargetType targetType, Long targetId);

    List<FollowerUserResponse> getFollowers(UserPrincipal viewerPrincipal, TargetType targetType, Long targetId);

    List<FollowerUserResponse> getFollowing(Long followerId, TargetType targetType);

    FollowCountsResponse getCounts(Long userId);

    FollowCountsResponse getCounts(ProfileIdentity identity);

    // ========================================================
    // Module 14 Integration Note:
    // Future Blocking and Reporting subsystems will intercept
    // relationship management via service filters. Module 6
    // enforces strict identity resolution and visibility bounds.
    // ========================================================

    // ========================================================
    // Module 05: Paginated Followers & Following Management
    // ========================================================

    /**
     * Retrieves paginated followers for any eligible canonical target profile.
     * Enriches items with viewer-specific follow state if viewerPrincipal is present.
     */
    com.hyrrapp.common.api.PageResponse<FollowerUserResponse> getFollowersPaginated(
            UserPrincipal viewerPrincipal,
            ProfileType targetType,
            Long targetId,
            org.springframework.data.domain.Pageable pageable,
            String query);

    /**
     * Retrieves paginated following profiles for any eligible canonical source profile.
     * Enriches items with viewer-specific follow state if viewerPrincipal is present.
     */
    com.hyrrapp.common.api.PageResponse<FollowerUserResponse> getFollowingPaginated(
            UserPrincipal viewerPrincipal,
            ProfileType sourceType,
            Long sourceId,
            TargetType filterTargetType,
            org.springframework.data.domain.Pageable pageable,
            String query);
}
