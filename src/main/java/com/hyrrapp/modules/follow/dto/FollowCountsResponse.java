package com.hyrrapp.modules.follow.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FollowCountsResponse {

    private Long userId;
    private long followerCount;
    private long followingCount;
}
