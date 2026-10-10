package com.hyrrapp.modules.follow.dto;

import com.hyrrapp.modules.follow.entity.TargetType;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FollowRequest {

    @NotNull(message = "targetType is required")
    private TargetType targetType;

    @NotNull(message = "targetId is required")
    private Long targetId;
}
