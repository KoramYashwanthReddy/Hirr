package com.hyrrapp.modules.follow.dto;

import com.hyrrapp.modules.follow.entity.TargetType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FollowerUserResponse {

    private Long id;
    private String name;
    private String headline;
    private String avatarUrl;
    private String location;
    private TargetType targetType;
    private com.hyrrapp.modules.follow.domain.ProfileType profileType;
    private Boolean isFollowing;
    private LocalDateTime followedAt;
}
