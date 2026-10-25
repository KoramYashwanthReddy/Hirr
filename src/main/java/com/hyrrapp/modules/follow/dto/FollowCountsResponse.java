package com.hyrrapp.modules.follow.dto;

import com.hyrrapp.modules.follow.domain.ProfileType;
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
    private long peopleFollowingCount;
    private long companyFollowingCount;
}
