package com.hyrrapp.modules.follow.dto;

import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.entity.TargetType;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FollowStatusResponse {

    private boolean isFollowing;
    private long followerCount;
    private long followingCount;
    private TargetType targetType;
    private Long targetId;
    private ProfileType followerType;
    private Long followerId;
}
