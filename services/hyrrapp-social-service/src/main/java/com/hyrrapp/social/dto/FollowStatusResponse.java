package com.hyrrapp.social.dto;

import com.hyrrapp.social.domain.ProfileType;
import com.hyrrapp.social.entity.TargetType;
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
