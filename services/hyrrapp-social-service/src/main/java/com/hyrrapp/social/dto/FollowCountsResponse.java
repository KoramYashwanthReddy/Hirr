package com.hyrrapp.social.dto;

import com.hyrrapp.social.domain.ProfileType;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FollowCountsResponse {

    private Long userId;
    private ProfileType profileType;
    private Long profileId;
    private long followerCount;
    private long followingCount;
}
