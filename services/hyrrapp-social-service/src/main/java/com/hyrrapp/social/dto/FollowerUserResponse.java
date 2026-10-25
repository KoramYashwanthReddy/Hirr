package com.hyrrapp.social.dto;

import com.hyrrapp.social.domain.ProfileType;
import com.hyrrapp.social.entity.TargetType;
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
    private ProfileType profileType;
    private Boolean isFollowing;
    private LocalDateTime followedAt;
}
