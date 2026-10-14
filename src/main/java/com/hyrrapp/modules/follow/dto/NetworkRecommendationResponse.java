package com.hyrrapp.modules.follow.dto;

import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.entity.TargetType;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NetworkRecommendationResponse {

    private Long id;
    private ProfileType profileType;
    private TargetType targetType;
    private String name;
    private String headline;
    private String avatarUrl;
    private String location;
    private String industry;
    private Long followerCount;
    private Boolean isFollowing;
    private List<String> matchHighlights;
    private String recommendationReason;
    private Integer score;
}
