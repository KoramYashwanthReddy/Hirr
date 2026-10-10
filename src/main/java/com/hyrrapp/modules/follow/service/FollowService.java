package com.hyrrapp.modules.follow.service;

import com.hyrrapp.modules.follow.dto.FollowCountsResponse;
import com.hyrrapp.modules.follow.dto.FollowStatusResponse;
import com.hyrrapp.modules.follow.dto.FollowerUserResponse;
import com.hyrrapp.modules.follow.entity.TargetType;

import java.util.List;

public interface FollowService {

    FollowStatusResponse follow(Long followerId, TargetType targetType, Long targetId);

    FollowStatusResponse unfollow(Long followerId, TargetType targetType, Long targetId);

    FollowStatusResponse toggleFollow(Long followerId, TargetType targetType, Long targetId);

    FollowStatusResponse getFollowStatus(Long followerId, TargetType targetType, Long targetId);

    List<FollowerUserResponse> getFollowers(TargetType targetType, Long targetId);

    List<FollowerUserResponse> getFollowing(Long followerId, TargetType targetType);

    FollowCountsResponse getCounts(Long userId);
}
