package com.hyrrapp.modules.follow.dto;

import com.hyrrapp.modules.follow.domain.ProfileType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BlockedProfileResponse {

    private Long id;
    private Long blockedId;
    private ProfileType blockedType;
    private String name;
    private String headline;
    private String avatarUrl;
    private String reason;
    private LocalDateTime blockedAt;
}
