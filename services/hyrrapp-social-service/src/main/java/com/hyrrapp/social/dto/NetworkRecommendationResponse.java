package com.hyrrapp.social.dto;

import com.hyrrapp.social.domain.ProfileType;
import com.hyrrapp.social.entity.TargetType;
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
